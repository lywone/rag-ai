from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.common.schemas import DeleteResult
from app.core.exceptions import ConflictError, NotFoundError
from app.db.models import KnowledgeBaseModel
from app.modules.knowledge_bases.repository import KnowledgeBaseRepository
from app.modules.knowledge_bases.schemas import CreateKnowledgeBase, KnowledgeBaseRead, UpdateKnowledgeBase


class KnowledgeBaseService:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session
        self.repository = KnowledgeBaseRepository(session)

    async def list(self, owner_id: int) -> list[KnowledgeBaseRead]:
        return [KnowledgeBaseRead.model_validate(item) for item in await self.repository.list_owned(owner_id)]

    async def find(self, owner_id: int, knowledge_base_id: int) -> KnowledgeBaseRead:
        return KnowledgeBaseRead.model_validate(await self.require_owned(owner_id, knowledge_base_id))

    async def require_owned(self, owner_id: int, knowledge_base_id: int) -> KnowledgeBaseModel:
        knowledge_base = await self.repository.find_owned(owner_id, knowledge_base_id)
        if not knowledge_base:
            raise NotFoundError("知识库不存在")
        return knowledge_base

    async def create(self, owner_id: int, body: CreateKnowledgeBase) -> KnowledgeBaseRead:
        knowledge_base = KnowledgeBaseModel(
            owner_id=owner_id,
            name=body.name.strip(),
            description=body.description.strip() if body.description and body.description.strip() else None,
        )
        return KnowledgeBaseRead.model_validate(await self._save(knowledge_base))

    async def update(self, owner_id: int, knowledge_base_id: int, body: UpdateKnowledgeBase) -> KnowledgeBaseRead:
        knowledge_base = await self.require_owned(owner_id, knowledge_base_id)
        if body.name is not None:
            knowledge_base.name = body.name.strip()
        if body.description is not None:
            knowledge_base.description = body.description.strip() or None
        return KnowledgeBaseRead.model_validate(await self._save(knowledge_base))

    async def delete(self, owner_id: int, knowledge_base_id: int) -> DeleteResult:
        if not await self.repository.delete_owned(owner_id, knowledge_base_id):
            raise NotFoundError("知识库不存在")
        await self.session.commit()
        return DeleteResult(id=knowledge_base_id)

    async def _save(self, knowledge_base: KnowledgeBaseModel) -> KnowledgeBaseModel:
        try:
            saved = await self.repository.add(knowledge_base)
            await self.session.commit()
            return saved
        except IntegrityError as error:
            await self.session.rollback()
            raise ConflictError("知识库名称已存在") from error
