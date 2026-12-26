/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.document;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

public record ChunkRead(
        long id,
        long knowledgeBaseId,
        long documentId,
        int chunkNo,
        String sourceName,
        String content,
        int charCount,
        boolean embedded,
        boolean enabled,
        Map<String, Object> metadata,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static ChunkRead of(ChunkEntity entity) {
        Map<String, Object> metadata = entity.getMetadata() == null ? Map.of() : entity.getMetadata();
        return new ChunkRead(
                entity.getId(),
                entity.getKnowledgeBaseId(),
                entity.getDocumentId(),
                entity.getChunkNo(),
                entity.getSourceName(),
                entity.getContent(),
                entity.getCharCount(),
                entity.getEmbedding() != null,
                enabled(metadata),
                new LinkedHashMap<>(metadata),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private static boolean enabled(Map<String, Object> metadata) {
        Object enabled = metadata.get("enabled");
        if (enabled == null) {
            return true;
        }
        if (enabled instanceof Boolean value) {
            return value;
        }
        return Boolean.parseBoolean(String.valueOf(enabled));
    }
}
