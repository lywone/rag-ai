from collections.abc import AsyncIterator
from typing import Any, Literal, TypedDict

from langchain_core.messages import BaseMessage
from langchain_openai import ChatOpenAI

from app.ai.errors import AiEngineError
from app.ai.image_understanding import message_text
from app.core.config import Settings

SYSTEM_PROMPT = """你是YW知识库的问答助手。
只能依据提供的知识库资料回答，不得补充资料中不存在的事实。
如果资料不足以回答，明确说明“根据当前知识库资料无法确定”。
回答应简洁、准确，不要在回答中添加 [资料1]、[资料2] 之类的方括号引用标记，引用资料会在界面中单独展示。"""


class ChatEvent(TypedDict, total=False):
    type: Literal["reasoning", "answer", "usage"]
    content: str
    input_tokens: int
    output_tokens: int


class ChatEngine:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self._client: ChatOpenAI | None = None

    async def answer(self, question: str, sources: list[dict[str, Any]]) -> str:
        try:
            response = await self.client.ainvoke(self._messages(question, sources))
        except Exception as error:
            raise AiEngineError("知识问答模型请求失败") from error
        answer = self._strip_source_citation(message_text(response.content))
        if not answer:
            raise AiEngineError("知识问答模型返回了空结果")
        return answer

    async def stream_answer(self, question: str, sources: list[dict[str, Any]]) -> AsyncIterator[ChatEvent]:
        has_answer = False
        try:
            async for chunk in self.client.astream(self._messages(question, sources)):
                reasoning = chunk.additional_kwargs.get("reasoning_content")
                if isinstance(reasoning, str) and reasoning:
                    yield {"type": "reasoning", "content": reasoning}

                content = self._strip_source_citation(message_text(chunk.content))
                if content:
                    has_answer = True
                    yield {"type": "answer", "content": content}

                usage = getattr(chunk, "usage_metadata", None)
                if usage:
                    yield {
                        "type": "usage",
                        "input_tokens": int(usage.get("input_tokens", 0)),
                        "output_tokens": int(usage.get("output_tokens", 0)),
                    }
        except Exception as error:
            if isinstance(error, AiEngineError):
                raise
            raise AiEngineError("知识问答模型请求失败") from error
        if not has_answer:
            raise AiEngineError("知识问答模型返回了空结果")

    @property
    def client(self) -> ChatOpenAI:
        if not self.settings.openai_key:
            raise AiEngineError("未配置 OPENAI_API_KEY，无法完成知识问答")
        if self._client is None:
            self._client = ChatOpenAI(
                model=self.settings.rag_chat_model,
                api_key=self.settings.openai_key,
                base_url=self.settings.openai_base_url,
                temperature=0,
                max_retries=0,
                stream_usage=True,
                timeout=self.settings.rag_chat_timeout_ms / 1000,
                extra_body={"thinking": {"type": "enabled"}},
            )
        return self._client

    @staticmethod
    def _messages(question: str, sources: list[dict[str, Any]]) -> list[BaseMessage | tuple[str, str]]:
        context = "没有检索到可用的知识库资料。"
        if sources:
            context = "\n\n".join(
                f"[资料{index}]\n知识库：{source['knowledgeBaseName']}\n文档：{source['sourceName']}\n内容：{source['content']}"
                for index, source in enumerate(sources, start=1)
            )
        return [("system", SYSTEM_PROMPT), ("human", f"问题：{question}\n\n知识库资料：\n{context}")]

    @staticmethod
    def _strip_source_citation(text: str) -> str:
        import re

        return re.sub(r"\s*\[(?:资料\s*\d+(?:\s*[,，]\s*资料\s*\d+)*)\]\s*$", "", text).strip()
