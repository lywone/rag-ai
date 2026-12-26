/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginCredentials(
        @NotBlank(message = "用户名不能为空")
                @Size(min = 3, max = 50, message = "用户名长度必须在 3 到 50 个字符之间")
                String username,
        @NotBlank(message = "密码不能为空")
                @Size(min = 8, max = 72, message = "密码长度必须在 8 到 72 个字符之间")
                String password) {}
