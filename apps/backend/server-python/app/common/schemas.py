from __future__ import annotations

from enum import StrEnum
from typing import Any

from pydantic import BaseModel, ConfigDict
from pydantic.alias_generators import to_camel


class ApiModel(BaseModel):
    model_config = ConfigDict(
        alias_generator=to_camel,
        populate_by_name=True,
        from_attributes=True,
        extra="forbid",
    )


class ApiSuccess[T](ApiModel):
    data: T
    success: bool = True


class DeleteResult(ApiModel):
    id: int


class DocumentStatus(StrEnum):
    PENDING = "pending"
    PROCESSING = "processing"
    CHUNKED = "chunked"
    EMBEDDING = "embedding"
    COMPLETED = "completed"
    FAILED = "failed"


class ChunkStrategy(StrEnum):
    INTELLIGENT = "intelligent"
    LENGTH = "length"
    PAGE = "page"
    HEADING = "heading"


class ServiceCapability(StrEnum):
    RETRIEVAL = "retrieval"
    KNOWLEDGE_QA = "knowledge_qa"


JsonObject = dict[str, Any]
