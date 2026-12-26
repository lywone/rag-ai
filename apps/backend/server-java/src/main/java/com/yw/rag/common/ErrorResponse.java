/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.common;

/**
 * 统一错误响应体：{"error": "...", "message": "...", "statusCode": 400}
 */
public record ErrorResponse(String error, Object message, int statusCode) {}
