import secrets
from dataclasses import dataclass
from uuid import UUID

from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.common.schemas import ServiceCapability
from app.core.exceptions import BadRequestError, NotFoundError, UnauthorizedError
from app.db.models import ApiKeyModel, KnowledgeBaseModel, ServiceCallModel, UserModel
from app.modules.service_calls.repository import ServiceCallRepository
from app.modules.service_calls.schemas import ApiKeyRead, CreateApiKey, CreateServiceCall, ServiceCallRead

MAX_SERVICE_CALLS_PER_CAPABILITY = 5
MAX_API_KEYS_PER_SERVICE = 5


@dataclass(slots=True)
class AuthenticatedServiceCall:
    service_call: ServiceCallRead
    user: UserModel


class ServiceCallService:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session
        self.repository = ServiceCallRepository(session)

    async def list(self, owner_id: int, capability: ServiceCapability | None) -> list[ServiceCallRead]:
        return [self._service_call_read(item) for item in await self.repository.list_owned(owner_id, capability)]

    async def create(self, owner_id: int, body: CreateServiceCall) -> ServiceCallRead:
        if await self.repository.count_owned(owner_id, body.capability) >= MAX_SERVICE_CALLS_PER_CAPABILITY:
            raise BadRequestError("每类服务调用最多创建 5 个")
        knowledge_base_ids = [item.knowledge_base_id for item in body.config.knowledge_bases]
        owned_count = await self.session.scalar(
            select(func.count(KnowledgeBaseModel.id)).where(
                KnowledgeBaseModel.id.in_(knowledge_base_ids),
                KnowledgeBaseModel.owner_id == owner_id,
            )
        )
        if owned_count != len(knowledge_base_ids):
            raise NotFoundError("知识库不存在")
        service_call = ServiceCallModel(
            owner_id=owner_id,
            capability=body.capability.value,
            name=body.name,
            description=body.description.strip() if body.description and body.description.strip() else None,
            config=body.config.model_dump(by_alias=True, exclude_none=True),
        )
        self.session.add(service_call)
        await self.session.commit()
        saved = await self.repository.find_owned(owner_id, service_call.id)
        if saved is None:
            raise NotFoundError("服务调用不存在")
        return self._service_call_read(saved)

    async def create_api_key(self, owner_id: int, service_call_id: UUID, body: CreateApiKey) -> ApiKeyRead:
        service_call = await self.repository.find_owned(owner_id, service_call_id)
        if service_call is None:
            raise NotFoundError("服务调用不存在")
        if await self.repository.count_api_keys(service_call_id) >= MAX_API_KEYS_PER_SERVICE:
            raise BadRequestError("每个服务调用最多创建 5 个 API Key")
        api_key = ApiKeyModel(
            service_call_id=service_call_id,
            name=body.name,
            key=f"mk_{secrets.token_urlsafe(24)}",
            creator=service_call.owner.username,
        )
        self.session.add(api_key)
        await self.session.commit()
        await self.session.refresh(api_key)
        return ApiKeyRead.model_validate(api_key)

    async def authenticate(self, service_call_id: UUID, api_key: str) -> AuthenticatedServiceCall:
        service_call = await self.repository.authenticate(service_call_id, api_key)
        if service_call is None:
            raise UnauthorizedError("API Key 无效")
        if service_call.owner is None:
            raise UnauthorizedError("服务调用不存在")
        return AuthenticatedServiceCall(self._service_call_read(service_call), service_call.owner)

    @staticmethod
    def assert_capability(service_call: ServiceCallRead, expected: ServiceCapability) -> None:
        if service_call.capability != expected:
            raise NotFoundError("服务调用不存在")

    @staticmethod
    def _service_call_read(service_call: ServiceCallModel) -> ServiceCallRead:
        return ServiceCallRead(
            id=service_call.id,
            capability=service_call.capability,
            name=service_call.name,
            description=service_call.description,
            config=service_call.config,
            api_keys=[ApiKeyRead.model_validate(item) for item in service_call.api_keys],
            created_at=service_call.created_at,
            updated_at=service_call.updated_at,
        )
