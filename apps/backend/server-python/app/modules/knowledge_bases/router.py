from typing import Annotated

from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from app.common.schemas import ApiSuccess, DeleteResult
from app.db.session import get_session
from app.modules.auth.dependencies import CurrentUser
from app.modules.knowledge_bases.schemas import CreateKnowledgeBase, KnowledgeBaseRead, UpdateKnowledgeBase
from app.modules.knowledge_bases.service import KnowledgeBaseService

router = APIRouter(prefix="/knowledge-bases", tags=["知识库"])


@router.get("", response_model=ApiSuccess[list[KnowledgeBaseRead]])
async def list_knowledge_bases(
    user: CurrentUser,
    session: Annotated[AsyncSession, Depends(get_session)],
) -> ApiSuccess[list[KnowledgeBaseRead]]:
    return ApiSuccess(data=await KnowledgeBaseService(session).list(user.id))


@router.get("/{knowledge_base_id}", response_model=ApiSuccess[KnowledgeBaseRead])
async def get_knowledge_base(
    knowledge_base_id: int,
    user: CurrentUser,
    session: Annotated[AsyncSession, Depends(get_session)],
) -> ApiSuccess[KnowledgeBaseRead]:
    return ApiSuccess(data=await KnowledgeBaseService(session).find(user.id, knowledge_base_id))


@router.post("", response_model=ApiSuccess[KnowledgeBaseRead])
async def create_knowledge_base(
    body: CreateKnowledgeBase,
    user: CurrentUser,
    session: Annotated[AsyncSession, Depends(get_session)],
) -> ApiSuccess[KnowledgeBaseRead]:
    return ApiSuccess(data=await KnowledgeBaseService(session).create(user.id, body))


@router.patch("/{knowledge_base_id}", response_model=ApiSuccess[KnowledgeBaseRead])
async def update_knowledge_base(
    knowledge_base_id: int,
    body: UpdateKnowledgeBase,
    user: CurrentUser,
    session: Annotated[AsyncSession, Depends(get_session)],
) -> ApiSuccess[KnowledgeBaseRead]:
    return ApiSuccess(data=await KnowledgeBaseService(session).update(user.id, knowledge_base_id, body))


@router.delete("/{knowledge_base_id}", response_model=ApiSuccess[DeleteResult])
async def delete_knowledge_base(
    knowledge_base_id: int,
    user: CurrentUser,
    session: Annotated[AsyncSession, Depends(get_session)],
) -> ApiSuccess[DeleteResult]:
    return ApiSuccess(data=await KnowledgeBaseService(session).delete(user.id, knowledge_base_id))
