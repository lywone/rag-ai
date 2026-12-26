from __future__ import annotations

from typing import Any
from uuid import UUID, uuid4

from pgvector.sqlalchemy import VECTOR
from sqlalchemy import ForeignKey, Index, Integer, String, Text, UniqueConstraint
from sqlalchemy.dialects.postgresql import JSONB
from sqlalchemy.dialects.postgresql import UUID as PGUUID
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.common.schemas import ChunkStrategy, DocumentStatus, ServiceCapability
from app.db.base import Base, TimestampMixin


class UserModel(TimestampMixin, Base):
    __tablename__ = "users"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    username: Mapped[str] = mapped_column(String(50), unique=True, nullable=False)
    password_hash: Mapped[str] = mapped_column(String(60), nullable=False)

    knowledge_bases: Mapped[list[KnowledgeBaseModel]] = relationship(back_populates="owner", cascade="all, delete-orphan")
    service_calls: Mapped[list[ServiceCallModel]] = relationship(back_populates="owner", cascade="all, delete-orphan")


class KnowledgeBaseModel(TimestampMixin, Base):
    __tablename__ = "knowledge_bases"
    __table_args__ = (UniqueConstraint("owner_id", "name", name="UQ_knowledge_bases_owner_name"),)

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    owner_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    name: Mapped[str] = mapped_column(String(100), nullable=False)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)
    document_count: Mapped[int] = mapped_column(Integer, default=0, server_default="0", nullable=False)
    chunk_count: Mapped[int] = mapped_column(Integer, default=0, server_default="0", nullable=False)

    owner: Mapped[UserModel] = relationship(back_populates="knowledge_bases")
    documents: Mapped[list[DocumentModel]] = relationship(back_populates="knowledge_base", cascade="all, delete-orphan")
    chunks: Mapped[list[ChunkModel]] = relationship(back_populates="knowledge_base", cascade="all, delete-orphan")


class DocumentModel(TimestampMixin, Base):
    __tablename__ = "documents"
    __table_args__ = (Index("IDX_documents_knowledge_base_updated_at", "knowledge_base_id", "updated_at"),)

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    knowledge_base_id: Mapped[int] = mapped_column(ForeignKey("knowledge_bases.id", ondelete="CASCADE"), nullable=False)
    name: Mapped[str] = mapped_column(String(255), nullable=False)
    storage_path: Mapped[str] = mapped_column(String(500), nullable=False)
    mime_type: Mapped[str] = mapped_column(String(150), nullable=False)
    file_size: Mapped[int] = mapped_column(Integer, nullable=False)
    status: Mapped[str] = mapped_column(String(20), default=DocumentStatus.PENDING.value, server_default="pending", nullable=False)
    strategy: Mapped[str] = mapped_column(String(30), nullable=False)
    chunk_size: Mapped[int] = mapped_column(Integer, default=1000, server_default="1000", nullable=False)
    chunk_overlap: Mapped[int] = mapped_column(Integer, default=100, server_default="100", nullable=False)
    chunk_count: Mapped[int] = mapped_column(Integer, default=0, server_default="0", nullable=False)
    import_type: Mapped[str] = mapped_column(String(30), default="local-upload", server_default="local-upload", nullable=False)
    error_message: Mapped[str | None] = mapped_column(Text, nullable=True)

    knowledge_base: Mapped[KnowledgeBaseModel] = relationship(back_populates="documents")
    chunks: Mapped[list[ChunkModel]] = relationship(back_populates="document", cascade="all, delete-orphan")


class ChunkModel(TimestampMixin, Base):
    __tablename__ = "chunks"
    __table_args__ = (
        UniqueConstraint("document_id", "chunk_no", name="UQ_chunks_document_no"),
        Index("IDX_chunks_knowledge_base_chunk_no", "knowledge_base_id", "chunk_no"),
    )

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    knowledge_base_id: Mapped[int] = mapped_column(ForeignKey("knowledge_bases.id", ondelete="CASCADE"), nullable=False)
    document_id: Mapped[int] = mapped_column(ForeignKey("documents.id", ondelete="CASCADE"), nullable=False)
    chunk_no: Mapped[int] = mapped_column(Integer, nullable=False)
    source_name: Mapped[str] = mapped_column(String(255), nullable=False)
    content: Mapped[str] = mapped_column(Text, nullable=False)
    char_count: Mapped[int] = mapped_column(Integer, nullable=False)
    embedding: Mapped[list[float] | None] = mapped_column(VECTOR(), nullable=True)
    metadata_: Mapped[dict[str, Any]] = mapped_column("metadata", JSONB, default=dict, server_default="{}", nullable=False)

    knowledge_base: Mapped[KnowledgeBaseModel] = relationship(back_populates="chunks")
    document: Mapped[DocumentModel] = relationship(back_populates="chunks")


class ServiceCallModel(TimestampMixin, Base):
    __tablename__ = "service_calls"
    __table_args__ = (Index("IDX_service_calls_owner_capability", "owner_id", "capability"),)

    id: Mapped[UUID] = mapped_column(PGUUID(as_uuid=True), primary_key=True, default=uuid4)
    owner_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False)
    capability: Mapped[str] = mapped_column(String(32), nullable=False)
    name: Mapped[str] = mapped_column(String(100), nullable=False)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)
    config: Mapped[dict[str, Any]] = mapped_column(JSONB, nullable=False)

    owner: Mapped[UserModel] = relationship(back_populates="service_calls")
    api_keys: Mapped[list[ApiKeyModel]] = relationship(back_populates="service_call", cascade="all, delete-orphan")


class ApiKeyModel(TimestampMixin, Base):
    __tablename__ = "api_keys"
    __table_args__ = (UniqueConstraint("key", name="UQ_api_keys_key"),)

    id: Mapped[UUID] = mapped_column(PGUUID(as_uuid=True), primary_key=True, default=uuid4)
    service_call_id: Mapped[UUID] = mapped_column(ForeignKey("service_calls.id", ondelete="CASCADE"), nullable=False)
    name: Mapped[str] = mapped_column(String(100), nullable=False)
    key: Mapped[str] = mapped_column(String(100), nullable=False)
    creator: Mapped[str] = mapped_column(String(50), nullable=False)

    service_call: Mapped[ServiceCallModel] = relationship(back_populates="api_keys")


__all__ = [
    "ApiKeyModel",
    "ChunkModel",
    "ChunkStrategy",
    "DocumentModel",
    "KnowledgeBaseModel",
    "ServiceCallModel",
    "ServiceCapability",
    "UserModel",
]
