from typing import cast

import pytest
from langchain_openai import OpenAIEmbeddings

from app.ai.embedding_engine import EmbeddingEngine
from app.ai.errors import AiEngineError
from app.core.config import Settings


class FakeEmbeddings:
    def __init__(self, vectors: dict[str, list[float]]) -> None:
        self.vectors = vectors
        self.queries: list[str] = []

    async def aembed_query(self, query: str) -> list[float]:
        self.queries.append(query)
        return self.vectors[query]


def settings() -> Settings:
    return Settings(_env_file=None, jwt_secret="x" * 32, openai_api_key="test-key")


@pytest.mark.asyncio
async def test_documents_use_openai_embedding_query_for_each_chunk() -> None:
    client = FakeEmbeddings({"第一段": [0.1, 0.2], "第二段": [0.3, 0.4]})
    engine = EmbeddingEngine(settings())
    engine._client = cast(OpenAIEmbeddings, client)

    vectors = await engine.embed_documents(["第一段", "第二段"])

    assert vectors == [[0.1, 0.2], [0.3, 0.4]]
    assert client.queries == ["第一段", "第二段"]


@pytest.mark.asyncio
async def test_non_finite_embedding_is_rejected() -> None:
    engine = EmbeddingEngine(settings())
    engine._client = cast(OpenAIEmbeddings, FakeEmbeddings({"test": [float("nan")]}))

    with pytest.raises(AiEngineError, match="无效结果"):
        await engine.embed_query("test")
