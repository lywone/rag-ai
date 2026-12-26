from datetime import datetime

from pydantic import Field, model_validator

from app.common.schemas import ApiModel


class CreateKnowledgeBase(ApiModel):
    name: str = Field(min_length=1, max_length=100)
    description: str | None = Field(default=None, max_length=500)


class UpdateKnowledgeBase(ApiModel):
    name: str | None = Field(default=None, min_length=1, max_length=100)
    description: str | None = Field(default=None, max_length=500)

    @model_validator(mode="after")
    def ensure_non_empty_update(self) -> "UpdateKnowledgeBase":
        if self.name is None and self.description is None:
            raise ValueError("至少提供一个需要更新的字段")
        return self


class KnowledgeBaseRead(ApiModel):
    id: int
    name: str
    description: str | None
    document_count: int
    chunk_count: int
    created_at: datetime
    updated_at: datetime
