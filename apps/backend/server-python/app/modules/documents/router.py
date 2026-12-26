from typing import Annotated

from fastapi import APIRouter, Depends, File, Form, UploadFile
from sqlalchemy.ext.asyncio import AsyncSession

from app.ai.document_processor import DocumentProcessor
from app.ai.embedding_engine import EmbeddingEngine
from app.ai.image_understanding import ImageUnderstandingEngine
from app.common.schemas import ApiSuccess, ChunkStrategy, DeleteResult
from app.core.config import Settings, get_settings
from app.db.session import get_session
from app.modules.auth.dependencies import get_current_user
from app.modules.documents.schemas import ChunkRead, DocumentRead, UpdateChunkEnabled, UploadDocumentOptions
from app.modules.documents.service import DocumentService
from app.modules.users.schemas import UserRead

router = APIRouter(prefix="/knowledge-bases/{knowledge_base_id}", tags=["documents"])


def get_document_service(
    session: Annotated[AsyncSession, Depends(get_session)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> DocumentService:
    image_engine = ImageUnderstandingEngine(settings)
    return DocumentService(
        session,
        settings,
        DocumentProcessor(image_engine),
        EmbeddingEngine(settings),
    )


@router.get("/documents", response_model=ApiSuccess[list[DocumentRead]])
async def list_documents(
    knowledge_base_id: int,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
) -> ApiSuccess[list[DocumentRead]]:
    return ApiSuccess(data=await service.list_documents(user.id, knowledge_base_id))


@router.post("/documents", response_model=ApiSuccess[DocumentRead])
async def upload_document(
    knowledge_base_id: int,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
    file: Annotated[UploadFile, File()],
    strategy: Annotated[ChunkStrategy, Form()] = ChunkStrategy.INTELLIGENT,
    chunk_size: Annotated[int, Form(alias="chunkSize", ge=100, le=4000)] = 1000,
    chunk_overlap: Annotated[int, Form(alias="chunkOverlap", ge=0, le=3999)] = 100,
) -> ApiSuccess[DocumentRead]:
    options = UploadDocumentOptions(strategy=strategy, chunk_size=chunk_size, chunk_overlap=chunk_overlap)
    return ApiSuccess(data=await service.upload(user.id, knowledge_base_id, file, options))


@router.post("/documents/{document_id}/process", response_model=ApiSuccess[DocumentRead])
async def process_document(
    knowledge_base_id: int,
    document_id: int,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
) -> ApiSuccess[DocumentRead]:
    return ApiSuccess(data=await service.process(user.id, knowledge_base_id, document_id))


@router.post("/documents/{document_id}/vectorize", response_model=ApiSuccess[DocumentRead])
async def vectorize_document(
    knowledge_base_id: int,
    document_id: int,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
) -> ApiSuccess[DocumentRead]:
    return ApiSuccess(data=await service.vectorize(user.id, knowledge_base_id, document_id))


@router.delete("/documents/{document_id}", response_model=ApiSuccess[DeleteResult])
async def delete_document(
    knowledge_base_id: int,
    document_id: int,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
) -> ApiSuccess[DeleteResult]:
    return ApiSuccess(data=await service.delete_document(user.id, knowledge_base_id, document_id))


@router.get("/chunks", response_model=ApiSuccess[list[ChunkRead]])
async def list_chunks(
    knowledge_base_id: int,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
) -> ApiSuccess[list[ChunkRead]]:
    return ApiSuccess(data=await service.list_chunks(user.id, knowledge_base_id))


@router.patch("/chunks/{chunk_id}/enabled", response_model=ApiSuccess[ChunkRead])
async def update_chunk_enabled(
    knowledge_base_id: int,
    chunk_id: int,
    body: UpdateChunkEnabled,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
) -> ApiSuccess[ChunkRead]:
    return ApiSuccess(data=await service.update_chunk_enabled(user.id, knowledge_base_id, chunk_id, body.enabled))


@router.delete("/chunks/{chunk_id}", response_model=ApiSuccess[DeleteResult])
async def delete_chunk(
    knowledge_base_id: int,
    chunk_id: int,
    user: Annotated[UserRead, Depends(get_current_user)],
    service: Annotated[DocumentService, Depends(get_document_service)],
) -> ApiSuccess[DeleteResult]:
    return ApiSuccess(data=await service.delete_chunk(user.id, knowledge_base_id, chunk_id))
