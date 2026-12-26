from typing import Annotated

from pydantic import Field, StringConstraints

from app.common.schemas import ApiModel

Username = Annotated[
    str,
    StringConstraints(min_length=3, max_length=50, pattern=r"^[a-zA-Z0-9_-]+$"),
]
Password = Annotated[str, StringConstraints(min_length=8, max_length=72)]


class AuthCredentials(ApiModel):
    username: Username
    password: Password


class LoginCredentials(ApiModel):
    username: Annotated[str, StringConstraints(min_length=3, max_length=50)]
    password: Password


class UserRead(ApiModel):
    id: int
    username: str


class LoginData(ApiModel):
    access_token: str = Field(serialization_alias="access_token")
    user: UserRead
