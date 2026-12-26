from functools import lru_cache
from pathlib import Path
from urllib.parse import quote_plus

from pydantic import SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=("../server/.env", ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
        case_sensitive=False,
    )

    app_name: str = "yw-rag-ai"
    app_version: str = "0.1.0"
    port: int = 3001
    cors_origin: str = "http://localhost:5173"

    database_host: str = "127.0.0.1"
    database_port: int = 5432
    database_user: str = "postgres"
    database_password: SecretStr = SecretStr("postgres")
    database_name: str = "yw_rag"

    jwt_secret: SecretStr = SecretStr("replace-with-a-random-secret-of-at-least-32-characters")
    jwt_expires_in_seconds: int = 86_400

    document_storage_path: Path = Path(".data/uploads")
    max_upload_size_bytes: int = 50 * 1024 * 1024

    openai_base_url: str = "https://ark.cn-beijing.volces.com/api/v3"
    openai_api_key: SecretStr | None = None
    rag_embedding_model: str = "doubao-embedding-vision"
    rag_embedding_timeout_ms: int = 30_000
    rag_chat_model: str = "doubao-seed-2.1-turbo"
    rag_chat_timeout_ms: int = 60_000
    rag_vision_model: str = "doubao-seed-2.1-turbo"
    rag_vision_timeout_ms: int = 60_000

    @field_validator("jwt_secret")
    @classmethod
    def validate_jwt_secret(cls, value: SecretStr) -> SecretStr:
        if len(value.get_secret_value()) < 32:
            raise ValueError("JWT_SECRET 长度不能少于 32 个字符")
        return value

    @property
    def database_url(self) -> str:
        password = quote_plus(self.database_password.get_secret_value())
        user = quote_plus(self.database_user)
        return f"postgresql+asyncpg://{user}:{password}@{self.database_host}:{self.database_port}/{self.database_name}"

    @property
    def cors_origins(self) -> list[str]:
        return [origin.strip() for origin in self.cors_origin.split(",") if origin.strip()]

    @property
    def openai_key(self) -> str | None:
        return self.openai_api_key.get_secret_value() if self.openai_api_key else None


@lru_cache
def get_settings() -> Settings:
    return Settings()
