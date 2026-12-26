# YW RAG AI FastAPI 服务端

该目录提供与现有 NestJS 服务端兼容的 Python 实现。迁移阶段默认监听 `3001`，不会覆盖监听 `3000` 的 NestJS 服务。

```bash
cp .env.example .env
uv sync
pnpm db:migrate
uv run uvicorn app.main:app --reload --port 3001
```

`db:migrate` 会区分两种场景：空数据库执行 Alembic 基线迁移；检测到完整的现有 NestJS 表结构且尚无
`alembic_version` 时，只登记基线版本，不重复建表。若只存在部分业务表则直接终止，避免覆盖不完整结构。

常用检查：

```bash
uv run ruff check .
uv run ruff format --check .
uv run mypy app tests
uv run pytest
```
