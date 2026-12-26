from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.ai.embedding_engine import EmbeddingEngine
from app.ai.errors import AiEngineError
from app.core.exceptions import BadRequestError, NotFoundError
from app.db.models import KnowledgeBaseModel
from app.modules.retrieval.repository import RetrievalRepository
from app.modules.retrieval.schemas import RetrievalData, RetrievalResult, RetrievalSearch


class RetrievalService:
    def __init__(self, session: AsyncSession, embedding_engine: EmbeddingEngine) -> None:
        self.session = session
        self.embedding_engine = embedding_engine
        self.repository = RetrievalRepository(session)

    async def search(self, owner_id: int, input_: RetrievalSearch) -> RetrievalData:
        knowledge_base_ids = [item.knowledge_base_id for item in input_.knowledge_bases]
        owned_count = await self.session.scalar(
            select(func.count(KnowledgeBaseModel.id)).where(
                KnowledgeBaseModel.id.in_(knowledge_base_ids),
                KnowledgeBaseModel.owner_id == owner_id,
            )
        )
        if owned_count != len(knowledge_base_ids):
            raise NotFoundError("知识库不存在")
        try:
            vector = await self.embedding_engine.embed_query(input_.query)
        except AiEngineError as error:
            raise BadRequestError(str(error)) from error

        rows = await self.repository.search(vector, knowledge_base_ids, input_.top_k)
        weights = {item.knowledge_base_id: item.weight for item in input_.knowledge_bases}
        ranked: list[tuple[float, RetrievalResult]] = []
        for row in rows:
            score = min(1, max(0, float(row["score"])))
            result = RetrievalResult(
                chunk_id=int(row["chunkId"]),
                knowledge_base_id=int(row["knowledgeBaseId"]),
                knowledge_base_name=str(row["knowledgeBaseName"]),
                document_id=int(row["documentId"]),
                source_name=str(row["sourceName"]),
                content=str(row["content"]),
                score=round(score, 6),
                metadata=row["metadata"] or {},
            )
            if score >= input_.min_score:
                ranked.append((score * weights.get(result.knowledge_base_id, 1), result))
        ranked.sort(key=lambda item: item[0], reverse=True)
        return RetrievalData(query=input_.query, params=input_, results=[item[1] for item in ranked[: input_.top_k]])
