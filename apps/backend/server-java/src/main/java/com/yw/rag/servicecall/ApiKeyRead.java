/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ApiKeyRead(
        UUID id,
        UUID serviceCallId,
        String name,
        String key,
        String creator,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static ApiKeyRead of(ApiKeyEntity entity) {
        return new ApiKeyRead(
                entity.getId(),
                entity.getServiceCallId(),
                entity.getName(),
                entity.getKey(),
                entity.getCreator(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
