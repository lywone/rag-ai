/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import java.util.Map;

public record RetrievalResult(
        long chunkId,
        long knowledgeBaseId,
        String knowledgeBaseName,
        long documentId,
        String sourceName,
        String content,
        double score,
        Map<String, Object> metadata) {}
