from typing import Any

from sqlalchemy import bindparam, text
from sqlalchemy.ext.asyncio import AsyncSession

SEARCH_SQL = text(
    """
    WITH ranked_chunks AS (
        SELECT
            chunk.id AS "chunkId",
            chunk.knowledge_base_id AS "knowledgeBaseId",
            knowledge_base.name AS "knowledgeBaseName",
            chunk.document_id AS "documentId",
            chunk.source_name AS "sourceName",
            chunk.content,
            chunk.metadata,
            1 - (chunk.embedding <=> CAST(:vector AS vector)) AS score,
            ROW_NUMBER() OVER (
                PARTITION BY chunk.knowledge_base_id
                ORDER BY chunk.embedding <=> CAST(:vector AS vector)
            ) AS rank
        FROM chunks chunk
        INNER JOIN knowledge_bases knowledge_base ON knowledge_base.id = chunk.knowledge_base_id
        WHERE chunk.knowledge_base_id IN :knowledge_base_ids
          AND chunk.embedding IS NOT NULL
          AND COALESCE((chunk.metadata ->> 'enabled')::boolean, TRUE)
    )
    SELECT
        "chunkId",
        "knowledgeBaseId",
        "knowledgeBaseName",
        "documentId",
        "sourceName",
        content,
        metadata,
        score
    FROM ranked_chunks
    WHERE rank <= :top_k
    """
).bindparams(bindparam("knowledge_base_ids", expanding=True))


class RetrievalRepository:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session

    async def search(self, vector: list[float], knowledge_base_ids: list[int], top_k: int) -> list[dict[str, Any]]:
        result = await self.session.execute(
            SEARCH_SQL,
            {
                "vector": f"[{','.join(str(value) for value in vector)}]",
                "knowledge_base_ids": knowledge_base_ids,
                "top_k": top_k,
            },
        )
        return [dict(row) for row in result.mappings()]
