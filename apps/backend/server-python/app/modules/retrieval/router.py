from typing import Annotated

from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from app.ai.embedding_engine import EmbeddingEngine
from app.common.schemas import ApiSuccess
from app.core.config import Settings, get_settings
from app.db.session import get_session
from app.modules.auth.dependencies import get_current_user
from app.modules.retrieval.schemas import RetrievalData, RetrievalSearch
from app.modules.retrieval.service import RetrievalService
from app.modules.users.schemas import UserRead

router = APIRouter(prefix="/retrieval", tags=["retrieval"])


def get_retrieval_service(
    session: Annotated[AsyncSession, Depends(get_session)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> RetrievalService:
    return RetrievalService(session, EmbeddingEngine(settings))


@router.post("/search", response_model=ApiSuccess[RetrievalData])
async def search(
    body: RetrievalSearch,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[RetrievalService, Depends(get_retrieval_service)],
) -> ApiSuccess[RetrievalData]:
    return ApiSuccess(data=await service.search(user.id, body))
