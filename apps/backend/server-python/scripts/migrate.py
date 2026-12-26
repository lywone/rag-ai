import asyncio

from alembic import command
from alembic.config import Config
from sqlalchemy import inspect
from sqlalchemy.ext.asyncio import create_async_engine

from app.core.config import get_settings

BUSINESS_TABLES = {"api_keys", "chunks", "documents", "knowledge_bases", "service_calls", "users"}


async def table_names() -> set[str]:
    engine = create_async_engine(get_settings().database_url, pool_pre_ping=True)
    try:
        async with engine.connect() as connection:
            names = await connection.run_sync(lambda sync_connection: inspect(sync_connection).get_table_names())
        return set(names)
    finally:
        await engine.dispose()


def main() -> None:
    tables = asyncio.run(table_names())
    existing_business_tables = BUSINESS_TABLES & tables
    if existing_business_tables and existing_business_tables != BUSINESS_TABLES:
        missing = ", ".join(sorted(BUSINESS_TABLES - existing_business_tables))
        raise RuntimeError(f"检测到不完整的已有数据库结构，缺少表：{missing}")

    config = Config("alembic.ini")
    if BUSINESS_TABLES <= tables and "alembic_version" not in tables:
        command.stamp(config, "head")
        return
    command.upgrade(config, "head")


if __name__ == "__main__":
    main()
