import logging
from http import HTTPStatus
from typing import Any

from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

logger = logging.getLogger(__name__)


class AppError(Exception):
    def __init__(self, message: str, status_code: int, error: str | None = None) -> None:
        super().__init__(message)
        self.message = message
        self.status_code = status_code
        self.error = error or HTTPStatus(status_code).phrase


class BadRequestError(AppError):
    def __init__(self, message: str) -> None:
        super().__init__(message, 400, "Bad Request")


class UnauthorizedError(AppError):
    def __init__(self, message: str) -> None:
        super().__init__(message, 401, "Unauthorized")


class NotFoundError(AppError):
    def __init__(self, message: str) -> None:
        super().__init__(message, 404, "Not Found")


class ConflictError(AppError):
    def __init__(self, message: str) -> None:
        super().__init__(message, 409, "Conflict")


class InternalServerError(AppError):
    def __init__(self, message: str) -> None:
        super().__init__(message, 500, "Internal Server Error")


def error_payload(status_code: int, error: str, message: str | list[str]) -> dict[str, Any]:
    return {"error": error, "message": message, "statusCode": status_code}


def install_exception_handlers(app: FastAPI) -> None:
    @app.exception_handler(AppError)
    async def handle_app_error(_: Request, exc: AppError) -> JSONResponse:
        return JSONResponse(status_code=exc.status_code, content=error_payload(exc.status_code, exc.error, exc.message))

    @app.exception_handler(RequestValidationError)
    async def handle_validation_error(_: Request, exc: RequestValidationError) -> JSONResponse:
        messages = [str(error.get("msg", "请求参数无效")).removeprefix("Value error, ") for error in exc.errors()]
        return JSONResponse(status_code=400, content=error_payload(400, "Bad Request", messages))

    @app.exception_handler(HTTPException)
    async def handle_http_error(_: Request, exc: HTTPException) -> JSONResponse:
        message = exc.detail if isinstance(exc.detail, (str, list)) else "请求失败"
        return JSONResponse(
            status_code=exc.status_code,
            content=error_payload(exc.status_code, HTTPStatus(exc.status_code).phrase, message),
            headers=exc.headers,
        )

    @app.exception_handler(Exception)
    async def handle_unexpected_error(_: Request, exc: Exception) -> JSONResponse:
        logger.exception("Unhandled application error", exc_info=exc)
        return JSONResponse(
            status_code=500,
            content=error_payload(500, "Internal Server Error", "服务器内部错误"),
        )
