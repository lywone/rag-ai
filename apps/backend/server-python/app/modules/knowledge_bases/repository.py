from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.db.models import KnowledgeBaseModel


class KnowledgeBaseRepository:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session

    async def list_owned(self, owner_id: int) -> list[KnowledgeBaseModel]:
        result = await self.session.scalars(
            select(KnowledgeBaseModel).where(KnowledgeBaseModel.owner_id == owner_id).order_by(KnowledgeBaseModel.updated_at.desc())
        )
        return list(result)

    async def find_owned(self, owner_id: int, knowledge_base_id: int) -> KnowledgeBaseModel | None:
        return await self.session.scalar(
            select(KnowledgeBaseModel).where(
                KnowledgeBaseModel.id == knowledge_base_id,
                KnowledgeBaseModel.owner_id == owner_id,
            )
        )

    async def add(self, knowledge_base: KnowledgeBaseModel) -> KnowledgeBaseModel:
        self.session.add(knowledge_base)
        await self.session.flush()
        await self.session.refresh(knowledge_base)
        return knowledge_base

    async def delete_owned(self, owner_id: int, knowledge_base_id: int) -> bool:
        knowledge_base = await self.find_owned(owner_id, knowledge_base_id)
        if knowledge_base is None:
            return False
        await self.session.delete(knowledge_base)
        return True
