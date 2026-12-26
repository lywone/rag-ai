from collections.abc import AsyncIterator
from typing import Annotated
from uuid import UUID, uuid4

from fastapi import APIRouter, Depends, Header, Query
from fastapi.responses import StreamingResponse
from sqlalchemy.ext.asyncio import AsyncSession

from app.ai.chat_engine import ChatEngine
from app.ai.embedding_engine import EmbeddingEngine
from app.common.schemas import ApiSuccess, ServiceCapability
from app.common.sse import format_sse
from app.core.config import Settings, get_settings
from app.core.exceptions import AppError, UnauthorizedError
from app.db.session import get_session
from app.modules.auth.dependencies import get_current_user
from app.modules.knowledge_qa.service import KnowledgeQaService
from app.modules.retrieval.schemas import RetrievalData, RetrievalSearch
from app.modules.retrieval.service import RetrievalService
from app.modules.service_calls.schemas import (
    ApiKeyRead,
    CreateApiKey,
    CreateServiceCall,
    ServiceCallRead,
    ServiceChatRequest,
    ServiceRetrievalRequest,
)
from app.modules.service_calls.service import ServiceCallService
from app.modules.users.schemas import UserRead

router = APIRouter(prefix="/service-calls", tags=["service-calls"])


def get_service_call_service(session: Annotated[AsyncSession, Depends(get_session)]) -> ServiceCallService:
    return ServiceCallService(session)


def _extract_bearer(authorization: str | None) -> str:
    scheme, _, token = (authorization or "").partition(" ")
    if scheme != "Bearer" or not token:
        raise UnauthorizedError("缺少 API Key")
    return token


@router.get("", response_model=ApiSuccess[list[ServiceCallRead]])
async def list_service_calls(
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[ServiceCallService, Depends(get_service_call_service)],
    capability: Annotated[ServiceCapability | None, Query()] = None,
) -> ApiSuccess[list[ServiceCallRead]]:
    return ApiSuccess(data=await service.list(user.id, capability))


@router.post("", response_model=ApiSuccess[ServiceCallRead])
async def create_service_call(
    body: CreateServiceCall,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[ServiceCallService, Depends(get_service_call_service)],
) -> ApiSuccess[ServiceCallRead]:
    return ApiSuccess(data=await service.create(user.id, body))


@router.post("/{service_call_id}/api-keys", response_model=ApiSuccess[ApiKeyRead])
async def create_api_key(
    service_call_id: UUID,
    body: CreateApiKey,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[ServiceCallService, Depends(get_service_call_service)],
) -> ApiSuccess[ApiKeyRead]:
    return ApiSuccess(data=await service.create_api_key(user.id, service_call_id, body))


@router.post("/{service_call_id}/retrieval", response_model=ApiSuccess[RetrievalData])
async def retrieve(
    service_call_id: UUID,
    body: ServiceRetrievalRequest,
    session: Annotated[AsyncSession, Depends(get_session)],
    settings: Annotated[Settings, Depends(get_settings)],
    authorization: Annotated[str | None, Header()] = None,
) -> ApiSuccess[RetrievalData]:
    service = ServiceCallService(session)
    context = await service.authenticate(service_call_id, _extract_bearer(authorization))
    service.assert_capability(context.service_call, ServiceCapability.RETRIEVAL)
    input_ = RetrievalSearch(query=body.query, **context.service_call.config.model_dump(by_alias=True))
    data = await RetrievalService(session, EmbeddingEngine(settings)).search(context.user.id, input_)
    return ApiSuccess(data=data)


@router.post("/{service_call_id}/chat/stream")
async def stream_chat(
    service_call_id: UUID,
    body: ServiceChatRequest,
    session: Annotated[AsyncSession, Depends(get_session)],
    settings: Annotated[Settings, Depends(get_settings)],
    authorization: Annotated[str | None, Header()] = None,
) -> StreamingResponse:
    service = ServiceCallService(session)
    context = await service.authenticate(service_call_id, _extract_bearer(authorization))
    service.assert_capability(context.service_call, ServiceCapability.KNOWLEDGE_QA)
    query = body.query.strip() if body.query else body.message.strip()
    input_ = RetrievalSearch(query=query, **context.service_call.config.model_dump(by_alias=True))

    async def events() -> AsyncIterator[str]:
        try:
            yield format_sse(
                {
                    "type": "metadata",
                    "requestId": f"req_{uuid4()}",
                    "conversationId": body.conversation_id or f"conversation_{uuid4()}",
                }
            )
            retrieval = RetrievalService(session, EmbeddingEngine(settings))
            qa_service = KnowledgeQaService(retrieval, ChatEngine(settings))
            async for event in qa_service.stream(context.user.id, input_):
                yield format_sse(event)
        except AppError as error:
            yield format_sse({"type": "error", "message": error.message})
        except Exception:
            yield format_sse({"type": "error", "message": "服务调用失败"})

    return StreamingResponse(
        events(),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache, no-transform", "Connection": "keep-alive"},
    )
