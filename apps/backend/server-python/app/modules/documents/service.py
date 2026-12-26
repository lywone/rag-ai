from pathlib import Path

from fastapi import UploadFile
from sqlalchemy.ext.asyncio import AsyncSession

from app.ai.document_processor import DocumentProcessor
from app.ai.embedding_engine import EmbeddingEngine
from app.ai.errors import AiEngineError
from app.common.schemas import ChunkStrategy, DeleteResult, DocumentStatus
from app.core.config import Settings
from app.core.exceptions import BadRequestError, ConflictError, InternalServerError, NotFoundError
from app.db.models import ChunkModel, DocumentModel
from app.modules.documents.repository import DocumentRepository
from app.modules.documents.schemas import ChunkRead, DocumentRead, UploadDocumentOptions
from app.modules.knowledge_bases.service import KnowledgeBaseService
from app.storage.local import LocalFileStorage

SUPPORTED_EXTENSIONS = {
    ".csv",
    ".docx",
    ".jpeg",
    ".jpg",
    ".markdown",
    ".md",
    ".pdf",
    ".png",
    ".txt",
    ".webp",
    ".xls",
    ".xlsx",
}


def normalize_uploaded_file_name(file_name: str) -> str:
    if any(ord(character) > 255 for character in file_name):
        return file_name
    try:
        return file_name.encode("latin-1").decode("utf-8")
    except UnicodeError:
        return file_name


class DocumentService:
    def __init__(
        self,
        session: AsyncSession,
        settings: Settings,
        processor: DocumentProcessor,
        embedding_engine: EmbeddingEngine,
    ) -> None:
        self.session = session
        self.repository = DocumentRepository(session)
        self.knowledge_bases = KnowledgeBaseService(session)
        self.storage = LocalFileStorage(settings.document_storage_path, settings.max_upload_size_bytes)
        self.processor = processor
        self.embedding_engine = embedding_engine

    async def list_documents(self, owner_id: int, knowledge_base_id: int) -> list[DocumentRead]:
        await self.knowledge_bases.require_owned(owner_id, knowledge_base_id)
        return [self._document_read(item) for item in await self.repository.list_documents(knowledge_base_id)]

    async def list_chunks(self, owner_id: int, knowledge_base_id: int) -> list[ChunkRead]:
        await self.knowledge_bases.require_owned(owner_id, knowledge_base_id)
        return [self._chunk_read(item) for item in await self.repository.list_chunks(knowledge_base_id)]

    async def upload(
        self,
        owner_id: int,
        knowledge_base_id: int,
        upload: UploadFile,
        options: UploadDocumentOptions,
    ) -> DocumentRead:
        await self.knowledge_bases.require_owned(owner_id, knowledge_base_id)
        file_name = normalize_uploaded_file_name(upload.filename or "")
        if not file_name:
            raise BadRequestError("请选择需要上传的文档")
        extension = Path(file_name).suffix.lower()
        if extension not in SUPPORTED_EXTENSIONS:
            raise BadRequestError("暂不支持该文件格式，请上传 PDF、图片、Excel、Word 或 Markdown 文件")

        storage_path, size = await self.storage.save(upload, extension)
        document = DocumentModel(
            knowledge_base_id=knowledge_base_id,
            name=file_name,
            storage_path=str(storage_path),
            mime_type=upload.content_type or "application/octet-stream",
            file_size=size,
            status=DocumentStatus.PENDING.value,
            strategy=options.strategy.value,
            chunk_size=options.chunk_size,
            chunk_overlap=options.chunk_overlap,
            chunk_count=0,
            import_type="本地上传",
            error_message=None,
        )
        try:
            self.session.add(document)
            await self.session.flush()
            await self.repository.refresh_stats(knowledge_base_id)
            await self.session.commit()
            await self.session.refresh(document)
            return self._document_read(document)
        except Exception:
            await self.session.rollback()
            await self.storage.delete(storage_path)
            raise

    async def process(self, owner_id: int, knowledge_base_id: int, document_id: int) -> DocumentRead:
        document = await self._require_document(owner_id, knowledge_base_id, document_id)
        if document.status in {DocumentStatus.PROCESSING.value, DocumentStatus.EMBEDDING.value}:
            raise ConflictError("文档正在处理中")
        if document.status in {DocumentStatus.CHUNKED.value, DocumentStatus.COMPLETED.value}:
            raise ConflictError("文档已完成切分")

        document.status = DocumentStatus.PROCESSING.value
        document.error_message = None
        await self.session.commit()
        try:
            drafts = await self.processor.create_chunks(
                Path(document.storage_path),
                document.name,
                document.mime_type,
                ChunkStrategy(document.strategy),
                document.chunk_size,
                document.chunk_overlap,
            )
            await self.repository.delete_document_chunks(document.id)
            self.session.add_all(
                [
                    ChunkModel(
                        knowledge_base_id=knowledge_base_id,
                        document_id=document.id,
                        chunk_no=index,
                        source_name=document.name,
                        content=draft.content,
                        char_count=len(draft.content),
                        embedding=None,
                        metadata_=draft.metadata,
                    )
                    for index, draft in enumerate(drafts)
                ]
            )
            document.status = DocumentStatus.CHUNKED.value
            document.chunk_count = len(drafts)
            document.error_message = None
            await self.session.flush()
            await self.repository.refresh_stats(knowledge_base_id)
            await self.session.commit()
            await self.session.refresh(document)
            return self._document_read(document)
        except Exception as error:
            await self._mark_process_failed(document_id, knowledge_base_id, error)
            if isinstance(error, AiEngineError):
                raise BadRequestError(str(error)) from error
            raise InternalServerError("文档切分失败") from error

    async def vectorize(self, owner_id: int, knowledge_base_id: int, document_id: int) -> DocumentRead:
        document = await self._require_document(owner_id, knowledge_base_id, document_id)
        if document.status == DocumentStatus.COMPLETED.value:
            raise ConflictError("文档已完成向量化")
        if document.status in {DocumentStatus.PROCESSING.value, DocumentStatus.EMBEDDING.value}:
            raise ConflictError("文档正在处理中")
        if document.status != DocumentStatus.CHUNKED.value:
            raise ConflictError("请先完成文档切分")
        chunks = await self.repository.list_document_chunks(knowledge_base_id, document_id)
        if not chunks:
            raise BadRequestError("文档没有可向量化的切片")

        document.status = DocumentStatus.EMBEDDING.value
        document.error_message = None
        await self.session.commit()
        try:
            embeddings = await self.embedding_engine.embed_documents([chunk.content for chunk in chunks])
            dimensions = len(embeddings[0]) if embeddings else 0
            if not dimensions or any(len(embedding) != dimensions for embedding in embeddings):
                raise AiEngineError("文档向量化服务返回的向量维度不一致")
            for chunk, embedding in zip(chunks, embeddings, strict=True):
                chunk.embedding = embedding
            document.status = DocumentStatus.COMPLETED.value
            document.error_message = None
            await self.session.commit()
            await self.session.refresh(document)
            return self._document_read(document)
        except Exception as error:
            await self.session.rollback()
            current = await self.session.get(DocumentModel, document_id)
            if current:
                current.status = DocumentStatus.CHUNKED.value
                current.error_message = str(error) or "文档向量化失败"
                await self.session.commit()
            if isinstance(error, AiEngineError):
                raise BadRequestError(str(error)) from error
            raise InternalServerError("文档向量化失败") from error

    async def delete_document(self, owner_id: int, knowledge_base_id: int, document_id: int) -> DeleteResult:
        document = await self._require_document(owner_id, knowledge_base_id, document_id)
        storage_path = document.storage_path
        await self.session.delete(document)
        await self.session.flush()
        await self.repository.refresh_stats(knowledge_base_id)
        await self.session.commit()
        await self.storage.delete(storage_path)
        return DeleteResult(id=document_id)

    async def delete_chunk(self, owner_id: int, knowledge_base_id: int, chunk_id: int) -> DeleteResult:
        await self.knowledge_bases.require_owned(owner_id, knowledge_base_id)
        chunk = await self.repository.find_chunk(knowledge_base_id, chunk_id)
        if chunk is None:
            raise NotFoundError("切片不存在")
        document_id = chunk.document_id
        await self.session.delete(chunk)
        await self.session.flush()
        document = await self.session.get(DocumentModel, document_id)
        if document:
            document.chunk_count = max(0, document.chunk_count - 1)
        await self.repository.refresh_stats(knowledge_base_id)
        await self.session.commit()
        return DeleteResult(id=chunk_id)

    async def update_chunk_enabled(self, owner_id: int, knowledge_base_id: int, chunk_id: int, enabled: bool) -> ChunkRead:
        await self.knowledge_bases.require_owned(owner_id, knowledge_base_id)
        chunk = await self.repository.find_chunk(knowledge_base_id, chunk_id)
        if chunk is None:
            raise NotFoundError("切片不存在")
        chunk.metadata_ = {**chunk.metadata_, "enabled": enabled}
        await self.session.commit()
        await self.session.refresh(chunk)
        return self._chunk_read(chunk)

    async def _require_document(self, owner_id: int, knowledge_base_id: int, document_id: int) -> DocumentModel:
        await self.knowledge_bases.require_owned(owner_id, knowledge_base_id)
        document = await self.repository.find_document(knowledge_base_id, document_id)
        if document is None:
            raise NotFoundError("文档不存在")
        return document

    async def _mark_process_failed(self, document_id: int, knowledge_base_id: int, error: Exception) -> None:
        await self.session.rollback()
        document = await self.session.get(DocumentModel, document_id)
        if document:
            await self.repository.delete_document_chunks(document_id)
            document.status = DocumentStatus.FAILED.value
            document.chunk_count = 0
            document.error_message = str(error) or "文档切分失败"
            await self.session.flush()
            await self.repository.refresh_stats(knowledge_base_id)
            await self.session.commit()

    @staticmethod
    def _document_read(document: DocumentModel) -> DocumentRead:
        return DocumentRead.model_validate(document)

    @staticmethod
    def _chunk_read(chunk: ChunkModel) -> ChunkRead:
        return ChunkRead(
            id=chunk.id,
            knowledge_base_id=chunk.knowledge_base_id,
            document_id=chunk.document_id,
            chunk_no=chunk.chunk_no,
            source_name=chunk.source_name,
            content=chunk.content,
            char_count=chunk.char_count,
            embedded=chunk.embedding is not None,
            enabled=bool(chunk.metadata_.get("enabled", True)),
            metadata=chunk.metadata_,
            created_at=chunk.created_at,
            updated_at=chunk.updated_at,
        )
