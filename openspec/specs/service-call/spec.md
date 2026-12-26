# 服务调用（API 化）规格

## 目的

把在「检索调试」或「知识问答」页调好的知识与参数（选哪些知识库、权重、topK、阈值等）**固化**为一个可被外部系统调用的服务，并签发 API Key 供第三方以 HTTP / SSE 方式接入，无需把用户 JWT 交给对方。

## 需求

### 需求：创建服务调用

系统应当把一份检索/问答配置发布为服务调用。

#### 场景：创建成功

- **当** `POST /api/service-calls`，body 为 `{ capability, name, description?, config }`
- **那么** `capability` ∈ `retrieval | knowledge_qa`；`name` 非空且 ≤ 100；`description` 可选且 ≤ 500
- **并且** `config` 结构为 `{ knowledgeBases: [{ knowledgeBaseId, weight }], topK, minScore, denseWeight, rerank, rerankModel? }`，`knowledgeBases` 允许 1–15 个且需全部属于当前用户，否则 404「知识库不存在」
- **并且** 返回 `{ data: ServiceCall, success: true }`，`id` 为 UUID

#### 场景：数量上限

- **当** 当前用户某类能力（`retrieval` 或 `knowledge_qa`）已创建 5 个服务调用
- **那么** 返回 HTTP 400「每类服务调用最多创建 5 个」

#### 场景：前端入口

- **当** 在检索调试页或知识问答页左侧点击「创建服务」
- **那么** 使用当前页面已选知识库与参数预填 `config`；弹窗要求填写服务名称（默认「知识检索服务」/「知识问答服务」）、描述、首个 API Key 名称（默认「默认 API Key」）
- **并且** 创建成功后紧接着创建第一个 API Key，并提示「服务调用创建成功 / 已生成 API Key 和调用配置」

### 需求：列出服务调用

系统应当按能力筛选返回当前用户的服务调用。

#### 场景：按能力查询

- **当** `GET /api/service-calls?capability=retrieval`
- **那么** 仅返回该用户该能力的服务调用，且**带出全部 API Key**（用于界面展示），按 `updatedAt` 倒序

#### 场景：不带筛选

- **当** 省略 `capability`
- **那么** 返回该用户全部服务调用

### 需求：签发 API Key

系统应当为服务调用生成不可预测的调用凭证。

#### 场景：创建 Key

- **当** `POST /api/service-calls/{id}/api-keys`，body `{ name }`
- **那么** 生成形如 `mk_<base64url(24 字节随机)>` 的 key（NestJS `randomBytes(24).toString('base64url')`；FastAPI `token_urlsafe(24)`，字符集略有差异），记录 `creator` 为服务归属用户的用户名
- **并且** 返回 `{ data: ApiKey, success: true }`，其中包含**明文 key**

#### 场景：Key 数量上限

- **当** 同一服务调用已有 5 个 API Key
- **那么** FastAPI 实现返回 HTTP 400「每个服务调用最多创建 5 个 API Key」；NestJS 实现**无此限制**（已记录偏差）

#### 场景：非本人操作

- **当** 对不属于当前用户的服务调用创建 Key
- **那么** 返回 HTTP 404「服务调用不存在」

### 需求：用 API Key 认证回调

系统应当用 API Key 而非用户 JWT 鉴权外部调用。

#### 场景：认证通过

- **当** 请求头为 `Authorization: Bearer <API Key>` 且该 Key 属于该 `serviceCallId`
- **那么** 以服务归属用户的身份执行检索/问答（即数据隔离仍按原用户生效）

#### 场景：缺少或错误的 Key

- **当** 请求头缺少 Bearer 前缀或无 token
- **那么** 返回 HTTP 401「缺少 API Key」
- **当** Key 与该服务调用不匹配
- **那么** 返回 HTTP 401「API Key 无效」
- **当** 服务调用不存在或其归属用户已删除
- **那么** 返回 HTTP 401「服务调用不存在」

### 需求：能力匹配校验

系统应当防止跨能力调用端。

#### 场景：能力不匹配

- **当** 用 `retrieval` 能力的服务调用请求 `/chat/stream`，或反之
- **那么** 返回 HTTP 404「服务调用不存在」

### 需求：检索型服务端点

系统应当提供一次性 JSON 检索调用。

#### 场景：调用检索

- **当** `POST /api/service-calls/{id}/retrieval`，body `{ query }`
- **那么** 用服务配置（`config`）+ `query` 参数化执行检索
- **并且** 返回与 `POST /api/retrieval/search` 相同结构的 `{ data: { query, params, results }, success: true }`（`Content-Type: application/json`）

### 需求：问答型服务端点（流式）

系统应当提供 SSE 流式问答调用。

#### 场景：调用问答

- **当** `POST /api/service-calls/{id}/chat/stream`，body `{ message, query?, conversationId? }`
- **那么** 以 `query ?? message` 作为检索问题，`message` 必填且 1–1500，`conversationId` 可选且 ≤ 100
- **并且** 首先推送 `metadata` 事件 `{ type: "metadata", requestId: "req_<uuid>", conversationId: "<传入或 conversation_<uuid>>" }`
- **并且** 随后复用知识问答的 `retrieval → reasoning_delta → answer_delta → done` 事件序列
- **并且** 异常时推送 `{ type: "error", message }`（未知错误统一为「服务调用失败」）

#### 场景：调用示例

- **当** 前端打开服务详情抽屉
- **那么** 展示服务 ID、API Key 列表（可切换、可复制、可继续创建）、请求地址（`/api/service-calls/{id}/retrieval` 或 `/chat/stream`）、可直接复制的 `curl` 示例（问答附带 `-N`）
- **并且** 说明响应类型：检索为 `application/json`，问答为 `text/event-stream`

### 需求：服务调用与知识库删除的关系

系统应当明确服务调用引用已删除知识库时的行为。

#### 场景：引用的知识库被删除

- **当** 服务调用 `config.knowledgeBases` 中的知识库被删除后再次调用
- **那么** 检索阶段归属校验失败，返回 HTTP 404「知识库不存在」
- **并且** 服务调用本身不被级联删除（`service_calls.owner_id` 仅随用户删除而级联）
