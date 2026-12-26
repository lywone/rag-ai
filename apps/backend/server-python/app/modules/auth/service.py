from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.exceptions import UnauthorizedError
from app.core.security import create_access_token, verify_password
from app.modules.users.repository import UserRepository
from app.modules.users.schemas import LoginCredentials, LoginData, UserRead


class AuthService:
    def __init__(self, session: AsyncSession, settings: Settings) -> None:
        self.repository = UserRepository(session)
        self.settings = settings

    async def login(self, credentials: LoginCredentials) -> LoginData:
        user = await self.repository.find_by_username(credentials.username)
        if not user or not verify_password(credentials.password, user.password_hash):
            raise UnauthorizedError("用户名或密码错误")
        public_user = UserRead.model_validate(user)
        return LoginData(
            access_token=create_access_token(user.id, user.username, self.settings),
            user=public_user,
        )
