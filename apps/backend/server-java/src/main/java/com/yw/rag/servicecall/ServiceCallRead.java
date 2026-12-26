/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import com.yw.rag.common.ServiceCapability;
import com.yw.rag.retrieval.RetrievalConfig;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ServiceCallRead(
        UUID id,
        ServiceCapability capability,
        String name,
        String description,
        RetrievalConfig config,
        List<ApiKeyRead> apiKeys,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {}
