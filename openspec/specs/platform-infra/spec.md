# 平台与基础设施规格

## 目的

保证工程在本地、容器与 CI 中可复现地构建、启动与校验；为双后端共用一套数据库与文件存储提供编排。

## 需求

### 需求：Monorepo 任务编排

系统应当通过 pnpm workspace + Turbo 统一构建、开发、测试与类型检查。

#### 场景：workspace 范围

- **当** 执行安装
- **那么** 纳入 `apps/frontend/*`、`apps/backend/*`、`packages/*`；Node ≥ 22.12、pnpm ≥ 11

#### 场景：Turbo 任务图

- **当** 执行 `pnpm build`
- **那么** 按 `dependsOn: ["^build"]` 先构建依赖包（contracts → ai-engine / 前端 / 服务端），产物为 `dist/**`
- **并且** `typecheck` 依赖上游 `build` 与 `typecheck`；`dev` 为持久化不缓存任务

#### 场景：质量闸门

- **当** 执行 `pnpm check`
- **那么** 依次执行 lint（ESLint + ruff）→ spellcheck（CSpell）→ typecheck → test → build → format:check，任一失败即整体失败

### 需求：数据库与向量扩展

系统应当在首次启动时准备好 PostgreSQL 18 与 pgvector。

#### 场景：容器启动

- **当** 执行 `pnpm docker:start`
- **那么** 启动 `pgvector/pgvector:pg18`，端口 5432，数据卷 `stack-pgdata`，并挂载 `./postgres-init` 到 `/docker-entrypoint-initdb.d` 自动创建 `vector` 扩展与业务表
- **并且** 健康检查为 `pg_isready`（5s 间隔、3s 超时、12 次重试）

#### 场景：表结构来源（两套机制并存）

- **当** 使用 NestJS
- **那么** `DATABASE_SYNCHRONIZE=true` 时由 TypeORM 依据实体自动建表/改表
- **当** 使用 FastAPI
- **那么** 通过 Alembic 迁移建表：`vector` 扩展 + `users`、`knowledge_bases`、`documents`、`chunks`、`service_calls`、`api_keys` 及约束/索引

#### 场景：Alembic 基线登记

- **当** 执行 `pnpm db:migrate:python`
- **那么** 空库时执行全量迁移；若检测到完整 NestJS 表结构且无 `alembic_version`，仅登记基线版本而不重复建表；若只存在部分业务表则直接终止，避免破坏结构

### 需求：服务编排

系统应当能以容器方式运行完整栈或仅运行 Python 栈。

#### 场景：完整栈

- **当** `docker compose -f .devcontainer/docker-compose.yml up`
- **那么** 依次起 `postgres` → `server`（NestJS，:3000，上传目录卷 `stack-uploads`）→ `web`（Caddy，`127.0.0.1:8080`）
- **并且** 服务端启动脚本在缺少 `JWT_SECRET` 时用 node 生成临时密钥（重启后需重新登录）
- **并且** server 健康检查请求 `http://127.0.0.1:3000/api/health`，web 依赖 server 健康后再启动

#### 场景：Python 栈

- **当** `pnpm docker:start:python`
- **那么** 以 `python` profile 启动 `postgres` + `server-python`（:3001，上传卷 `python-uploads`，`DOCUMENT_STORAGE_PATH=/app/.data/uploads`）

#### 场景：前端容器反代

- **当** 浏览器请求 `/api/*`
- **那么** Caddy 反代到 `API_UPSTREAM`（默认 `server:3000`）；其余路径 `try_files {path} /index.html` 支持 SPA 路由；启用 zstd/gzip 压缩

### 需求：健康检查端点

系统应当提供服务可用性探针。

#### 场景：NestJS

- **当** 请求 `GET /api/health`
- **那么** 返回 `{ name: "yw-rag-ai", status: "ok", version: "0.1.0" }`

#### 场景：FastAPI

- **当** 请求 `GET /health` 或 `GET /api/health`
- **那么** 返回 `{ status: "ok", service: "yw-rag-ai", version: "0.1.0" }`
- **并且** 另提供 `GET /docs`（Swagger UI）与 OpenAPI 文档

### 需求：CORS

系统应当允许前端跨域访问（开发期 Vite 直连 3000 时）。

#### 场景：允许来源

- **当** 配置 `CORS_ORIGIN=http://localhost:5173`（可逗号分隔多源）
- **那么** 仅放行这些来源；NestJS 未配置时放开为任意来源（`origin: true`）；FastAPI 始终使用配置列表并允许凭据

### 需求：文件存储

系统应当把上传文件保存在可挂载的本地目录。

#### 场景：目录与卷

- **当** 运行
- **那么** NestJS 默认 `.data/uploads`（容器内 `/app/apps/backend/server/.data/uploads`，卷 `stack-uploads`）；FastAPI 默认 `.data/uploads`（容器内 `/app/.data/uploads`，卷 `python-uploads`）
- **并且** 两套实现的文件目录**不共享**，切换到另一后端时历史文件不可用（需迁移卷）

### 需求：密钥与配置安全

系统应当避免把敏感配置提交进仓库。

#### 场景：示例文件

- **当** 查看 `.env.example`
- **那么** 应仅包含占位值；**当前 `apps/backend/server/.env.example` 含看似真实的 `OPENAI_API_KEY`**，属需整改项
- **并且** `JWT_SECRET` 必须是 ≥ 32 字符的随机值，FastAPI 启动时强校验

### 需求：代码质量与提交规范

系统应当在提交前自动拦截明显问题。

#### 场景：提交钩子

- **当** 执行 `git commit`
- **那么** Husky 触发 lint-staged：JS/TS 走 `eslint --fix`，样式/文档/JSON/YAML 走 `prettier --write`；commitlint 校验 Conventional Commits 格式（`pnpm commit` 可交互生成）

#### 场景：拼写检查

- **当** 执行 `pnpm spellcheck`
- **那么** CSpell 检查 `{apps,packages}/**/*.{html,js,jsx,cjs,mjs,ts,tsx,css,scss,md,json}`，使用 `.cspellcache` 与 `cspell.json` 配置，专有名词通过 `cspell:ignore` 局部声明
