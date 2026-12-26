# 共享契约规格

## 目的

`packages/contracts` 是前后端与「双后端」之间的**唯一类型事实来源**。它让 React/Vue 前端在编译期获得接口字段约束，同时迫使 NestJS 与 FastAPI 的响应结构保持一致。

## 需求

### 需求：单一契约包

系统应当由 `@yw-rag-ai/contracts` 导出全部 HTTP 契约类型，前后端以 workspace 依赖引用。

#### 场景：引用方式

- **当** 任一前端或服务端需要使用接口类型
- **那么** 从 `@yw-rag-ai/contracts` 导入（前端运行时仅导入类型，包产出 `dist/index.mjs` 与 `dist/index.d.mts`）

#### 场景：禁止散落定义

- **当** 新增或修改接口字段
- **那么** 必须先改契约包，再同步两套服务端与前端（避免三处手写结构漂移）

### 需求：统一成功响应封装

系统应当以 `{ data, success }` 包装成功响应。

#### 场景：泛型成功体

- **当** 返回业务数据
- **那么** 使用 `ApiSuccess<T> = { data: T; success: true }`

#### 场景：删除响应

- **当** 删除知识库/文档/切片
- **那么** 返回 `ApiSuccess<{ id: number }>`（语义化别名 `DeleteKnowledgeBaseResponse` 等）

#### 场景：登出响应

- **当** 登出
- **那么** 返回 `{ success: true }`（无 `data` 字段，契约类型为 `LogoutResponse`）

### 需求：统一错误响应

系统应当以固定结构返回错误。

#### 场景：错误结构

- **当** 任一接口失败
- **那么** 返回 `{ error: string, message: string | string[], statusCode: number }`（`ApiErrorResponse`），前端统一取首个 `message` 展示

### 需求：枚举与字面量类型

系统应当以字面量类型固定业务枚举取值。

#### 场景：核心枚举

- **当** 使用以下字段
- **那么** 取值为：`ChunkStrategy = 'intelligent' | 'length' | 'page' | 'heading'`；`DocumentStatus = 'pending' | 'processing' | 'chunked' | 'embedding' | 'completed' | 'failed'`；`ServiceCapability = 'retrieval' | 'knowledge_qa'`

### 需求：流式事件契约

系统应当用可判别联合类型描述 SSE 事件。

#### 场景：问答事件

- **当** 定义 `KnowledgeQaStreamEvent`
- **那么** 为 `retrieval`（`query`,`sources`）、`reasoning_delta`（`content`）、`answer_delta`（`content`）、`done`（`stats`）、`error`（`message`）的可判别联合，`type` 为判别字段

#### 场景：服务调用事件

- **当** 定义 `ServiceCallStreamEvent`
- **那么** 为 `metadata`（`requestId`,`conversationId`）与 `KnowledgeQaStreamEvent` 的联合

### 需求：字段命名映射

系统应当保证数据库 `snake_case` 与 HTTP `camelCase` 的稳定映射。

#### 场景：默认映射

- **当** FastAPI 序列化响应
- **那么** 通过 `alias_generator=to_camel` + `populate_by_name=True` 输出 camelCase 字段（如 `documentCount`、`chunkNo`、`knowledgeBaseName`）

#### 场景：例外字段

- **当** 返回登录令牌
- **那么** 字段名保持 `access_token`（通过 `serialization_alias` 显式指定），与 NestJS 一致

#### 场景：请求体反序列化

- **当** 前端提交 camelCase JSON（如 `knowledgeBaseId`、`topK`）
- **那么** FastAPI 能按别名接收；表单上传的参数使用 `chunkSize`/`chunkOverlap` 别名

### 需求：共享 UI 包为占位

系统应当保留共享 UI 包的位置，但当前不承担实现。

#### 场景：现状

- **当** 引入 `@yw-rag-ai/ui`
- **那么** 仅导出空对象（`export {}`），各前端各自维护 `components/ui`，
- **并且** 未来抽取共享组件时应先在本包落地再迁移双端
