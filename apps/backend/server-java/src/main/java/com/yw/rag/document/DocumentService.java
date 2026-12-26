/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.document;

import com.yw.rag.ai.AiEngineException;
import com.yw.rag.ai.DocumentChunkDraft;
import com.yw.rag.ai.DocumentProcessor;
import com.yw.rag.ai.EmbeddingEngine;
import com.yw.rag.common.AppException;
import com.yw.rag.common.ChunkStrategy;
import com.yw.rag.common.DeleteResult;
import com.yw.rag.common.DocumentStatus;
import com.yw.rag.config.AppProperties;
import com.yw.rag.knowledgebase.KnowledgeBaseService;
import com.yw.rag.storage.LocalFileStorage;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class DocumentService {

    public static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            ".csv", ".docx", ".jpeg", ".jpg", ".markdown", ".md", ".pdf", ".png", ".txt", ".webp", ".xls", ".xlsx");

    private final DocumentRepository documentRepository;
    private final ChunkRepository chunkRepository;
    private final KnowledgeBaseService knowledgeBaseService;
    private final DocumentProcessor documentProcessor;
    private final EmbeddingEngine embeddingEngine;
    private final LocalFileStorage storage;
    private final AppProperties appProperties;

    public List<DocumentRead> listDocuments(long ownerId, long knowledgeBaseId) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        return documentRepository.findByKnowledgeBaseIdOrderByUpdatedAtDesc(knowledgeBaseId).stream()
                .map(DocumentRead::of)
                .toList();
    }

    public List<ChunkRead> listChunks(long ownerId, long knowledgeBaseId) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        return chunkRepository.findByKnowledgeBaseIdOrderByChunkNoAscIdAsc(knowledgeBaseId).stream()
                .map(ChunkRead::of)
                .toList();
    }

    public DocumentRead upload(
            long ownerId,
            long knowledgeBaseId,
            MultipartFile upload,
            ChunkStrategy strategy,
            int chunkSize,
            int chunkOverlap) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        if (chunkOverlap >= chunkSize) {
            throw new AppException.BadRequest("重叠长度必须小于切片长度");
        }
        String fileName = normalizeUploadedFileName(upload.getOriginalFilename());
        if (fileName.isBlank()) {
            throw new AppException.BadRequest("请选择需要上传的文档");
        }
        String extension = extensionOf(fileName);
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new AppException.BadRequest("暂不支持该文件格式，请上传 PDF、图片、Excel、Word 或 Markdown 文件");
        }

        LocalFileStorage.StoredFile stored = storage.save(
                appProperties.documentStoragePath(), upload, extension, appProperties.maxUploadSizeBytes());

        DocumentEntity document = new DocumentEntity();
        document.setKnowledgeBaseId(knowledgeBaseId);
        document.setName(fileName);
        document.setStoragePath(stored.path().toString());
        document.setMimeType(
                upload.getContentType() == null ? "application/octet-stream" : upload.getContentType());
        document.setFileSize(stored.size());
        document.setStatus(DocumentStatus.PENDING.getValue());
        document.setStrategy(strategy.getValue());
        document.setChunkSize(chunkSize);
        document.setChunkOverlap(chunkOverlap);
        document.setChunkCount(0);
        document.setImportType("本地上传");
        try {
            documentRepository.saveAndFlush(document);
            knowledgeBaseService.refreshStats(knowledgeBaseId);
            return DocumentRead.of(document);
        } catch (RuntimeException exception) {
            storage.delete(stored.path().toString());
            throw exception;
        }
    }

    public DocumentRead process(long ownerId, long knowledgeBaseId, long documentId) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        DocumentEntity document = requireDocument(knowledgeBaseId, documentId);
        if (isProcessing(document)) {
            throw new AppException.Conflict("文档正在处理中");
        }
        if (DocumentStatus.CHUNKED.getValue().equals(document.getStatus())
                || DocumentStatus.COMPLETED.getValue().equals(document.getStatus())) {
            throw new AppException.Conflict("文档已完成切分");
        }

        document.setStatus(DocumentStatus.PROCESSING.getValue());
        document.setErrorMessage(null);
        documentRepository.saveAndFlush(document);
        try {
            List<DocumentChunkDraft> drafts = documentProcessor.createChunks(
                    Path.of(document.getStoragePath()),
                    document.getName(),
                    document.getMimeType(),
                    ChunkStrategy.from(document.getStrategy()),
                    document.getChunkSize(),
                    document.getChunkOverlap());
            chunkRepository.deleteAllByDocumentId(document.getId());
            List<ChunkEntity> chunks = new ArrayList<>(drafts.size());
            for (int index = 0; index < drafts.size(); index++) {
                DocumentChunkDraft draft = drafts.get(index);
                ChunkEntity chunk = new ChunkEntity();
                chunk.setKnowledgeBaseId(knowledgeBaseId);
                chunk.setDocumentId(document.getId());
                chunk.setChunkNo(index);
                chunk.setSourceName(document.getName());
                chunk.setContent(draft.content());
                chunk.setCharCount(draft.content().length());
                chunk.setEmbedding(null);
                chunk.setMetadata(new LinkedHashMap<>(draft.metadata()));
                chunks.add(chunk);
            }
            chunkRepository.saveAll(chunks);
            document.setStatus(DocumentStatus.CHUNKED.getValue());
            document.setChunkCount(drafts.size());
            document.setErrorMessage(null);
            documentRepository.saveAndFlush(document);
            knowledgeBaseService.refreshStats(knowledgeBaseId);
            return DocumentRead.of(document);
        } catch (Exception exception) {
            markProcessFailed(documentId, knowledgeBaseId, exception);
            if (exception instanceof AiEngineException aiEngineException) {
                throw new AppException.BadRequest(aiEngineException.getMessage());
            }
            throw new AppException.InternalServer("文档切分失败");
        }
    }

    public DocumentRead vectorize(long ownerId, long knowledgeBaseId, long documentId) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        DocumentEntity document = requireDocument(knowledgeBaseId, documentId);
        if (DocumentStatus.COMPLETED.getValue().equals(document.getStatus())) {
            throw new AppException.Conflict("文档已完成向量化");
        }
        if (isProcessing(document)) {
            throw new AppException.Conflict("文档正在处理中");
        }
        if (!DocumentStatus.CHUNKED.getValue().equals(document.getStatus())) {
            throw new AppException.Conflict("请先完成文档切分");
        }
        List<ChunkEntity> chunks = chunkRepository.findByDocumentIdOrderByChunkNoAscIdAsc(documentId);
        if (chunks.isEmpty()) {
            throw new AppException.BadRequest("文档没有可向量化的切片");
        }

        document.setStatus(DocumentStatus.EMBEDDING.getValue());
        document.setErrorMessage(null);
        documentRepository.saveAndFlush(document);
        try {
            List<float[]> embeddings = embeddingEngine.embedDocuments(
                    chunks.stream().map(ChunkEntity::getContent).toList());
            if (embeddings.size() != chunks.size()) {
                throw new AiEngineException("文档向量化服务返回的向量维度不一致");
            }
            for (int index = 0; index < chunks.size(); index++) {
                chunks.get(index).setEmbedding(embeddings.get(index));
            }
            chunkRepository.saveAll(chunks);
            document.setStatus(DocumentStatus.COMPLETED.getValue());
            document.setErrorMessage(null);
            documentRepository.saveAndFlush(document);
            return DocumentRead.of(document);
        } catch (Exception exception) {
            documentRepository.findById(documentId).ifPresent(current -> {
                current.setStatus(DocumentStatus.CHUNKED.getValue());
                current.setErrorMessage(errorMessage(exception, "文档向量化失败"));
                documentRepository.saveAndFlush(current);
            });
            if (exception instanceof AiEngineException aiEngineException) {
                throw new AppException.BadRequest(aiEngineException.getMessage());
            }
            throw new AppException.InternalServer("文档向量化失败");
        }
    }

    public DeleteResult deleteDocument(long ownerId, long knowledgeBaseId, long documentId) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        DocumentEntity document = requireDocument(knowledgeBaseId, documentId);
        String storagePath = document.getStoragePath();
        documentRepository.delete(document);
        documentRepository.flush();
        knowledgeBaseService.refreshStats(knowledgeBaseId);
        storage.delete(storagePath);
        return new DeleteResult((int) documentId);
    }

    public DeleteResult deleteChunk(long ownerId, long knowledgeBaseId, long chunkId) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        ChunkEntity chunk = chunkRepository
                .findByIdAndKnowledgeBaseId(chunkId, knowledgeBaseId)
                .orElseThrow(() -> new AppException.NotFound("切片不存在"));
        long documentId = chunk.getDocumentId();
        chunkRepository.delete(chunk);
        chunkRepository.flush();
        documentRepository.findById(documentId).ifPresent(document -> {
            document.setChunkCount(Math.max(0, document.getChunkCount() - 1));
            documentRepository.saveAndFlush(document);
        });
        knowledgeBaseService.refreshStats(knowledgeBaseId);
        return new DeleteResult((int) chunkId);
    }

    public ChunkRead updateChunkEnabled(long ownerId, long knowledgeBaseId, long chunkId, boolean enabled) {
        knowledgeBaseService.requireOwned(ownerId, knowledgeBaseId);
        ChunkEntity chunk = chunkRepository
                .findByIdAndKnowledgeBaseId(chunkId, knowledgeBaseId)
                .orElseThrow(() -> new AppException.NotFound("切片不存在"));
        Map<String, Object> metadata =
                chunk.getMetadata() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(chunk.getMetadata());
        metadata.put("enabled", enabled);
        chunk.setMetadata(metadata);
        chunkRepository.saveAndFlush(chunk);
        return ChunkRead.of(chunk);
    }

    private DocumentEntity requireDocument(long knowledgeBaseId, long documentId) {
        return documentRepository
                .findByIdAndKnowledgeBaseId(documentId, knowledgeBaseId)
                .orElseThrow(() -> new AppException.NotFound("文档不存在"));
    }

    private void markProcessFailed(long documentId, long knowledgeBaseId, Exception exception) {
        documentRepository.findById(documentId).ifPresent(document -> {
            chunkRepository.deleteAllByDocumentId(documentId);
            document.setStatus(DocumentStatus.FAILED.getValue());
            document.setChunkCount(0);
            document.setErrorMessage(errorMessage(exception, "文档切分失败"));
            documentRepository.saveAndFlush(document);
            knowledgeBaseService.refreshStats(knowledgeBaseId);
        });
    }

    private boolean isProcessing(DocumentEntity document) {
        return DocumentStatus.PROCESSING.getValue().equals(document.getStatus())
                || DocumentStatus.EMBEDDING.getValue().equals(document.getStatus());
    }

    private String errorMessage(Exception exception, String fallback) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? fallback : message;
    }

    /**
     * 浏览器可能以 latin-1 传递 UTF-8 文件名，这里按 FastAPI 侧逻辑做一次还原。
     */
    private String normalizeUploadedFileName(String fileName) {
        if (fileName == null) {
            return "";
        }
        if (!fileName.chars().allMatch(character -> character <= 255)) {
            return fileName;
        }
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(StandardCharsets.ISO_8859_1.encode(fileName))
                    .toString();
        } catch (Exception exception) {
            return fileName;
        }
    }

    private String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot).toLowerCase();
    }
}
