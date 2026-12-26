import pytest

from app.core.config import Settings
from app.core.exceptions import UnauthorizedError
from app.core.security import create_access_token, decode_access_token, hash_password, verify_password


def settings() -> Settings:
    return Settings(
        _env_file=None,
        jwt_secret="test-secret-with-at-least-thirty-two-characters",
    )


def test_password_hash_round_trip() -> None:
    password = "password123"
    digest = hash_password(password)

    assert digest != password
    assert verify_password(password, digest)
    assert not verify_password("wrong-password", digest)


def test_access_token_round_trip() -> None:
    token = create_access_token(7, "lyy", settings())

    payload = decode_access_token(token, settings())

    assert payload["sub"] == 7
    assert payload["username"] == "lyy"


def test_invalid_access_token_is_rejected() -> None:
    with pytest.raises(UnauthorizedError, match="登录状态已失效"):
        decode_access_token("invalid-token", settings())
