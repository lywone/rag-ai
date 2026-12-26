from typing import Annotated

from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings, get_settings
from app.core.exceptions import UnauthorizedError
from app.core.security import decode_access_token
from app.db.session import get_session
from app.modules.users.schemas import UserRead
from app.modules.users.service import UserService

bearer_scheme = HTTPBearer(auto_error=False)


async def get_current_user(
    credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer_scheme)],
    session: Annotated[AsyncSession, Depends(get_session)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> UserRead:
    if not credentials or credentials.scheme.lower() != "bearer":
        raise UnauthorizedError("登录状态已失效")
    payload = decode_access_token(credentials.credentials, settings)
    return await UserService(session).find_public_by_id(payload["sub"])


CurrentUser = Annotated[UserRead, Depends(get_current_user)]
