"""建立 FastAPI 服务端数据库基线。

Revision ID: 20261107_0001
Revises:
Create Date: 2026-11-07 00:00:00
"""

from collections.abc import Sequence

import sqlalchemy as sa
from alembic import op
from pgvector.sqlalchemy import VECTOR
from sqlalchemy.dialects import postgresql

revision: str = "20261107_0001"
down_revision: str | None = None
branch_labels: str | Sequence[str] | None = None
depends_on: str | Sequence[str] | None = None


def upgrade() -> None:
    op.execute("CREATE EXTENSION IF NOT EXISTS vector")
    op.create_table(
        "users",
        sa.Column("id", sa.Integer(), autoincrement=True, nullable=False),
        sa.Column("username", sa.String(length=50), nullable=False),
        sa.Column("password_hash", sa.String(length=60), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.PrimaryKeyConstraint("id", name="PK_users"),
        sa.UniqueConstraint("username", name="UQ_users_username"),
    )
    op.create_table(
        "knowledge_bases",
        sa.Column("id", sa.Integer(), autoincrement=True, nullable=False),
        sa.Column("owner_id", sa.Integer(), nullable=False),
        sa.Column("name", sa.String(length=100), nullable=False),
        sa.Column("description", sa.Text(), nullable=True),
        sa.Column("document_count", sa.Integer(), server_default="0", nullable=False),
        sa.Column("chunk_count", sa.Integer(), server_default="0", nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.ForeignKeyConstraint(["owner_id"], ["users.id"], ondelete="CASCADE", name="FK_knowledge_bases_owner_id_users"),
        sa.PrimaryKeyConstraint("id", name="PK_knowledge_bases"),
        sa.UniqueConstraint("owner_id", "name", name="UQ_knowledge_bases_owner_name"),
    )
    op.create_table(
        "documents",
        sa.Column("id", sa.Integer(), autoincrement=True, nullable=False),
        sa.Column("knowledge_base_id", sa.Integer(), nullable=False),
        sa.Column("name", sa.String(length=255), nullable=False),
        sa.Column("storage_path", sa.String(length=500), nullable=False),
        sa.Column("mime_type", sa.String(length=150), nullable=False),
        sa.Column("file_size", sa.Integer(), nullable=False),
        sa.Column("status", sa.String(length=20), server_default="pending", nullable=False),
        sa.Column("strategy", sa.String(length=30), nullable=False),
        sa.Column("chunk_size", sa.Integer(), server_default="1000", nullable=False),
        sa.Column("chunk_overlap", sa.Integer(), server_default="100", nullable=False),
        sa.Column("chunk_count", sa.Integer(), server_default="0", nullable=False),
        sa.Column("import_type", sa.String(length=30), server_default="local-upload", nullable=False),
        sa.Column("error_message", sa.Text(), nullable=True),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.ForeignKeyConstraint(
            ["knowledge_base_id"], ["knowledge_bases.id"], ondelete="CASCADE", name="FK_documents_knowledge_base_id_knowledge_bases"
        ),
        sa.PrimaryKeyConstraint("id", name="PK_documents"),
    )
    op.create_index("IDX_documents_knowledge_base_updated_at", "documents", ["knowledge_base_id", "updated_at"])
    op.create_table(
        "chunks",
        sa.Column("id", sa.Integer(), autoincrement=True, nullable=False),
        sa.Column("knowledge_base_id", sa.Integer(), nullable=False),
        sa.Column("document_id", sa.Integer(), nullable=False),
        sa.Column("chunk_no", sa.Integer(), nullable=False),
        sa.Column("source_name", sa.String(length=255), nullable=False),
        sa.Column("content", sa.Text(), nullable=False),
        sa.Column("char_count", sa.Integer(), nullable=False),
        sa.Column("embedding", VECTOR(), nullable=True),
        sa.Column("metadata", postgresql.JSONB(astext_type=sa.Text()), server_default=sa.text("'{}'::jsonb"), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.ForeignKeyConstraint(["document_id"], ["documents.id"], ondelete="CASCADE", name="FK_chunks_document_id_documents"),
        sa.ForeignKeyConstraint(
            ["knowledge_base_id"], ["knowledge_bases.id"], ondelete="CASCADE", name="FK_chunks_knowledge_base_id_knowledge_bases"
        ),
        sa.PrimaryKeyConstraint("id", name="PK_chunks"),
        sa.UniqueConstraint("document_id", "chunk_no", name="UQ_chunks_document_no"),
    )
    op.create_index("IDX_chunks_knowledge_base_chunk_no", "chunks", ["knowledge_base_id", "chunk_no"])
    op.create_table(
        "service_calls",
        sa.Column("id", postgresql.UUID(as_uuid=True), nullable=False),
        sa.Column("owner_id", sa.Integer(), nullable=False),
        sa.Column("capability", sa.String(length=32), nullable=False),
        sa.Column("name", sa.String(length=100), nullable=False),
        sa.Column("description", sa.Text(), nullable=True),
        sa.Column("config", postgresql.JSONB(astext_type=sa.Text()), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.ForeignKeyConstraint(["owner_id"], ["users.id"], ondelete="CASCADE", name="FK_service_calls_owner_id_users"),
        sa.PrimaryKeyConstraint("id", name="PK_service_calls"),
    )
    op.create_index("IDX_service_calls_owner_capability", "service_calls", ["owner_id", "capability"])
    op.create_table(
        "api_keys",
        sa.Column("id", postgresql.UUID(as_uuid=True), nullable=False),
        sa.Column("service_call_id", postgresql.UUID(as_uuid=True), nullable=False),
        sa.Column("name", sa.String(length=100), nullable=False),
        sa.Column("key", sa.String(length=100), nullable=False),
        sa.Column("creator", sa.String(length=50), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), server_default=sa.text("now()"), nullable=False),
        sa.ForeignKeyConstraint(
            ["service_call_id"], ["service_calls.id"], ondelete="CASCADE", name="FK_api_keys_service_call_id_service_calls"
        ),
        sa.PrimaryKeyConstraint("id", name="PK_api_keys"),
        sa.UniqueConstraint("key", name="UQ_api_keys_key"),
    )


def downgrade() -> None:
    op.drop_table("api_keys")
    op.drop_index("IDX_service_calls_owner_capability", table_name="service_calls")
    op.drop_table("service_calls")
    op.drop_index("IDX_chunks_knowledge_base_chunk_no", table_name="chunks")
    op.drop_table("chunks")
    op.drop_index("IDX_documents_knowledge_base_updated_at", table_name="documents")
    op.drop_table("documents")
    op.drop_table("knowledge_bases")
    op.drop_table("users")
