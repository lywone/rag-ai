# 设计方案：YW RAG AI 基线（逆向重构）

- 变更 ID：`baseline-reverse-engineering`
- 日期：2026-12-26
- 范围：`apps/frontend/web`、`apps/frontend/web-vue`、`apps/backend/server`、`apps/backend/server-python`、`packages/{contracts,ai-engine,ui}`、`.devcontainer`
- 关联规格：`openspec/specs/*/spec.md`

## 1. 阅读指引

| 想了解                       | 看                                              |
| ---------------------------- | ----------------------------------------------- |
| 系统能做什么                 | `openspec/specs/**`（按能力分册，含可验证场景） |
| 系统长什么样、为什么这样分层 | 本文 §2–§4                                      |
| 数据结构                     | 本文 §5                                         |
| 接口与事件契约               | 本文 §6                                         |
| 关键流程如何跑通             | 本文 §7                                         |
| AI 处理细节                  | 本文 §8                                         |
| 前端如何组织                 | 本文 §9                                         |
| 安全边界与已知风险           | 本文 §10、§13                                   |

## 2. 系统上下文

```text
            ┌──────────────────────────────────────────────┐
            │  浏览器                                        │
            │  React 工作台 (5173) │ Vue 工作台 (5173)       │
            └───────────────┬──────────────────────────────┘
                            │ /api/*  (Bearer JWT / Bearer API Key)
        ┌───────────────────┴────────────────────┐
        │                                        │
┌───────▼─────────┐  同一套表 / 同一 JWT  ┌──────▼───────────┐
│ NestJS :3000    │◄────── 可互换 ───────►│ FastAPI :3001    │
│ TypeORM         │                       │ SQLAlchemy async │
│ packages/ai-engine                      │ app/ai           │
└───────┬─────────┘                       └──────┬───────────┘
        │  pgvector                              │
        └───────────► PostgreSQL 18 ◄────────────┘
                          │
        ┌─────────────────┴──────────────────┐
        │ 火山方舟 OpenAI 兼容 API            │
        │ embeddings(+multimodal) / chat / vision │
        └────────────────────────────────────┘

本地文件存储：Nest .data/uploads（卷 stack-uploads）
              FastAPI .data/uploads（卷 python-uploads）
```

设计取舍：**AI 能力以库（library）形式内嵌服务端**，而不是独立 AI 微服务。理由是当前规模下单进程内调用简单，且 `packages/ai-engine` 与 `app/ai` 已把模型依赖、超时、错误语义封装成可替换单元，未来抽服务只需替换调用边界。

## 3. 分层与依赖方向

```text
展示层     pages / layouts / components(ui, workspace)
契约层     @yw-rag-ai/contracts（类型 + 常量枚举 + SSE 事件联合）
接口层     Nest Controller / FastAPI Router（参数校验、鉴权、SSE 写出）
应用层     Service（业务规则、状态机、统计刷新、编排）
领域/AI层  ai-engine：DocumentProcessor / EmbeddingEngine / ChatEngine / ImageUnderstandingEngine
持久层     TypeORM Repository / SQLAlchemy Repository（含裸 SQL 向量检索）
基础设施   Config / Storage(本地文件) / 异常与错误映射 / 日志
```

依赖规则（现状均被遵守）：

1. 前端只依赖 `contracts`，不依赖服务端实现。
2. Controller/Router 不写业务规则；Service 不感知 HTTP。
3. 向量检索的 SQL 下沉在 Repository（`retrieval.service.ts` / `app/modules/retrieval/repository.py`），因为 pgvector 的 `<=>` 与窗口函数无法用 ORM 表达。
4. `ai-engine` 不依赖数据库，只接收文件路径/文本并返回草稿或向量。

## 4. 模块职责与代码映射

### 4.1 NestJS（`apps/backend/server`）

| 模块             | 职责                                         | 关键实现                                                                 |
| ---------------- | -------------------------------------------- | ------------------------------------------------------------------------ |
| `AppModule`      | 配置、TypeORM 连接、模块装配                 | `src/app.module.ts`                                                      |
| `app.controller` | 健康检查                                     | `src/app.controller.ts`                                                  |
| `user`           | 注册、密码哈希、按 id 取用户                 | `modules/user/*`                                                         |
| `auth`           | local/jwt 策略、登录签发、守卫               | `modules/auth/{auth.service,auth.guards,jwt.strategy,local.strategy}.ts` |
| `knowledge-base` | CRUD、归属校验、唯一冲突映射                 | `modules/knowledge-base/*`                                               |
| `document`       | 上传、切分、向量化、切片管理、统计刷新       | `modules/document/{document.service,document.controller}.ts`             |
| `retrieval`      | 归属校验、查询向量化、pgvector SQL、加权排序 | `modules/retrieval/retrieval.service.ts`                                 |
| `knowledge-qa`   | 检索 + 生成（含 SSE 事件序列）               | `modules/knowledge-qa/*`                                                 |
| `service-call`   | 服务调用配置、API Key、对外端点              | `modules/service-call/*`                                                 |
| `ai-engine`      | 引擎装配（读配置构造实例）                   | `modules/ai-engine/ai-engine.module.ts`                                  |
| `entities`       | 6 张表映射                                   | `src/entities/*.entity.ts`                                               |

### 4.2 FastAPI（`apps/backend/server-python`）

| 层                  | 职责                                                                  | 关键实现               |
| ------------------- | --------------------------------------------------------------------- | ---------------------- |
| `app.main`          | app 工厂、CORS、异常安装、路由挂载、lifespan                          | `app/main.py`          |
| `app.api.router`    | 按模块聚合 `/api`                                                     | `app/api/router.py`    |
| `app.modules.*`     | `router / schemas / service / repository` 四段式                      | `app/modules/*`        |
| `app.ai`            | 与 ai-engine 对等的四引擎                                             | `app/ai/*`             |
| `app.db`            | `Base`、`session`（async engine）、`models`                           | `app/db/*`             |
| `app.core`          | `config`（pydantic-settings）、`security`（JWT/bcrypt）、`exceptions` | `app/core/*`           |
| `app.storage.local` | 流式落盘 + 大小限制                                                   | `app/storage/local.py` |
| `app.common`        | `ApiModel`(to_camel)、SSE 格式化、枚举                                | `app/common/*`         |

### 4.3 前端

| 关注点   | React（`apps/frontend/web`）                                                                 | Vue（`apps/frontend/web-vue`）                         |
| -------- | -------------------------------------------------------------------------------------------- | ------------------------------------------------------ |
| 路由     | `src/App.tsx`（`createBrowserRouter` + `AuthRoute`）                                         | `src/router/index.ts`（`beforeEach` + `requiresAuth`） |
| 会话     | `src/lib/auth-session.ts`（localStorage + 事件）                                             | `src/lib/auth-session.ts` + `stores/auth.ts`（Pinia）  |
| HTTP     | `src/services/api.ts`（`apiRequest`/`apiStream`）                                            | 同构实现                                               |
| 页面     | `pages/{auth,knowledge,documents,chunks,qa,debug}`                                           | 同名 `.vue`                                            |
| 复用组件 | `components/workspace/*`（选择器、参数面板、API 化面板、页面壳）、`components/ui/*`（Radix） | `components/workspace/*`、`components/ui/*`（手写）    |
| 状态     | hooks + 局部 state                                                                           | Pinia stores + composables                             |

## 5. 数据模型

```text
users (id PK, username UNIQUE, password_hash, created_at, updated_at)
  │1
  │n
knowledge_bases (id PK, owner_id FK→users CASCADE, name, description,
                 document_count, chunk_count, created_at, updated_at)
                 UNIQUE(owner_id, name)
  │1                    │1
  │n                    │n
documents ──────────────┘
(id PK, knowledge_base_id FK CASCADE, name, storage_path, mime_type, file_size,
 status, strategy, chunk_size, chunk_overlap, chunk_count, import_type,
 error_message, created_at, updated_at)
 INDEX(knowledge_base_id, updated_at)
  │1
  │n
chunks (id PK, knowledge_base_id FK CASCADE, document_id FK CASCADE,
        chunk_no, source_name, content, char_count,
        embedding VECTOR NULL, metadata JSONB DEFAULT '{}', timestamps)
        UNIQUE(document_id, chunk_no)  INDEX(knowledge_base_id, chunk_no)

users 1─n service_calls (id UUID PK, owner_id FK CASCADE, capability, name,
                         description, config JSONB, timestamps)
                         INDEX(owner_id, capability)
        1─n api_keys (id UUID PK, service_call_id FK CASCADE, name, key UNIQUE,
                      creator, timestamps)
```

### 5.1 设计要点

1. **`chunks` 冗余 `knowledge_base_id`**：检索需按库分区并在单表完成 JOIN 前过滤，冗余可为 `(knowledge_base_id, chunk_no)` 建索引并避免检索时回连 `documents`。
2. **`metadata JSONB` 承载可变语义**：`enabled`（启停）、`contentType`、`loader`、`pageNo`、`rowNumber`、`sheetName`、`sectionNo` 都放这里，避免为实验性字段频繁改表；代价是 `enabled` 过滤需表达式索引才能高效（当前未建）。
3. **统计字段反范式**：`knowledge_bases.document_count/chunk_count` 与 `documents.chunk_count` 为读优化冗余，写入路径统一调用「重算并回写」，避免自减导致的漂移。
4. **状态机用字符串枚举**：`documents.status` 为 `varchar(20)` + 应用层校验，迁移成本低；代价是缺乏数据库级约束。
5. **`service_calls.config` 用 JSONB**：一份配置即一组检索参数，随能力演进（未来加 rerank/过滤器）无需加列。
6. **UUID 主键**：`service_calls`/`api_keys` 对外暴露，使用 UUID 防枚举；内部业务表保留整型自增以简化 JOIN 与排序。

## 6. 接口设计

### 6.1 通用约定

| 项     | 约定                                                                        |
| ------ | --------------------------------------------------------------------------- |
| 前缀   | 全部 `/api`（Nest 全局前缀；FastAPI `APIRouter(prefix="/api")`）            |
| 鉴权   | `Authorization: Bearer <JWT>`（用户态）或 `Bearer mk_...`（服务调用态）     |
| 成功体 | `{ data: T, success: true }`                                                |
| 删除体 | `{ data: { id }, success: true }`                                           |
| 错误体 | `{ error, message, statusCode }`，`message` 可为 `string[]`                 |
| 命名   | JSON `camelCase`；例外 `access_token`                                       |
| 幂等   | 上传/切分/向量化非幂等（重复调用由状态机返回 409 保护）；检索与问答无副作用 |
| 分页   | 当前无分页：知识库/文档/切片一次性返回（数据量依赖用户规模，见 §14）        |

### 6.2 状态码语义

| 码  | 使用场景                                                                        |
| --- | ------------------------------------------------------------------------------- |
| 400 | 参数非法、文件类型/大小不合规、AI 引擎可解释失败、配额超限（服务调用数/Key 数） |
| 401 | 未登录、令牌失效、API Key 缺失/不匹配                                           |
| 404 | 资源不存在**或不属于当前用户**（统一伪装，防探测）；能力不匹配                  |
| 409 | 状态机冲突（处理中/已完成/未切分）、名称唯一冲突                                |
| 500 | 未预期异常（对用户输出固定中文文案，避免泄漏内部细节）                          |

### 6.3 SSE 设计

```text
event: retrieval
data: {"type":"retrieval","query":"...","sources":[...]}

event: reasoning_delta
data: {"type":"reasoning_delta","content":"..."}

event: answer_delta
data: {"type":"answer_delta","content":"..."}

event: done
data: {"type":"done","stats":{"durationMs":1234,"inputTokens":900,"outputTokens":210}}
```

设计决策：

1. **事件名 = 事件类型**，`data` 内再带 `type` 字段，便于前端只解析 `data:` 行也能路由（前端 `parseEvent` 即如此）。
2. **先发 retrieval 再流式生成**：让用户在 1 秒内看到「搜到了什么」，降低等待焦虑，并提供可中断的信任基础。
3. **reasoning 与 answer 分离**：思考内容不计入答案区，避免污染最终文本；后端通过 `chunk.additional_kwargs.reasoning_content` 读取。
4. **服务调用额外前置 `metadata`**：`requestId`/`conversationId` 为外部系统提供追踪与多轮扩展锚点。
5. **错误走事件而非状态码**：流已开始后无法改状态码，故统一 `error` 事件 + 客户端兜底。

## 7. 关键流程

### 7.1 文档导入（三段式）

```text
POST /documents (multipart)                 POST /documents/{id}/process        POST /documents/{id}/vectorize
┌──────────┐  ┌──────────────┐  ┌────────┐  ┌──────────────┐  ┌─────────┐  ┌──────────────┐  ┌───────────┐
│ 校验扩展名│→│ 落盘 uuid.ext│→│pending │→│ status=processing │→│ 加载+切片 │→│ status=chunked │→│ status=embedding │
└──────────┘  └──────────────┘  └────────┘  └──────────────┘  └─────────┘  └──────────────┘  └─────┬─────┘
                                                │失败                                │失败          │
                                                ▼                                    ▼              ▼
                                          status=failed                        status=chunked  status=completed
                                          + errorMessage                       + errorMessage   + embedding 写入
```

设计决策与理由：

1. **拆成三个端点而非一个长任务**：单请求内完成全流程在 50MB PDF + 大量切片时会分钟级超时；拆分后每步可独立重试（`failed` 可直接重试 process，向量化失败可重试 vectorize 而不必重新切分）。
2. **元数据前置持久化**：切片参数在 upload 阶段就落到 `documents`，process 阶段只读不传，保证「重试」语义一致。
3. **先删后插的切片重建**：process 开始时 `delete where document_id`，避免重试导致 `UNIQUE(document_id, chunk_no)` 冲突与脏数据。
4. **事务边界**：向量化写入 `chunks.embedding` 与 `documents.status='completed'` 在同一事务（NestJS `manager.transaction`），避免「状态完成但向量缺失」。
5. **失败不删除文档**：保留记录与磁盘文件，便于人工排查与重试；仅显式删除文档时才清理文件。

### 7.2 检索

```text
1. 校验 query 非空 + 知识库归属（count 匹配）
2. embedQuery(query)            ← 与文档同一模型，避免空间错配
3. SQL: WITH ranked AS (
     SELECT ..., 1 - (embedding <=> $vec) AS score,
            ROW_NUMBER() OVER (PARTITION BY knowledge_base_id ORDER BY embedding <=> $vec) AS rank
     FROM chunks JOIN knowledge_bases ...
     WHERE knowledge_base_id = ANY($ids) AND embedding IS NOT NULL
       AND COALESCE((metadata->>'enabled')::boolean, TRUE))
   SELECT * FROM ranked WHERE rank <= $topK
4. 应用层：score→clamp[0,1]→round 6；score*weight 排序；minScore 过滤；取 topK
```

为什么分区取候选：多库检索时大库会占据全部 topN，导致小库完全不可见。按库各取 `topK` 保证**每库都有发言权**，再在应用层用 `weight` 做跨库融合——这就是当前「加权融合」的实现方式，也是 `weight` 唯一的生效点。

### 7.3 流式问答

```text
用户提问
  └─► RetrievalService.search           → yield retrieval(sources)
        └─► ChatEngine.streamAnswer
              ├─ reasoning_content      → yield reasoning_delta
              ├─ content                → yield answer_delta（剥离尾部 [资料N]）
              └─ usage_metadata         → 暂存 tokens
  └─► yield done(stats: durationMs, inputTokens, outputTokens)
异常：yield error(message)
```

关键设计：**服务端只负责事实与流，前端只负责渲染与状态机**。前端把一条助手消息建模为 `stage ∈ retrieving|reasoning|answering|done|error` 并配 `retrievalCompleted` 标志，使「检索失败但模型仍在答」这类中间态可表达。

### 7.4 服务调用

```text
外部系统                                   服务端
POST /api/service-calls/{id}/chat/stream
 Authorization: Bearer mk_xxx   ────────► 1. authenticate(id, key)：key 必须属于该 serviceCall
                                          2. assertCapability(knowledge_qa)
 Body: {message|query, conversationId?}   3. 用 serviceCall.config 覆盖检索参数
                                          4. yield metadata(requestId, conversationId)
                                          5. 复用 KnowledgeQaService.stream（以 owner 身份）
```

安全设计要点：**API Key 不是权限升级通道**——它只把「匿名外部调用」映射到「服务归属用户的既有权限」，因此检索时的归属校验、知识库隔离全部照旧生效。

### 7.5 切片启停与统计刷新

```text
PATCH /chunks/{id}/enabled {enabled:false}
  → metadata = {...metadata, enabled:false}
  → 检索 SQL 通过 COALESCE(...) 立即排除
（统计不变：enabled 不属于 document_count/chunk_count 口径）

上传/切分/删除文档 → refreshKnowledgeBaseStats():
  documentCount = count(documents where kb)
  chunkCount    = count(chunks    where kb)
  → update knowledge_bases
```

## 8. AI 引擎设计

### 8.1 加载器与切分器路由

| 扩展名                        | 加载器                | 智能切分使用的切分器        | 结构化元数据               |
| ----------------------------- | --------------------- | --------------------------- | -------------------------- |
| `.txt` `.md` `.markdown`      | TextLoader            | Markdown（md）/ 递归（txt） | — / `sectionNo`（heading） |
| `.pdf`                        | PDFLoader(splitPages) | 递归                        | `pageNo`                   |
| `.docx`                       | DocxLoader            | 递归                        | —                          |
| `.csv`                        | CSVLoader             | `rowNumber` 行级重塑 + 递归 | `rowNumber`                |
| `.xlsx` `.xls`                | xlsx 读取（按行重塑） | 递归                        | `rowNumber`, `sheetName`   |
| `.png` `.jpg` `.jpeg` `.webp` | 图片理解模型转文本    | 递归                        | —                          |

递归分隔符 `["\n\n","\n","。","！","？","；","，"," ",""]` 针对中文做了句读优先，是中文长文本切片质量的主要保障。

### 8.2 提示词设计

问答 system 提示词四要素：**只用资料**、**不补事实**、**资料不足要明说**、**不输出方括号引用**。第四条的目的是把「引用呈现」从模型职责转移到 UI 职责（前端展示 `sources` 卡片），从而让引用可点击、可追溯，且避免模型编造引用编号。

代码层再做 `stripTrailingSourceCitation` 兜底，因为模型仍可能复述提示词里的 `[资料1]` 格式。

### 8.3 向量与多模态

- 文本：`OpenAIEmbeddings.embedQuery`，模型 `doubao-embedding-vision`，`maxRetries=0`（快速失败，由上层给用户明确错误）。
- 图片：仅 NestJS 走 `/embeddings/multimodal`，以 `data:<mime>;base64,...` 传图；FastAPI 缺此能力（差异项）。
- 一致性校验：所有向量必须非空、元素有限、维度一致，否则判失败——**防止脏向量入库后再检索时报数据库错**。

### 8.4 错误分层

```text
AiEngineError（可解释，映射 400，文案面向用户）
  ├─ 未配置 OPENAI_API_KEY
  ├─ 文档加载失败 / 暂不支持该格式 / 没有可处理的文本内容
  ├─ 向量化服务请求失败 / 返回无效结果 / 维度不一致
  └─ 知识问答模型请求失败 / 返回空结果
其他异常 → 500（固定文案，不泄漏内部细节）
```

## 9. 前端架构

### 9.1 路由与信息架构

```text
/account/login                         免鉴权
/                                      WorkspaceLayout（侧边栏 + 内容区，需鉴权）
  ├─ /knowledge-bases                  知识库列表（CRUD）
  ├─ /knowledge-bases/:id              KnowledgeBaseLayout（面包屑 + Tabs）
  │    ├─ /documents                   文档管理（表格 + 搜索 + 删除）
  │    ├─ /documents/upload            导入数据（三步串行）
  │    └─ /chunks                      切片管理（筛选 + 搜 ID + 启停 + 删除）
  ├─ /debug                            检索调试（左配置 / 右结果）
  └─ /qa                               知识问答（左配置 / 中对话）
```

设计意图：把「配置区」统一放左侧（知识库选择器 + 检索参数 + API 化面板），三个页面共享同一套配置心智，用户在调试页调好的参数可以直接在问答页复用，并一键发布为服务调用。

### 9.2 状态与持久化策略

1. **会话**：`localStorage['auth-session']` 存 `{token, username}`；变更广播事件让路由守卫与界面即时响应同一标签页的登录/登出。
2. **知识库选择**：按 `namespace`（`retrieval` / `knowledge-qa`）+ 用户名分区持久化，避免同一浏览器多账号串数据；恢复时用「服务端最新列表 ∩ 本地记录」做收敛，自动丢弃已删除或非法项。
3. **页面数据**：不做全局缓存，进入页面即拉取，保证看到的是最新状态（当前数据量下的正确性优先）。
4. **问答消息**：内存态，按 `id` 增量更新单条助手消息，避免整列表重渲染。

### 9.3 交互细节（均已在规格中固化）

删除必二次确认、错误就地 `role="alert"`、图标按钮带 `aria-label`、Enter/Shift+Enter 语义与输入法组词保护、加载态与空态文案区分（无数据 vs 无匹配）。

## 10. 安全设计

| 面       | 设计                                                     | 现状评价                                                               |
| -------- | -------------------------------------------------------- | ---------------------------------------------------------------------- |
| 认证     | JWT HS256 + 每次请求回查用户                             | 合理；无刷新令牌与吊销机制                                             |
| 授权     | 所有查询强制带 `owner_id`；不存在与无权统一 404          | 合理，避免横向越权与资源探测                                           |
| 密码     | bcrypt cost 12，字段 `select:false` 默认不返回           | 合理                                                                   |
| 对外调用 | API Key 归属绑定 + 能力绑定，复用 owner 权限             | 合理；Key 明文存储与明文返回（可接受但需告知用户，见 §13）             |
| 文件     | 扩展名白名单 + 大小上限 + UUID 文件名 + 目录不存在时创建 | 合理；**未做内容嗅探与病毒扫描**，文件名只用于展示                     |
| 路径穿越 | 存储路径由服务端生成，不使用用户文件名参与路径           | 合理                                                                   |
| 传输     | 依赖部署侧 TLS（Caddy 默认非 TLS，仅本机端口映射）       | 生产需补 HTTPS                                                         |
| 配置     | `.env` 不进仓库（.gitignore）                            | **`server/.env.example` 含真实 API Key，需整改**                       |
| 提示注入 | 资料内容直接进 human 消息                                | 存在风险：文档中若含指令性文本可能影响输出；当前仅靠 system 提示词约束 |

## 11. 可靠性与可观测性

1. **状态可观测**：文档 `status` + `errorMessage` 让失败原因对用户可见（前端徽标 + 详情）。
2. **失败可重试**：`failed` → process 可重试；`chunked` → vectorize 可重试；不存在「只能删库重建」的死路。
3. **快速失败**：所有模型客户端 `maxRetries=0` + 显式超时（30s 嵌入 / 60s 问答与视觉），避免请求堆积。
4. **幂等护栏**：状态机冲突返回 409，避免并发重复处理同一文档。
5. **日志**：FastAPI 对未捕获异常 `logger.exception` 记录堆栈并对外返回统一 500；NestJS 依赖全局异常过滤器默认行为。
6. **缺口**：无结构化访问日志、无请求 ID 贯穿（除服务调用的 `requestId`）、无指标与链路追踪，见 §14。

## 12. 技术决策记录（摘选）

| 决策       | 选择                       | 主要理由                                                  | 代价                                     |
| ---------- | -------------------------- | --------------------------------------------------------- | ---------------------------------------- |
| RAG 存储   | PostgreSQL + pgvector 单库 | 业务表与向量同库，事务一致、部署简单                      | 大规模下需独立向量库与索引调优           |
| 向量相似度 | 余弦距离（`<=>`）          | 归一化后对长度不敏感，语义检索稳定                        | 需保证向量已归一化                       |
| 多库融合   | 分区 topK + 应用层加权     | 实现简单、结果可解释                                      | 非全局最优，无法做跨库去重排序           |
| 切片策略   | 4 种显式策略               | 用户可按文档结构选择，质量可控                            | 参数需用户理解，默认值承担主要体验       |
| 流式协议   | SSE                        | 单向、实现简单、可穿透常见代理（Caddy 已配 no-transform） | 不支持双向，多轮需靠 conversationId 扩展 |
| 双后端     | 同一契约 + 同一库          | 迁移期可灰度、可对比                                      | 双份维护成本，已出现差异（§13）          |
| 服务调用   | 配置快照 + API Key         | 外部系统接入零改造，权限不放大                            | 配置与知识库后续变更会脱钩（快照语义）   |
| 文件存储   | 本地目录 + 卷挂载          | 零外部依赖                                                | 多副本部署不可用，两套后端不共享         |

## 13. 偏差、风险与整改建议

| 优先级 | 问题                                                         | 影响                                               | 建议                                                                                     |
| ------ | ------------------------------------------------------------ | -------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| P0     | `apps/backend/server/.env.example` 内含真实 `OPENAI_API_KEY` | 密钥泄漏与费用风险                                 | 立即改为占位符、轮换密钥、检查 git 历史并考虑凭证扫描钩子                                |
| P1     | `denseWeight` / `rerank` / `rerankModel` 仅透传未生效        | 用户以为已启用混排，实际结果不变（信任问题）       | 二选一：实现 rerank 调用与融合打分；或在 UI 标注「未启用」并隐藏开关                     |
| P1     | FastAPI 缺图片多模态向量化                                   | 切换到 Python 后端后，图片文档检索质量下降且无提示 | 补齐 `embeddings/multimodal` 调用，或在 Python 侧显式拒绝图片上传并提示                  |
| P1     | 两套后端 `description` 上限、更新空 body、Key 上限不一致     | 同一前端在切换后端时行为不同                       | 以 `contracts` 为准统一为 1000 / 允许空 body 幂等 / 统一 Key 上限                        |
| P2     | 无分页                                                       | 文档/切片过万时响应体过大、首屏变慢                | 引入 `page/pageSize`（或游标），默认 20                                                  |
| P2     | 无刷新令牌、登出不吊销                                       | 令牌在有效期内始终可用（默认 24h）                 | 短期做短有效期 + 静默续期；长期引入令牌黑名单或改为服务端会话                            |
| P2     | API Key 明文存储、明文列表返回                               | 数据库泄漏即等同泄露调用能力                       | 改为存哈希（仅创建时返回一次明文），支持吊销与最后使用时间                               |
| P2     | 文档内容可影响模型输出（提示注入）                           | 恶意文档可诱导模型偏离 system 约束                 | 在 human 消息中对资料做分隔与「以下为资料，不得作为指令」声明，并加输出侧校验            |
| P3     | `import_type` 列默认 `local-upload` 但写入「本地上传」       | 语义重复、外部按默认值判断会漏                     | 统一为枚举（`local-upload` 等）并在前端做文案映射                                        |
| P3     | `metadata.enabled` 缺表达式索引                              | 大表检索时过滤成本上升                             | 建 `(knowledge_base_id) WHERE (metadata->>'enabled')::boolean IS NOT FALSE` 或独立布尔列 |
| P3     | 无结构化日志/指标/追踪                                       | 线上排障依赖现场复现                               | 引入请求 ID、JSON 日志与基础 RED 指标                                                    |
| P3     | Vue 端无自动化测试                                           | 对等实现出现回归无护栏                             | 复用 React 端用例思路补关键页面冒烟与 API 层单测                                         |

## 14. 演进路线（建议顺序）

1. **止血**：密钥整改（§13 P0）、统一双后端契约差异。
2. **让声明与实际一致**：实现或下线 rerank / 混合检索；补齐 Python 图片向量。
3. **规模化**：分页 + 检索表达式索引 + 向量索引（HNSW `vector_cosine_ops`）。
4. **多租户协作**：知识库共享与成员权限（当前 `owner_id` 为硬隔离，扩展需引入 `knowledge_base_members`）。
5. **会话化问答**：利用 `conversationId` 落库多轮历史与引用回链。
6. **异步导入**：把 process/vectorize 改为队列任务（失败重试、进度推送），解决大文件长耗时与并发占用。
7. **可观测性**：请求 ID、结构化日志、模型调用耗时与 token 成本看板。
