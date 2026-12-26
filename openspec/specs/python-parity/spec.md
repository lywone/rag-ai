# FastAPI 对等实现规格

## 目的

在迁移/替代阶段，FastAPI 服务端应在**表结构、JWT、HTTP 契约、SSE 事件、AI 行为**上与 NestJS 保持一致，使前端只需切换 `VITE_API_PROXY_TARGET` 即可对接。差异必须被显式记录而非隐式漂移。

## 需求

### 需求：端点对等

系统应当覆盖与 NestJS 完全相同的业务端点集合。

#### 场景：端点清单

- **当** 使用 FastAPI 服务端
- **那么** 提供：`POST /api/user/register`、`POST /api/auth/login`、`POST /api/auth/logout`、`GET /api/currentUser`；`GET|POST /api/knowledge-bases`、`GET|PATCH|DELETE /api/knowledge-bases/{id}`；`GET|POST /api/knowledge-bases/{id}/documents`、`POST .../documents/{docId}/process`、`POST .../documents/{docId}/vectorize`、`DELETE .../documents/{docId}`；`GET .../chunks`、`PATCH .../chunks/{chunkId}/enabled`、`DELETE .../chunks/{chunkId}`；`POST /api/retrieval/search`；`POST /api/knowledge-qa/chat`、`POST /api/knowledge-qa/chat/stream`；`GET|POST /api/service-calls`、`POST /api/service-calls/{id}/api-keys`、`POST /api/service-calls/{id}/retrieval`、`POST /api/service-calls/{id}/chat/stream`

### 需求：数据模型对等

系统应当使用与 TypeORM 实体一一对应的表结构与约束。

#### 场景：表与约束

- **当** 执行迁移
- **那么** 生成 `users`（`username` 唯一）、`knowledge_bases`（`UQ_knowledge_bases_owner_name`）、`documents`（`IDX_documents_knowledge_base_updated_at`）、`chunks`（`UQ_chunks_document_no`、`IDX_chunks_knowledge_base_chunk_no`、`embedding VECTOR`、`metadata JSONB` 默认 `{}`）、`service_calls`（`IDX_service_calls_owner_capability`、`config JSONB`）、`api_keys`（`UQ_api_keys_key`）
- **并且** 外键均 `ON DELETE CASCADE`；主键类型：业务表整型自增，`service_calls`/`api_keys` 为 UUID

### 需求：鉴权对等

系统应当接受与签发同一格式的 JWT。

#### 场景：令牌格式

- **当** 登录
- **那么** 使用 HS256 签发 `{ sub, username, exp }`；`sub` 为整型用户 id；解码时校验 `sub` 可转为整数，否则 401「登录状态已失效」

#### 场景：密码哈希

- **当** 注册
- **那么** 使用 bcrypt（pwdlib `BcryptHasher`）生成 60 字符哈希，与 NestJS `bcryptjs(cost=12)` 互相可校验

### 需求：异步实现约束

系统应当使用异步栈，避免阻塞事件循环。

#### 场景：IO 策略

- **当** 处理请求
- **那么** 数据库走 SQLAlchemy AsyncEngine（`postgresql+asyncpg`）；文件读写走 `aiofiles`/`asyncio.to_thread`；LangChain 使用 `ainvoke`/`astream`/`aembed_query`；同步型文档解析（openpyxl/xlrd）通过 `to_thread` 执行

#### 场景：依赖注入方式

- **当** 组装服务
- **那么** 通过 FastAPI `Depends` 在路由层构造 `Settings`、`AsyncSession`、AI 引擎与服务对象（无全局单例 App 状态），并在 lifespan 结束时 `dispose_engine()`

### 需求：错误响应对等

系统应当用统一异常层输出与 NestJS 相同的错误结构。

#### 场景：异常映射

- **当** 抛出业务异常
- **那么** `BadRequestError(400)`、`UnauthorizedError(401)`、`NotFoundError(404)`、`ConflictError(409)`、`InternalServerError(500)` 输出 `{ error: <HTTP 短语>, message, statusCode }`
- **并且** Pydantic 校验错误输出 `message: string[]`；未捕获异常记录日志并返回 500「服务器内部错误」

### 需求：AI 行为对等

系统应当复用相同的模型、提示词与切片算法语义。

#### 场景：提示词与模型

- **当** 问答
- **那么** system 提示词与 NestJS 文本一致；`temperature=0`、`max_retries=0`、`stream_usage=True`、`extra_body={"thinking": {"type": "enabled"}}`、超时取 `RAG_*_TIMEOUT_MS / 1000`

#### 场景：切片算法

- **当** 切分
- **那么** 复用相同策略语义与递归分隔符、相同的结构化元数据（`pageNo`/`rowNumber`/`sheetName`/`sectionNo`）、相同的空内容报错文案

### 需求：已存在的实现差异必须显式记录

系统应当承认并跟踪以下差异，避免其成为隐性 bug。

#### 场景：差异清单

- **当** 对照两套实现
- **那么** 差异为：

| 项                        | NestJS                           | FastAPI                           |
| ------------------------- | -------------------------------- | --------------------------------- |
| 知识库 `description` 上限 | 1000                             | 500                               |
| 更新知识库空 body         | 200 无变更                       | 400「至少提供一个需要更新的字段」 |
| 每个服务调用 API Key 上限 | 无限制                           | 5                                 |
| 图片切片多模态向量        | 支持（`/embeddings/multimodal`） | 不支持（仅文本嵌入）              |
| DOCX 加载器               | `DocxLoader`                     | `Docx2txtLoader`                  |
| PDF 加载器                | `PDFLoader(splitPages)`          | `PyPDFLoader(mode="page")`        |
| CSV/文本编码              | 默认（UTF-8）                    | `autodetect_encoding=True`        |
| XLS 支持                  | `xlsx` 统一读取                  | `openpyxl`(.xlsx) + `xlrd`(.xls)  |
| 删除切片后的 `chunkCount` | 重新 count                       | `max(0, count-1)`                 |
| 建表方式                  | TypeORM `synchronize`            | Alembic 迁移                      |
| 额外端点                  | 无                               | `/health`、`/api/health`、`/docs` |

#### 场景：差异处置原则

- **当** 新增功能
- **那么** 优先在 NestJS 实现并在同一变更内补齐 FastAPI 对等实现，或在本文件登记差异并给出理由
