/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.common;

/**
 * 业务异常，对应 FastAPI 中 AppError 及其子类的语义。
 */
public class AppException extends RuntimeException {

    private final int statusCode;
    private final String error;

    protected AppException(String message, int statusCode, String error) {
        super(message);
        this.statusCode = statusCode;
        this.error = error;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getError() {
        return error;
    }

    public static class BadRequest extends AppException {
        public BadRequest(String message) {
            super(message, 400, "Bad Request");
        }
    }

    public static class Unauthorized extends AppException {
        public Unauthorized(String message) {
            super(message, 401, "Unauthorized");
        }
    }

    public static class NotFound extends AppException {
        public NotFound(String message) {
            super(message, 404, "Not Found");
        }
    }

    public static class Conflict extends AppException {
        public Conflict(String message) {
            super(message, 409, "Conflict");
        }
    }

    public static class InternalServer extends AppException {
        public InternalServer(String message) {
            super(message, 500, "Internal Server Error");
        }
    }
}
