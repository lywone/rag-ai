from datetime import datetime
from uuid import UUID

from pydantic import Field, field_validator

from app.common.schemas import ApiModel, ServiceCapability
from app.modules.retrieval.schemas import RetrievalConfig


class CreateServiceCall(ApiModel):
    capability: ServiceCapability
    name: str = Field(min_length=1, max_length=100)
    description: str | None = Field(default=None, max_length=500)
    config: RetrievalConfig

    @field_validator("name")
    @classmethod
    def validate_name(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("服务名称不能为空")
        return value.strip()


class CreateApiKey(ApiModel):
    name: str = Field(default="默认 API Key", min_length=1, max_length=100)

    @field_validator("name")
    @classmethod
    def validate_name(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("API Key 名称不能为空")
        return value.strip()


class ApiKeyRead(ApiModel):
    id: UUID
    service_call_id: UUID
    name: str
    key: str
    creator: str
    created_at: datetime
    updated_at: datetime


class ServiceCallRead(ApiModel):
    id: UUID
    capability: ServiceCapability
    name: str
    description: str | None
    config: RetrievalConfig
    api_keys: list[ApiKeyRead]
    created_at: datetime
    updated_at: datetime


class ServiceRetrievalRequest(ApiModel):
    query: str = Field(min_length=1, max_length=1500)


class ServiceChatRequest(ApiModel):
    message: str = Field(min_length=1, max_length=1500)
    query: str | None = Field(default=None, min_length=1, max_length=1500)
    conversation_id: str | None = Field(default=None, min_length=1, max_length=100)
