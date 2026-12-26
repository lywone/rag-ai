/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.document;

import jakarta.validation.constraints.NotNull;

public record UpdateChunkEnabled(@NotNull(message = "请提供切片启用状态") Boolean enabled) {}
