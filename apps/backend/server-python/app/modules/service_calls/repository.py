from uuid import UUID

from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.common.schemas import ServiceCapability
from app.db.models import ApiKeyModel, ServiceCallModel


class ServiceCallRepository:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session

    async def list_owned(self, owner_id: int, capability: ServiceCapability | None) -> list[ServiceCallModel]:
        statement = (
            select(ServiceCallModel)
            .options(selectinload(ServiceCallModel.api_keys))
            .where(ServiceCallModel.owner_id == owner_id)
            .order_by(ServiceCallModel.updated_at.desc())
        )
        if capability:
            statement = statement.where(ServiceCallModel.capability == capability.value)
        return list(await self.session.scalars(statement))

    async def count_owned(self, owner_id: int, capability: ServiceCapability) -> int:
        result = await self.session.scalar(
            select(func.count(ServiceCallModel.id)).where(
                ServiceCallModel.owner_id == owner_id,
                ServiceCallModel.capability == capability.value,
            )
        )
        return result or 0

    async def find_owned(self, owner_id: int, service_call_id: UUID) -> ServiceCallModel | None:
        return await self.session.scalar(
            select(ServiceCallModel)
            .options(selectinload(ServiceCallModel.api_keys), selectinload(ServiceCallModel.owner))
            .where(ServiceCallModel.id == service_call_id, ServiceCallModel.owner_id == owner_id)
        )

    async def count_api_keys(self, service_call_id: UUID) -> int:
        result = await self.session.scalar(select(func.count(ApiKeyModel.id)).where(ApiKeyModel.service_call_id == service_call_id))
        return result or 0

    async def authenticate(self, service_call_id: UUID, key: str) -> ServiceCallModel | None:
        return await self.session.scalar(
            select(ServiceCallModel)
            .join(ApiKeyModel, ApiKeyModel.service_call_id == ServiceCallModel.id)
            .options(selectinload(ServiceCallModel.api_keys), selectinload(ServiceCallModel.owner))
            .where(ServiceCallModel.id == service_call_id, ApiKeyModel.key == key)
        )
