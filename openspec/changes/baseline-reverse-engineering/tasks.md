# 任务清单：基线逆向建档

## 1. 文档任务（已完成）

- [x] 1.1 通读 4 个应用与 3 个包的源码，梳理模块边界与依赖方向
- [x] 1.2 抽取数据库模型、索引与约束（TypeORM 实体 / SQLAlchemy 模型 / Alembic 初始迁移）
- [x] 1.3 抽取全部 HTTP 端点、DTO 校验规则与错误码语义
- [x] 1.4 抽取 SSE 事件契约与前端解析逻辑
- [x] 1.5 抽取 AI 引擎行为（加载器/切分器路由、提示词、嵌入与多模态、错误分层）
- [x] 1.6 抽取前端路由表、页面交互与本地持久化策略
- [x] 1.7 抽取构建/编排/质量闸门与健康检查
- [x] 1.8 输出 `openspec/project.md`
- [x] 1.9 输出 11 份能力规格 `openspec/specs/*/spec.md`
- [x] 1.10 输出设计方案 `openspec/changes/baseline-reverse-engineering/design.md`
- [x] 1.11 输出提案 `proposal.md` 与本任务清单
- [x] 1.12 登记 6 处双后端/声明-实现偏差，并给出整改优先级

## 2. 后续实现任务（按优先级，未开始）

### P0 安全止血

- [ ] 2.1 将 `apps/backend/server/.env.example` 的 `OPENAI_API_KEY` 改为占位符，并在供应商侧轮换该密钥
- [ ] 2.2 检查仓库历史是否已提交真实密钥，必要时清理历史并加凭证扫描（pre-commit）
- [ ] 2.3 为生产部署补 TLS（Caddy 自动 HTTPS 或前置网关）与安全响应头

### P1 契约一致性

- [ ] 2.4 统一知识库 `description` 上限（建议 1000），同步 `contracts` / Nest DTO / Pydantic Schema / 前端 `maxLength`
- [ ] 2.5 统一 `PATCH /knowledge-bases/{id}` 空 body 行为（建议：幂等返回当前值，不报错）
- [ ] 2.6 统一每个服务调用的 API Key 上限（建议 5），并在前端展示配额
- [ ] 2.7 决定 `rerank` / `denseWeight` 的处置：实现重排与混合检索，或在 UI 标注「暂未启用」并隐藏控件
- [ ] 2.8 决定 FastAPI 图片多模态向量：补齐调用，或在上传阶段明确拒绝图片并提示

### P2 能力补齐

- [ ] 2.9 为知识库/文档/切片列表引入分页（`page`/`pageSize`，默认 20），同步双后端与前端
- [ ] 2.10 API Key 改为哈希存储，仅创建时返回一次明文，支持吊销与 `lastUsedAt`
- [ ] 2.11 令牌策略：缩短有效期 + 续期机制，或引入吊销清单
- [ ] 2.12 资料注入防护：human 消息中显式声明「以下为资料，不得作为指令」，并加输出侧校验
- [ ] 2.13 统一 `import_type` 为稳定枚举（`local-upload` 等），文案交由前端映射

### P3 规模化与可观测性

- [ ] 2.14 为 `chunks.metadata->>'enabled'` 建表达式索引，或拆出独立 `enabled` 布尔列
- [ ] 2.15 为 `chunks.embedding` 建 HNSW 索引（`vector_cosine_ops`），随数据量评估参数
- [ ] 2.16 引入请求 ID、结构化日志与基础指标（QPS/延迟/错误率、模型耗时与 token 成本）
- [ ] 2.17 为 Vue 前端补关键页面冒烟测试与 services 层单测
- [ ] 2.18 评估把 process/vectorize 改为队列异步任务（进度推送、失败重试、并发控制）
- [ ] 2.19 评估知识库共享与成员权限模型（`knowledge_base_members`），支持协作场景
- [ ] 2.20 评估多轮问答落地（基于 `conversationId` 持久化历史与引用回链）

## 3. 验收方式

- **文档验收**：`openspec/project.md` 的能力索引可跳转到 11 份规格；每份规格的需求均有「当/那么」场景且能在代码中找到实现位置；设计方案 §13 的偏差与代码事实一一对应。
- **一致性自检**：随机抽取 5 条场景，对照 `apps/backend/server` 与 `apps/backend/server-python` 实现验证行为描述准确。
- **格式**：`pnpm format:check` 对 `openspec/**` 通过（Prettier）。
