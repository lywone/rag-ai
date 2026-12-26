from typing import Annotated

from fastapi import APIRouter, Depends, status
from sqlalchemy.ext.asyncio import AsyncSession

from app.common.schemas import ApiSuccess
from app.db.session import get_session
from app.modules.users.schemas import AuthCredentials, UserRead
from app.modules.users.service import UserService

router = APIRouter(prefix="/user", tags=["用户"])


@router.post("/register", response_model=ApiSuccess[UserRead], status_code=status.HTTP_201_CREATED)
async def register(body: AuthCredentials, session: Annotated[AsyncSession, Depends(get_session)]) -> ApiSuccess[UserRead]:
    return ApiSuccess(data=await UserService(session).register(body))
