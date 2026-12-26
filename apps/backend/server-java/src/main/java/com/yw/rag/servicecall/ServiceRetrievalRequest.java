/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ServiceRetrievalRequest(
        @NotBlank(message = "请输入要检索的内容")
                @Size(max = 1500, message = "检索内容不能超过 1500 个字符")
                String query) {}
