from pydantic import Field, field_validator, model_validator

from app.common.schemas import ApiModel, JsonObject


class RetrievalKnowledgeBase(ApiModel):
    knowledge_base_id: int = Field(ge=1)
    weight: float = Field(ge=0.1, le=1, multiple_of=0.01)


class RetrievalConfig(ApiModel):
    knowledge_bases: list[RetrievalKnowledgeBase] = Field(min_length=1, max_length=15)
    top_k: int = Field(default=10, ge=1, le=50)
    min_score: float = Field(default=0, ge=0, le=1, multiple_of=0.01)
    dense_weight: float = Field(default=0.5, ge=0, le=1, multiple_of=0.01)
    rerank: bool = False
    rerank_model: str | None = Field(default=None, max_length=100, exclude_if=lambda value: value is None)

    @model_validator(mode="after")
    def ensure_unique_knowledge_bases(self) -> "RetrievalConfig":
        identifiers = [item.knowledge_base_id for item in self.knowledge_bases]
        if len(identifiers) != len(set(identifiers)):
            raise ValueError("知识库不能重复")
        return self


class RetrievalSearch(RetrievalConfig):
    query: str = Field(min_length=1, max_length=1500)

    @field_validator("query")
    @classmethod
    def validate_query(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("请输入要检索的内容")
        return value.strip()


class RetrievalResult(ApiModel):
    chunk_id: int
    knowledge_base_id: int
    knowledge_base_name: str
    document_id: int
    source_name: str
    content: str
    score: float
    metadata: JsonObject


class RetrievalData(ApiModel):
    query: str
    params: RetrievalSearch
    results: list[RetrievalResult]
