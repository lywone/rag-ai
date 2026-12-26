/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgebase;

import jakarta.validation.constraints.Size;

public record UpdateKnowledgeBase(
        @Size(min = 1, max = 100, message = "知识库名称长度必须在 1 到 100 个字符之间")
                String name,
        @Size(max = 500, message = "知识库描述不能超过 500 个字符") String description) {}
