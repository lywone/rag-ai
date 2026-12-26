from langchain_core.messages import HumanMessage
from langchain_openai import ChatOpenAI

from app.ai.errors import AiEngineError
from app.core.config import Settings

SYSTEM_PROMPT = """你是YW知识库的图片文档解析器。
请识别图片中的文字、表格和关键信息，并整理成适合知识库检索的纯文本或 Markdown。
保留原始语义和表格结构，不要添加图片中不存在的内容，不要输出解释、前言或结论。"""


def message_text(content: object) -> str:
    if isinstance(content, str):
        return content.strip()
    if not isinstance(content, list):
        return ""
    parts: list[str] = []
    for item in content:
        if isinstance(item, dict) and isinstance(item.get("text"), str):
            parts.append(item["text"])
    return "".join(parts).strip()


class ImageUnderstandingEngine:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self._client: ChatOpenAI | None = None

    async def understand(self, content: bytes, mime_type: str, file_name: str) -> str:
        if not self.settings.openai_key:
            raise AiEngineError("未配置 OPENAI_API_KEY，无法完成图片内容理解")
        import base64

        encoded = base64.b64encode(content).decode("ascii")
        try:
            response = await self.client.ainvoke(
                [
                    ("system", SYSTEM_PROMPT),
                    HumanMessage(
                        content=[
                            {"type": "text", "text": f"请解析图片文件“{file_name}”，直接返回可切片的文档内容。"},
                            {"type": "image_url", "image_url": {"url": f"data:{mime_type};base64,{encoded}"}},
                        ]
                    ),
                ]
            )
        except Exception as error:
            raise AiEngineError("图片理解服务请求失败") from error
        text = message_text(response.content)
        if not text:
            raise AiEngineError("图片理解模型返回了空内容")
        return text

    @property
    def client(self) -> ChatOpenAI:
        if self._client is None:
            self._client = ChatOpenAI(
                model=self.settings.rag_vision_model,
                api_key=self.settings.openai_key,
                base_url=self.settings.openai_base_url,
                temperature=0,
                max_retries=0,
                timeout=self.settings.rag_vision_timeout_ms / 1000,
            )
        return self._client
