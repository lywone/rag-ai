# 多知识库检索规格

## 目的

在多个知识库上做加权向量检索，为「检索调试」页与「知识问答」提供候选切片。检索结果需可解释：每命中切片带相似度得分、来源文档、知识库名与元数据。

## 需求

### 需求：检索入参约束

系统应当对检索参数做严格校验，避免越界查询。

#### 场景：请求体结构

- **当** 请求 `POST /api/retrieval/search`
- **那么** 请求体为 `{ query, knowledgeBases: [{ knowledgeBaseId, weight }], topK, minScore, denseWeight, rerank, rerankModel? }`

#### 场景：字段取值范围

- **当** 校验请求体
- **那么** `query` 长度 1–1500 且 `trim()` 后非空；`knowledgeBases` 长度 1–15 且 `knowledgeBaseId` 不重复、`weight` ∈ [0.1, 1]（最多两位小数）；`topK` ∈ [1, 50] 默认 10；`minScore` ∈ [0, 1] 默认 0；`denseWeight` ∈ [0, 1] 默认 0.5；`rerank` 布尔默认 false；`rerankModel` 可选且 ≤ 100 字符

#### 场景：query 为空

- **当** `query` 为空白字符串
- **那么** 返回 HTTP 400「请输入要检索的内容」

#### 场景：知识库重复

- **当** `knowledgeBases` 中出现重复 `knowledgeBaseId`
- **那么** 返回 HTTP 400（NestJS `ArrayUnique` / FastAPI 校验「知识库不能重复」）

### 需求：知识库归属校验

系统应当确保只能检索当前用户自己的知识库。

#### 场景：包含他人的知识库

- **当** `knowledgeBases` 中任一 `knowledgeBaseId` 不存在或不属于当前用户
- **那么** 返回 HTTP 404「知识库不存在」（整体拒绝，不降级为部分检索）

### 需求：查询向量化

系统应当把查询文本向量化后用于相似度计算。

#### 场景：向量化成功

- **当** 检索请求通过校验
- **那么** 使用与文档嵌入相同的模型与端点（`RAG_EMBEDDING_MODEL` / `OPENAI_BASE_URL`）对 `query` 做嵌入

#### 场景：向量化失败

- **当** 未配置 `OPENAI_API_KEY`、请求超时或返回非法向量
- **那么** 返回 HTTP 400，透出 `AiEngineError` 文案（如「未配置 OPENAI_API_KEY，无法完成文档向量化」「查询向量化服务返回了无效结果」）

### 需求：向量相似度检索

系统应当用 pgvector 余弦距离检索，并对多知识库做公平配额。

#### 场景：按库分区取候选

- **当** 执行检索
- **那么** 通过 `ROW_NUMBER() OVER (PARTITION BY knowledge_base_id ORDER BY embedding <=> $vector)` 为每个知识库各取前 `topK` 条（保证小库不被大库淹没）
- **并且** 仅选择 `embedding IS NOT NULL` 且未被禁用的切片（`COALESCE((metadata->>'enabled')::boolean, TRUE)`）
- **并且** 关联 `knowledge_bases` 取得 `knowledgeBaseName`

#### 场景：相似度计算

- **当** 计算得分
- **那么** `score = 1 - (embedding <=> query_vector)`，并 clamp 到 [0, 1]、保留 6 位小数

### 需求：加权排序与阈值过滤

系统应当在候选集上做加权排序、阈值过滤与最终截断。

#### 场景：加权排序

- **当** 得到候选行
- **那么** 以 `score * weight` 作为排序键降序排序（`weight` 缺省为 1）

#### 场景：最低相似度过滤

- **当** 设置 `minScore > 0`
- **那么** 丢弃原始 `score < minScore` 的结果

#### 场景：最终截断

- **当** 排序完成
- **那么** 取前 `topK` 条返回（注意：分区阶段与最终截断都使用 `topK`）

### 需求：统一检索响应

系统应当返回可追溯的检索结果。

#### 场景：响应结构

- **当** 检索成功
- **那么** 返回 `{ data: { query, params, results }, success: true }`
- **并且** `params` 回显完整入参（便于复现与调试）
- **并且** `results[]` 包含 `chunkId`、`knowledgeBaseId`、`knowledgeBaseName`、`documentId`、`sourceName`、`content`、`score`、`metadata`

#### 场景：零命中

- **当** 过滤后无结果
- **那么** 返回空数组，前端提示「未命中相关内容」，并建议调整查询内容、结果数量或最低相似度

### 需求：检索调试页（前端）

前端应当提供可视化调试入口，可反复调参对比。

#### 场景：左侧配置区

- **当** 打开 `/debug`
- **那么** 左侧自上而下为：知识库选择器、检索参数面板、API 化面板
- **并且** 未选择任何知识库时禁用检索按钮并提示「请先在左侧添加参与检索的知识库」

#### 场景：检索参数面板

- **当** 调整参数
- **那么** 支持数字输入 + 滑杆联动设置「最大召回数量」（1–50）、「最低相似度」（0–1，步长 0.01）、「混排模型」开关与模型下拉
- **并且** `Dense Weight` 当前固定为 `0.50` 且只读（未参与计算，见偏差）

#### 场景：结果展示

- **当** 检索返回
- **那么** 以卡片展示：相似度徽标（两位小数）、来源文档名、切片 ID、知识库名、切片正文
- **并且** 提供「检索历史」按钮快速回填示例查询

### 需求：混合检索与重排的能力声明（当前未生效）

系统应当在契约层接受 `denseWeight`、`rerank`、`rerankModel`，但当前实现**仅做稠密向量检索**。

#### 场景：参数仅透传

- **当** 传入 `denseWeight`、`rerank=true`、`rerankModel`
- **那么** 参数被校验、写入 `params` 回显并随服务调用配置持久化
- **并且** 不改变检索打分结果（无稀疏检索融合、无 rerank 调用）

#### 场景：前端混排模型清单

- **当** 打开混排模型下拉
- **那么** 选项来自前端常量 `retrieval-models.ts`，其取值会随请求发送，但服务端未使用
