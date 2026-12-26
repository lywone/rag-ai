/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;

public record RetrievalKnowledgeBase(
        @Min(value = 1, message = "知识库标识无效") long knowledgeBaseId,
        @DecimalMin(value = "0.1", message = "知识库权重不能小于 0.1")
                @DecimalMax(value = "1", message = "知识库权重不能大于 1")
                double weight) {}
