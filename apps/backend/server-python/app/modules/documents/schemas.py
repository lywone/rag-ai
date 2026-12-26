from datetime import datetime

from pydantic import Field, model_validator

from app.common.schemas import ApiModel, ChunkStrategy, DocumentStatus, JsonObject


class UploadDocumentOptions(ApiModel):
    strategy: ChunkStrategy = ChunkStrategy.INTELLIGENT
    chunk_size: int = Field(default=1000, ge=100, le=4000)
    chunk_overlap: int = Field(default=100, ge=0, le=3999)

    @model_validator(mode="after")
    def validate_overlap(self) -> "UploadDocumentOptions":
        if self.chunk_overlap >= self.chunk_size:
            raise ValueError("重叠长度必须小于切片长度")
        return self


class DocumentRead(ApiModel):
    id: int
    knowledge_base_id: int
    name: str
    status: DocumentStatus
    strategy: ChunkStrategy
    chunk_size: int
    chunk_overlap: int
    chunk_count: int
    import_type: str
    mime_type: str
    file_size: int
    error_message: str | None
    created_at: datetime
    updated_at: datetime


class ChunkRead(ApiModel):
    id: int
    knowledge_base_id: int
    document_id: int
    chunk_no: int
    source_name: str
    content: str
    char_count: int
    embedded: bool
    enabled: bool
    metadata: JsonObject
    created_at: datetime
    updated_at: datetime


class UpdateChunkEnabled(ApiModel):
    enabled: bool
