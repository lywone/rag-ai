/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ServiceChatRequest(
        @NotBlank(message = "请输入提问内容")
                @Size(max = 1500, message = "提问内容不能超过 1500 个字符")
                String message,
        @Size(min = 1, max = 1500, message = "提问内容长度必须在 1 到 1500 个字符之间") String query,
        @Size(min = 1, max = 100, message = "会话标识长度必须在 1 到 100 个字符之间") String conversationId) {}
