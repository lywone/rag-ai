from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.exceptions import ConflictError, UnauthorizedError
from app.core.security import hash_password
from app.db.models import UserModel
from app.modules.users.repository import UserRepository
from app.modules.users.schemas import AuthCredentials, UserRead


class UserService:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session
        self.repository = UserRepository(session)

    async def register(self, credentials: AuthCredentials) -> UserRead:
        if await self.repository.find_by_username(credentials.username):
            raise ConflictError("用户名已存在")

        user = UserModel(username=credentials.username, password_hash=hash_password(credentials.password))
        try:
            await self.repository.add(user)
            await self.session.commit()
        except IntegrityError as error:
            await self.session.rollback()
            raise ConflictError("用户名已存在") from error
        return UserRead.model_validate(user)

    async def find_public_by_id(self, user_id: int) -> UserRead:
        user = await self.repository.find_by_id(user_id)
        if not user:
            raise UnauthorizedError("登录状态已失效")
        return UserRead.model_validate(user)
