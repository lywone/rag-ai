# YW RAG AI

YW RAG AI 的第一版工程，包含完整的工程规范、Monorepo 布局与基础鉴权流程。

当前版本提供注册登录鉴权、按用户隔离的知识库管理，以及文档上传、LangChain 加载与切片、图片文档的豆包多模态理解、PGVector 向量存储、向量检索、知识问答和 API 化调用。NestJS 与 FastAPI 两个服务端共享同一套接口契约和数据库结构，可并行运行。

## 技术栈

- pnpm Workspace + Turbo
- React 19 + Vite + TypeScript + Tailwind CSS
- NestJS 11 + TypeORM + JWT（现有服务）
- FastAPI + SQLAlchemy 2 + Pydantic v2 + Alembic（Python 并行服务）
- ESLint + Prettier + CSpell
- Commitlint + Commitizen + Husky + lint-staged
- PostgreSQL 18 + pgvector（Docker Compose）

## 目录结构

```text
apps/
  frontend/web/       React Web 应用
  backend/server/     NestJS 服务端
  backend/server-python/ FastAPI 服务端
  backend/server-java/   Spring Boot + Spring AI 服务端（Maven）
packages/
  ai-engine/          LangChain 文档处理与向量化引擎
  contracts/          前后端共享接口契约
  ui/                 共享 UI 预留包
.devcontainer/        本地基础设施编排
```

## 环境要求

- Node.js 22.12+
- pnpm 11+
- Python 3.12 + uv
- JDK 21 + Maven 3.9（Java 服务端）
- Docker + Docker Compose

## 启动

```bash
pnpm install
cp apps/backend/server/.env.example apps/backend/server/.env
# 请配置 JWT_SECRET、OPENAI_API_KEY 和 RAG_EMBEDDING_MODEL
pnpm docker:start
pnpm dev
```

- Web：<http://localhost:5173>
- API 健康检查：<http://localhost:3000/api/health>

Python 服务独立运行在 3001 端口，复用同一套 PostgreSQL 表结构：

```bash
cp apps/backend/server-python/.env.example apps/backend/server-python/.env
pnpm db:migrate:python
pnpm dev:server:python
```

也可以通过 Docker 启动 PostgreSQL 与 Python 服务：

```bash
pnpm docker:start:python
```

- Python API 健康检查：<http://localhost:3001/health>
- Python OpenAPI：<http://localhost:3001/docs>

如需让前端切换到 Python 服务，在 `apps/frontend/web/.env.local` 中配置：

```bash
VITE_API_PROXY_TARGET=http://localhost:3001
```

Java 服务（Spring Boot + Spring AI）独立运行在 3002 端口，接口契约与 Python 侧一致：

```bash
cd apps/backend/server-java
mvn spring-boot:run
```

- Java API 健康检查：<http://localhost:3002/api/health>
- 前端切换到 Java 服务：`VITE_API_PROXY_TARGET=http://localhost:3002`
- 详细说明见 `apps/backend/server-java/README.md`

首次启动 PostgreSQL 时会自动创建 `vector` 扩展和业务表。文档导入按以下阶段执行：

```text
上传存储 -> 图片多模态理解（图片文档） -> LangChain 加载与切片 -> doubao-embedding-vision 向量化 -> chunks.embedding
```

嵌入模型使用火山方舟 OpenAI 兼容接口，通过以下环境变量配置：

```bash
OPENAI_BASE_URL=https://ark.cn-beijing.volces.com/api/v3
OPENAI_API_KEY=replace-with-your-ark-api-key
RAG_EMBEDDING_MODEL=doubao-embedding-vision
RAG_EMBEDDING_TIMEOUT_MS=30000
RAG_VISION_MODEL=doubao-seed-2.1-turbo
RAG_VISION_TIMEOUT_MS=60000
```

基础鉴权接口：

- `POST /api/user/register`
- `POST /api/auth/login`
- `GET /api/currentUser`
- `POST /api/auth/logout`

知识库接口均需要通过 Bearer Token 鉴权，并且只允许访问当前用户自己的数据：

- `GET /api/knowledge-bases`
- `GET /api/knowledge-bases/:id`
- `POST /api/knowledge-bases`
- `PATCH /api/knowledge-bases/:id`
- `DELETE /api/knowledge-bases/:id`

文档接口同样需要 Bearer Token，并校验知识库归属：

- `POST /api/knowledge-bases/:id/documents`
- `POST /api/knowledge-bases/:id/documents/:documentId/process`
- `POST /api/knowledge-bases/:id/documents/:documentId/vectorize`
- `GET /api/knowledge-bases/:id/documents`
- `GET /api/knowledge-bases/:id/chunks`

## 常用命令

```bash
pnpm dev
pnpm build
pnpm lint
pnpm format:check
pnpm spellcheck
pnpm typecheck
pnpm test
pnpm check
pnpm docker:start
pnpm docker:stop
```

提交信息遵循 Conventional Commits，可使用 `pnpm commit` 进入交互式提交引导。
