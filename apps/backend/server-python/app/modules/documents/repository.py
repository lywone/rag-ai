from sqlalchemy import delete, func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.db.models import ChunkModel, DocumentModel, KnowledgeBaseModel


class DocumentRepository:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session

    async def list_documents(self, knowledge_base_id: int) -> list[DocumentModel]:
        result = await self.session.scalars(
            select(DocumentModel).where(DocumentModel.knowledge_base_id == knowledge_base_id).order_by(DocumentModel.updated_at.desc())
        )
        return list(result)

    async def find_document(self, knowledge_base_id: int, document_id: int) -> DocumentModel | None:
        return await self.session.scalar(
            select(DocumentModel).where(
                DocumentModel.id == document_id,
                DocumentModel.knowledge_base_id == knowledge_base_id,
            )
        )

    async def list_chunks(self, knowledge_base_id: int) -> list[ChunkModel]:
        result = await self.session.scalars(
            select(ChunkModel).where(ChunkModel.knowledge_base_id == knowledge_base_id).order_by(ChunkModel.chunk_no, ChunkModel.id)
        )
        return list(result)

    async def list_document_chunks(self, knowledge_base_id: int, document_id: int) -> list[ChunkModel]:
        result = await self.session.scalars(
            select(ChunkModel)
            .where(
                ChunkModel.knowledge_base_id == knowledge_base_id,
                ChunkModel.document_id == document_id,
            )
            .order_by(ChunkModel.chunk_no, ChunkModel.id)
        )
        return list(result)

    async def find_chunk(self, knowledge_base_id: int, chunk_id: int) -> ChunkModel | None:
        return await self.session.scalar(
            select(ChunkModel).where(
                ChunkModel.id == chunk_id,
                ChunkModel.knowledge_base_id == knowledge_base_id,
            )
        )

    async def delete_document_chunks(self, document_id: int) -> None:
        await self.session.execute(delete(ChunkModel).where(ChunkModel.document_id == document_id))

    async def refresh_stats(self, knowledge_base_id: int) -> None:
        knowledge_base = await self.session.get(KnowledgeBaseModel, knowledge_base_id)
        if knowledge_base is None:
            return
        document_count = await self.session.scalar(
            select(func.count(DocumentModel.id)).where(DocumentModel.knowledge_base_id == knowledge_base_id)
        )
        chunk_count = await self.session.scalar(select(func.count(ChunkModel.id)).where(ChunkModel.knowledge_base_id == knowledge_base_id))
        knowledge_base.document_count = document_count or 0
        knowledge_base.chunk_count = chunk_count or 0
