from typing import Annotated

from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from app.common.schemas import ApiSuccess
from app.core.config import Settings, get_settings
from app.db.session import get_session
from app.modules.auth.dependencies import CurrentUser
from app.modules.auth.service import AuthService
from app.modules.users.schemas import LoginCredentials, LoginData, UserRead

router = APIRouter(tags=["鉴权"])


@router.post("/auth/login", response_model=ApiSuccess[LoginData])
async def login(
    body: LoginCredentials,
    session: Annotated[AsyncSession, Depends(get_session)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> ApiSuccess[LoginData]:
    return ApiSuccess(data=await AuthService(session, settings).login(body))


@router.post("/auth/logout")
async def logout(_: CurrentUser) -> dict[str, bool]:
    return {"success": True}


@router.get("/currentUser", response_model=ApiSuccess[UserRead])
async def current_user(user: CurrentUser) -> ApiSuccess[UserRead]:
    return ApiSuccess(data=user)
