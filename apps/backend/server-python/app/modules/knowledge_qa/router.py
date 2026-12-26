from collections.abc import AsyncIterator
from typing import Annotated

from fastapi import APIRouter, Depends
from fastapi.responses import StreamingResponse
from sqlalchemy.ext.asyncio import AsyncSession

from app.ai.chat_engine import ChatEngine
from app.ai.embedding_engine import EmbeddingEngine
from app.common.schemas import ApiSuccess
from app.common.sse import format_sse
from app.core.config import Settings, get_settings
from app.core.exceptions import AppError
from app.db.session import get_session
from app.modules.auth.dependencies import get_current_user
from app.modules.knowledge_qa.schemas import KnowledgeQaData
from app.modules.knowledge_qa.service import KnowledgeQaService
from app.modules.retrieval.schemas import RetrievalSearch
from app.modules.retrieval.service import RetrievalService
from app.modules.users.schemas import UserRead

router = APIRouter(prefix="/knowledge-qa", tags=["knowledge-qa"])


def get_knowledge_qa_service(
    session: Annotated[AsyncSession, Depends(get_session)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> KnowledgeQaService:
    retrieval = RetrievalService(session, EmbeddingEngine(settings))
    return KnowledgeQaService(retrieval, ChatEngine(settings))


@router.post("/chat", response_model=ApiSuccess[KnowledgeQaData])
async def chat(
    body: RetrievalSearch,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[KnowledgeQaService, Depends(get_knowledge_qa_service)],
) -> ApiSuccess[KnowledgeQaData]:
    return ApiSuccess(data=await service.chat(user.id, body))


@router.post("/chat/stream")
async def stream(
    body: RetrievalSearch,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[KnowledgeQaService, Depends(get_knowledge_qa_service)],
) -> StreamingResponse:
    async def events() -> AsyncIterator[str]:
        try:
            async for event in service.stream(user.id, body):
                yield format_sse(event)
        except AppError as error:
            yield format_sse({"type": "error", "message": error.message})
        except Exception:
            yield format_sse({"type": "error", "message": "知识问答服务请求失败"})

    return StreamingResponse(
        events(),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache, no-transform", "Connection": "keep-alive"},
    )
