/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import com.yw.rag.common.ServiceCapability;
import com.yw.rag.retrieval.RetrievalConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateServiceCall(
        @NotNull(message = "请选择服务能力") ServiceCapability capability,
        @NotBlank(message = "服务名称不能为空")
                @Size(max = 100, message = "服务名称不能超过 100 个字符")
                String name,
        @Size(max = 500, message = "服务描述不能超过 500 个字符") String description,
        @NotNull(message = "请提供检索配置") @Valid RetrievalConfig config) {}
