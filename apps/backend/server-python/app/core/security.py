from datetime import UTC, datetime, timedelta
from typing import Any

import jwt
from jwt import InvalidTokenError
from pwdlib import PasswordHash
from pwdlib.hashers.bcrypt import BcryptHasher

from app.core.config import Settings
from app.core.exceptions import UnauthorizedError

password_hash = PasswordHash((BcryptHasher(),))


def hash_password(password: str) -> str:
    return password_hash.hash(password)


def verify_password(password: str, password_digest: str) -> bool:
    return password_hash.verify(password, password_digest)


def create_access_token(user_id: int, username: str, settings: Settings) -> str:
    expires_at = datetime.now(UTC) + timedelta(seconds=settings.jwt_expires_in_seconds)
    return jwt.encode(
        {"sub": user_id, "username": username, "exp": expires_at},
        settings.jwt_secret.get_secret_value(),
        algorithm="HS256",
    )


def decode_access_token(token: str, settings: Settings) -> dict[str, Any]:
    try:
        payload = jwt.decode(
            token,
            settings.jwt_secret.get_secret_value(),
            algorithms=["HS256"],
            options={"verify_sub": False},
        )
        subject = payload.get("sub")
        if not isinstance(subject, (str, int)) or not str(subject).isdigit():
            raise UnauthorizedError("登录状态已失效")
        payload["sub"] = int(subject)
        return payload
    except UnauthorizedError:
        raise
    except InvalidTokenError as error:
        raise UnauthorizedError("登录状态已失效") from error
