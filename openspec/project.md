# YW RAG AI 项目约定

## 1. 文档性质

本目录为 **OpenSpec 规范目录**，内容由现有代码库**逆向生成**（生成日期：2026-12-26），用于固化当前系统已实现的能力事实，作为后续迭代的基线。

- `openspec/specs/<capability>/spec.md`：当前已实现能力的**需求规格**，每条需求附带可验证场景。
- `openspec/changes/<change-id>/`：变更提案、设计方案与任务清单。本次为 `baseline-reverse-engineering`（基线逆向建档）。
- 规格描述“系统应当如此”（as-is 事实 + 约束），设计方案描述“系统如何实现”（to-be 参考与偏差整改建议）。

规格中的“当/那么”场景均可在代码中找到唯一实现位置，行号不再逐一罗列；实现定位见 `openspec/changes/baseline-reverse-engineering/design.md` 的模块职责映射。

## 2. 项目概述

YW RAG AI 是一个**面向个人用户的多知识库 RAG 工作台**：

1. 用户注册登录后，按用户隔离地创建知识库。
2. 上传 PDF / 图片 / Excel / Word / Markdown / CSV 文档，选择切片策略，系统完成切片与向量化。
3. 管理切片（启停、删除），并可查看切片原文与来源。
4. 在检索调试页对多个知识库加权检索，查看相似度排序结果。
5. 在知识问答页进行流式问答，回答严格基于检索到的知识库资料，并展示检索溯源、深度思考过程与 token 统计。
6. 把当前检索/问答配置一键发布为**服务调用**，外部系统用 API Key 通过 HTTP/SSE 调用。

工程上同时存在 **NestJS（TypeScript）** 与 **FastAPI（Python）** 两套服务端实现，共享同一套数据库表结构、JWT 密钥与 HTTP 接口契约，可并行运行、互为替代。

## 3. 技术栈

| 层            | 选型                                                                                            |
| ------------- | ----------------------------------------------------------------------------------------------- |
| 包管理 / 构建 | pnpm workspace（`apps/frontend/*`、`apps/backend/*`、`packages/*`）+ Turbo 2                    |
| Web（主）     | React 19 + Vite 7 + TypeScript 5.9 + Tailwind CSS 4 + Radix UI + lucide-react                   |
| Web（备）     | Vue 3.5 + Vue Router + Pinia + Vite + Tailwind CSS 4                                            |
| 服务端（主）  | NestJS 11 + TypeORM + Passport JWT + class-validator                                            |
| 服务端（备）  | FastAPI + SQLAlchemy 2（asyncpg）+ Pydantic v2 + Alembic + uvicorn                              |
| AI 引擎       | LangChain（JS `packages/ai-engine`、Python `app/ai`）+ 火山方舟 OpenAI 兼容接口                 |
| 数据库        | PostgreSQL 18 + pgvector（`vector` 列 + `<=>` 余弦距离）                                        |
| 前端测试      | Vitest + Testing Library + jsdom                                                                |
| 代码质量      | ESLint 9 + Prettier 3 + CSpell + Commitlint/Commitizen/Husky/lint-staged；Python 侧 ruff + mypy |

## 4. 仓库结构

```text
apps/
  frontend/web/            React 工作台（主前端）
  frontend/web-vue/        Vue 工作台（对等实现）
  backend/server/          NestJS 服务端（默认 :3000，全局前缀 /api）
  backend/server-python/   FastAPI 服务端（默认 :3001，前缀 /api，另有 /health、/docs）
packages/
  contracts/               前后端共享类型契约（唯一事实来源）
  ai-engine/               LangChain 文档处理 / 向量化 / 问答 / 图片理解
  ui/                      共享 UI 包（当前为占位，仅 `export {}`）
.devcontainer/             docker-compose 编排（postgres / server / web / server-python）
openspec/                  本规范目录
```

## 5. 命令

| 命令                                          | 作用                                                                    |
| --------------------------------------------- | ----------------------------------------------------------------------- |
| `pnpm dev`                                    | Turbo 并行启动各应用 dev                                                |
| `pnpm dev:web` / `pnpm dev:web-vue`           | 单启动 React / Vue 前端                                                 |
| `pnpm dev:server` / `pnpm dev:server:python`  | 单启动 NestJS / FastAPI                                                 |
| `pnpm db:migrate:python`                      | 执行 Python 侧 Alembic 迁移（空库建表；已有 NestJS 表结构则仅登记基线） |
| `pnpm build` / `pnpm test` / `pnpm typecheck` | Turbo 任务                                                              |
| `pnpm lint`                                   | ESLint（TS/TSX）+ Python ruff                                           |
| `pnpm format` / `pnpm format:check`           | Prettier + Python ruff format                                           |
| `pnpm spellcheck`                             | CSpell 检查文档与源码                                                   |
| `pnpm check`                                  | lint + spellcheck + typecheck + test + build + format:check 全量闸门    |
| `pnpm docker:start` / `pnpm docker:stop`      | postgres + server + web 编排                                            |
| `pnpm docker:start:python`                    | postgres + server-python（compose `python` profile）                    |
| `pnpm commit`                                 | Commitizen 交互式提交（Conventional Commits）                           |

## 6. 端口与入口

| 服务                           | 端口           | 入口                                                                          |
| ------------------------------ | -------------- | ----------------------------------------------------------------------------- |
| Vite dev server（React / Vue） | 5173           | `/api` 代理到 `VITE_API_PROXY_TARGET`（默认 `http://localhost:3000`）         |
| NestJS                         | 3000           | 全局前缀 `/api`，健康检查 `GET /api/health`                                   |
| FastAPI                        | 3001           | `/api/*`、`GET /health`、`GET /api/health`、`GET /docs`                       |
| PostgreSQL                     | 5432           | 库名 `yw_rag`，首次启动创建 `vector` 扩展                                     |
| Web 容器（Caddy）              | 8080 → 容器 80 | `/api/*` 反代 `API_UPSTREAM`（默认 `server:3000`），其余回退 SPA `index.html` |

## 7. 环境变量

两套服务端使用同名变量（NestJS 读进程环境 + `dotenv`；FastAPI 用 pydantic-settings，读取 `../server/.env` 与 `.env`）。

| 变量                                    | 默认值                                                    | 说明                                             |
| --------------------------------------- | --------------------------------------------------------- | ------------------------------------------------ |
| `PORT`                                  | `3000` / `3001`                                           | 监听端口                                         |
| `CORS_ORIGIN`                           | `http://localhost:5173`                                   | 逗号分隔多源；Nest 未配置时放开为 `true`         |
| `DATABASE_HOST/PORT/USER/PASSWORD/NAME` | `127.0.0.1` / `5432` / `postgres` / `postgres` / `yw_rag` | 数据库连接                                       |
| `DATABASE_SYNCHRONIZE`                  | `true`（仅 NestJS）                                       | TypeORM 自动建表；Python 侧用 Alembic            |
| `JWT_SECRET`                            | 示例值                                                    | **必填**，HS256 签名密钥；Python 侧强制长度 ≥ 32 |
| `JWT_EXPIRES_IN_SECONDS`                | `86400`                                                   | 令牌有效期（秒）                                 |
| `DOCUMENT_STORAGE_PATH`                 | `.data/uploads`                                           | 上传文件落盘目录                                 |
| `MAX_UPLOAD_SIZE_BYTES`                 | `52428800`（仅 Python）                                   | 上传大小上限 50 MB                               |
| `OPENAI_BASE_URL`                       | `https://ark.cn-beijing.volces.com/api/v3`                | 火山方舟 OpenAI 兼容端点                         |
| `OPENAI_API_KEY`                        | 示例值                                                    | 未配置时向量化/问答/图片理解均报错               |
| `RAG_EMBEDDING_MODEL`                   | `doubao-embedding-vision`                                 | 嵌入模型（支持图片多模态向量）                   |
| `RAG_EMBEDDING_TIMEOUT_MS`              | `30000`                                                   | 嵌入超时                                         |
| `RAG_CHAT_MODEL`                        | `doubao-seed-2.1-turbo`                                   | 问答模型                                         |
| `RAG_CHAT_TIMEOUT_MS`                   | `60000`                                                   | 问答超时                                         |
| `RAG_VISION_MODEL`                      | `doubao-seed-2.1-turbo`                                   | 图片理解模型（缺省回退 `RAG_CHAT_MODEL`）        |
| `RAG_VISION_TIMEOUT_MS`                 | `60000`                                                   | 图片理解超时                                     |

> 安全提示：`apps/backend/server/.env.example` 中内置了看似真实的 `OPENAI_API_KEY`，应改为占位符并轮换该密钥（详见设计方案的风险章节）。

## 8. 代码约定

- **版权头**：所有 TS/JS 源文件以 `/* Copyright (c) 2026 LYY ... */` 开头。
- **命名**：TS 文件 `kebab-case.ts`（类文件如 `knowledge-base.service.ts`）；Python 模块 `snake_case.py`；数据库列 `snake_case`；HTTP JSON 字段 `camelCase`。
- **导入顺序**：由 `eslint-plugin-simple-import-sort` 强制（内置 → 第三方 → 工作区包 → 相对路径）。
- **提交**：Conventional Commits（`commitlint.config.js`），`pnpm commit` 引导生成。
- **拼写**：CSpell 覆盖 `{apps,packages}/**/*.{html,js,jsx,cjs,mjs,ts,tsx,css,scss,md,json}`，专有名词用 `cspell:ignore` 局部声明。
- **契约优先**：前端只能通过 `@yw-rag-ai/contracts` 的类型消费接口；服务端返回值需满足该契约。
- **双后端一致**：任何涉及 HTTP 契约、表结构、JWT 行为的改动，必须同时核对 NestJS 与 FastAPI 两侧。
- **统一响应封装**：成功 `{ data, success: true }`；失败 `{ error, message, statusCode }`（`message` 允许为字符串数组）。
- **错误文案**：使用面向用户的简体中文提示（如「知识库不存在」「文档正在处理中」）。

## 9. 测试与质量现状

| 位置                                | 文件数 | 覆盖内容                                                                                                    |
| ----------------------------------- | ------ | ----------------------------------------------------------------------------------------------------------- |
| `apps/backend/server/tests`         | 9      | health、auth、user、knowledge-base、document、retrieval、knowledge-qa、service-call（service + controller） |
| `packages/ai-engine/tests`          | 4      | chat-engine、document-processor、embedding-engine、image-understanding-engine                               |
| `apps/backend/server-python/tests`  | 7      | app、document_processor、embedding_engine、schemas、security、sse、storage                                  |
| `apps/frontend/web/tests`           | 1      | 应用级渲染/路由冒烟                                                                                         |
| `apps/frontend/web-vue`             | 0      | 无自动化测试                                                                                                |
| `packages/contracts`、`packages/ui` | 0      | 无测试（`ui` 为占位包）                                                                                     |

## 10. 已记录的实现偏差（parity gaps）

以下差异在代码中确实存在，已在对应规格中标注，整改建议见设计方案：

1. `description` 长度上限：NestJS 1000 / FastAPI 500。
2. API Key 数量：NestJS 无上限 / FastAPI 每个服务调用 ≤ 5。
3. 图片切片的**多模态向量化**只在 NestJS（`/embeddings/multimodal`）实现，FastAPI 仅对文本做嵌入。
4. `denseWeight` 与 `rerank` / `rerankModel` 仅被接收、存储与透传，**未参与检索打分**（无混合检索与重排实现）。
5. `documents.import_type` 列默认值为 `local-upload`，但两套服务写入时均覆盖为中文「本地上传」。
6. 登出仅为客户端行为：服务端不吊销令牌（无黑名单/白名单）。

## 11. 能力规格索引

| 能力               | 规格文件                                    | 一句话说明                                        |
| ------------------ | ------------------------------------------- | ------------------------------------------------- |
| 用户与鉴权         | `openspec/specs/user-auth/spec.md`          | 注册/登录/当前用户/登出、JWT 互通、前端会话与守卫 |
| 知识库管理         | `openspec/specs/knowledge-base/spec.md`     | 按用户隔离的 CRUD、名称唯一、统计字段维护         |
| 文档导入与向量化   | `openspec/specs/document-ingestion/spec.md` | 上传→切分→向量化三段式、状态机、失败恢复          |
| 切片管理           | `openspec/specs/chunk-management/spec.md`   | 切片列表、启停开关、删除与计数同步                |
| 多知识库检索       | `openspec/specs/retrieval/spec.md`          | 参数约束、pgvector 分区召回、加权融合与阈值       |
| 知识问答           | `openspec/specs/knowledge-qa/spec.md`       | 非流式/SSE 流式、提示词约束、过程可视化           |
| 服务调用（API 化） | `openspec/specs/service-call/spec.md`       | 配置发布、API Key 签发与鉴权、对外两个端点        |
| Web 工作台         | `openspec/specs/web-workspace/spec.md`      | 路由、布局、选择器、登录页、状态管理              |
| 共享契约           | `openspec/specs/shared-contracts/spec.md`   | 类型事实来源、响应封装、SSE 事件、命名映射        |
| 平台与基础设施     | `openspec/specs/platform-infra/spec.md`     | Monorepo、质量闸门、编排、健康检查、存储          |
| FastAPI 对等实现   | `openspec/specs/python-parity/spec.md`      | 双后端一致性与差异清单                            |

设计与整改建议见 `openspec/changes/baseline-reverse-engineering/design.md`。
