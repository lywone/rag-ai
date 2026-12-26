import asyncio
import math

from langchain_openai import OpenAIEmbeddings

from app.ai.errors import AiEngineError
from app.core.config import Settings


class EmbeddingEngine:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self._client: OpenAIEmbeddings | None = None

    async def embed_documents(self, texts: list[str]) -> list[list[float]]:
        if not texts:
            return []
        try:
            vectors = await asyncio.gather(*(self.client.aembed_query(text) for text in texts))
        except Exception as error:
            raise AiEngineError("文档向量化服务请求失败") from error
        self._validate(vectors, "文档向量化服务返回了无效结果")
        return vectors

    async def embed_query(self, query: str) -> list[float]:
        try:
            vector = await self.client.aembed_query(query)
        except Exception as error:
            raise AiEngineError("查询向量化服务请求失败") from error
        self._validate([vector], "查询向量化服务返回了无效结果")
        return vector

    @property
    def client(self) -> OpenAIEmbeddings:
        if not self.settings.openai_key:
            raise AiEngineError("未配置 OPENAI_API_KEY，无法完成文档向量化")
        if self._client is None:
            self._client = OpenAIEmbeddings(
                model=self.settings.rag_embedding_model,
                openai_api_key=self.settings.openai_api_key,
                openai_api_base=self.settings.openai_base_url,
                max_retries=0,
                request_timeout=self.settings.rag_embedding_timeout_ms / 1000,
                check_embedding_ctx_length=False,
            )
        return self._client

    @staticmethod
    def _validate(vectors: list[list[float]], message: str) -> None:
        if not vectors or any(
            not vector or any(not isinstance(value, (int, float)) or not math.isfinite(value) for value in vector) for vector in vectors
        ):
            raise AiEngineError(message)
        dimensions = len(vectors[0])
        if any(len(vector) != dimensions for vector in vectors):
            raise AiEngineError("文档向量化服务返回的向量维度不一致")
