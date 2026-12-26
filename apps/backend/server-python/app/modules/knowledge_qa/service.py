from collections.abc import AsyncIterator
from time import perf_counter
from typing import Any

from app.ai.chat_engine import ChatEngine
from app.ai.errors import AiEngineError
from app.core.exceptions import BadRequestError
from app.modules.knowledge_qa.schemas import KnowledgeQaData
from app.modules.retrieval.schemas import RetrievalSearch
from app.modules.retrieval.service import RetrievalService


class KnowledgeQaService:
    def __init__(self, retrieval_service: RetrievalService, chat_engine: ChatEngine) -> None:
        self.retrieval_service = retrieval_service
        self.chat_engine = chat_engine

    async def chat(self, owner_id: int, input_: RetrievalSearch) -> KnowledgeQaData:
        retrieval = await self.retrieval_service.search(owner_id, input_)
        sources = [source.model_dump(by_alias=True) for source in retrieval.results]
        try:
            answer = await self.chat_engine.answer(retrieval.query, sources)
        except AiEngineError as error:
            raise BadRequestError(str(error)) from error
        return KnowledgeQaData(query=retrieval.query, answer=answer, sources=retrieval.results, params=retrieval.params)

    async def stream(self, owner_id: int, input_: RetrievalSearch) -> AsyncIterator[dict[str, Any]]:
        started_at = perf_counter()
        retrieval = await self.retrieval_service.search(owner_id, input_)
        yield {
            "type": "retrieval",
            "query": retrieval.query,
            "sources": [source.model_dump(by_alias=True, mode="json") for source in retrieval.results],
        }

        input_tokens: int | None = None
        output_tokens: int | None = None
        sources = [source.model_dump(by_alias=True) for source in retrieval.results]
        try:
            async for event in self.chat_engine.stream_answer(retrieval.query, sources):
                if event["type"] == "reasoning":
                    yield {"type": "reasoning_delta", "content": event.get("content", "")}
                elif event["type"] == "answer":
                    yield {"type": "answer_delta", "content": event.get("content", "")}
                else:
                    input_tokens = event.get("input_tokens")
                    output_tokens = event.get("output_tokens")
        except AiEngineError as error:
            raise BadRequestError(str(error)) from error

        yield {
            "type": "done",
            "stats": {
                "durationMs": round((perf_counter() - started_at) * 1000),
                "inputTokens": input_tokens,
                "outputTokens": output_tokens,
            },
        }
