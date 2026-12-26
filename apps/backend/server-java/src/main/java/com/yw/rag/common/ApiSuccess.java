/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.common;

public record ApiSuccess<T>(T data, boolean success) {

    public static <T> ApiSuccess<T> of(T data) {
        return new ApiSuccess<>(data, true);
    }
}
