/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateApiKey(
        @NotBlank(message = "API Key 名称不能为空")
                @Size(max = 100, message = "API Key 名称不能超过 100 个字符")
                String name) {

    public CreateApiKey {
        name = name == null || name.isBlank() ? "默认 API Key" : name.strip();
    }
}
