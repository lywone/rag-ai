/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgebase;

import java.time.OffsetDateTime;

public record KnowledgeBaseRead(
        long id,
        String name,
        String description,
        int documentCount,
        int chunkCount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static KnowledgeBaseRead of(KnowledgeBaseEntity entity) {
        return new KnowledgeBaseRead(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getDocumentCount(),
                entity.getChunkCount(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
