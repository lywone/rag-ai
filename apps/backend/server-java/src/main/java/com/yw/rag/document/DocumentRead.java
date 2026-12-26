/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.document;

import com.yw.rag.common.ChunkStrategy;
import com.yw.rag.common.DocumentStatus;
import java.time.OffsetDateTime;

public record DocumentRead(
        long id,
        long knowledgeBaseId,
        String name,
        DocumentStatus status,
        ChunkStrategy strategy,
        int chunkSize,
        int chunkOverlap,
        int chunkCount,
        String importType,
        String mimeType,
        int fileSize,
        String errorMessage,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static DocumentRead of(DocumentEntity entity) {
        return new DocumentRead(
                entity.getId(),
                entity.getKnowledgeBaseId(),
                entity.getName(),
                DocumentStatus.from(entity.getStatus()),
                ChunkStrategy.from(entity.getStrategy()),
                entity.getChunkSize(),
                entity.getChunkOverlap(),
                entity.getChunkCount(),
                entity.getImportType(),
                entity.getMimeType(),
                entity.getFileSize(),
                entity.getErrorMessage(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
