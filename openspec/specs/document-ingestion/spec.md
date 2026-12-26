# 文档导入与向量化规格

## 目的

把用户上传的本地文件转换成可检索的向量化切片。导入是一条**显式三段式流水线**：上传落盘（`upload`）→ 加载与切片（`process`）→ 向量化（`vectorize`）。每一步都是独立 HTTP 调用，因此任一步失败都可单独重试，且文档状态可观测。

```text
上传存储 → （图片文档）多模态理解 → 加载与切片 → 文本/图片向量化 → chunks.embedding
```

## 需求

### 需求：限定可上传的文件类型

系统应当只接受明确支持的扩展名，其余一律拒绝。

#### 场景：支持的类型

- **当** 上传扩展名属于 `.pdf`、`.docx`、`.md`、`.markdown`、`.txt`、`.csv`、`.xls`、`.xlsx`、`.png`、`.jpg`、`.jpeg`、`.webp`
- **那么** 允许进入后续流程（前端 `accept` 与后端白名单双向校验）

#### 场景：不支持的类型

- **当** 上传其他扩展名
- **那么** 返回 HTTP 400，`message` 为「暂不支持该文件格式，请上传 PDF、图片、Excel、Word 或 Markdown 文件」
- **并且** 前端在选中文件时即提示，不发起请求

### 需求：上传文档并持久化文件

系统应当保存原始文件到本地存储目录，并登记文档记录。

#### 场景：上传成功

- **当** `POST /api/knowledge-bases/{kbId}/documents`（`multipart/form-data`）携带 `file` 与切片参数
- **那么** 文件以 `{uuid}{扩展名}` 写入 `DOCUMENT_STORAGE_PATH`（默认 `.data/uploads`，自动创建目录）
- **并且** 创建 `documents` 记录：`status=pending`、`chunkCount=0`、`importType="本地上传"`、`mimeType`、`fileSize`、`strategy`、`chunkSize`、`chunkOverlap`
- **并且** 返回 `{ data: DocumentItem, success: true }`，并刷新知识库统计

#### 场景：文件过大

- **当** 文件超过 50 MB
- **那么** NestJS 由 `FileInterceptor` 的 `limits.fileSize=50MB` 拒绝；FastAPI 在流式写入时超过 `max_upload_size_bytes` 抛 400「文档大小不能超过 50 MB」
- **并且** 已写入的部分文件被清理

#### 场景：缺少文件

- **当** 请求未携带 `file`
- **那么** 返回 HTTP 400「请选择需要上传的文档」

#### 场景：落库失败

- **当** 文件已落盘但数据库写入失败
- **那么** 删除已落盘文件后再抛出错误，避免孤儿文件

#### 场景：中文文件名

- **当** 文件名包含非 ASCII 字符或因编码错误出现乱码
- **那么** 服务端对 latin-1/UTF-8 错编码做归一化还原（`normalizeUploadedFileName`），保证列表与来源名可读

### 需求：校验切片参数

系统应当在创建文档前校验切片策略与长度参数。

#### 场景：合法参数

- **当** `strategy` ∈ `intelligent | length | page | heading`（默认 `intelligent`），`chunkSize` ∈ [100, 4000]（默认 1000），`chunkOverlap` ∈ [0, 3999]（默认 100）且 `chunkOverlap < chunkSize`
- **那么** 参数写入文档记录，供后续切分使用

#### 场景：重叠不小于切片长度

- **当** `chunkOverlap >= chunkSize`
- **那么** 返回 HTTP 400「重叠长度必须小于切片长度」
- **并且** 前端在提交前即校验并提示「切片长度需为 100-4000，重叠长度需小于切片长度」

### 需求：按策略切分文档

系统应当根据文件类型与所选策略加载文本并生成切片。

#### 场景：智能切分（`intelligent`）

- **当** 选择智能切分
- **那么** 按文件结构保留语义单元：Markdown 用 `MarkdownTextSplitter`；Excel/CSV 逐行转成 `表头: 值 | ...` 的行级文档并记录 `rowNumber`/`sheetName`；PDF 记录 `pageNo`；其他文本用递归分隔符 `["\n\n","\n","。","！","？","；","，"," ",""]`

#### 场景：长度切分（`length`）

- **当** 选择长度切分
- **那么** 使用 `CharacterTextSplitter(separator="")` 严格按字符数切分

#### 场景：页切分（`page`）

- **当** 选择页切分
- **那么** 先按换页符 `\f` 拆分为页级文档并写入 `pageNo`，再按长度二次切分

#### 场景：标题切分（`heading`）

- **当** 选择标题切分
- **那么** 使用 `MarkdownTextSplitter` 按标题层级切分，并为每个切片附加 `sectionNo`

#### 场景：图片文档

- **当** 文件为图片（`.png/.jpg/.jpeg/.webp`）
- **那么** 先调用图片理解模型（`RAG_VISION_MODEL`）把图片内容转成适合检索的纯文本/Markdown，再按同样策略切片
- **并且** 若未配置图片理解引擎或未配置 `OPENAI_API_KEY`，返回 HTTP 400 且提示「未配置图片理解引擎，无法处理图片文档」/「未配置 OPENAI_API_KEY，无法完成图片内容理解」

#### 场景：无可处理内容

- **当** 加载后没有任何非空文本切片
- **那么** 返回 HTTP 400（图片文档提示「图片文档没有可处理的文本内容」，其他提示「文档没有可处理的文本内容」），文档状态置为 `failed`

#### 场景：切片元数据

- **当** 切片生成成功
- **那么** 每个切片写入 `metadata`：`contentType:"text"`、`loader`（`text|csv|docx|excel|image|pdf`）、`strategy`、`chunkNo`、`sourceName`，并按需附加 `pageNo`/`rowNumber`/`sheetName`/`sectionNo`
- **并且** 切片内容做 `trim()`，`charCount` 取内容长度，`chunkNo` 从 0 递增

### 需求：文档状态机

系统应当用状态字段表达导入进度，并拒绝非法状态跃迁。

#### 场景：状态取值

- **当** 文档存在
- **那么** `status` ∈ `pending`（待处理）、`processing`（切分中）、`chunked`（切分完成）、`embedding`（向量化中）、`completed`（完成）、`failed`（失败）

#### 场景：合法跃迁

- **当** 上传后 → `pending`；切分开始 → `processing`；切分成功 → `chunked`；向量化开始 → `embedding`；向量化成功 → `completed`
- **那么** 每次跃迁持久化，并清空或写入 `errorMessage`

#### 场景：并发或重复操作

- **当** 文档处于 `processing` 或 `embedding` 时再次调用切分/向量化
- **那么** 返回 HTTP 409「文档正在处理中」
- **当** 文档已是 `chunked` 或 `completed` 时再次切分
- **那么** 返回 HTTP 409「文档已完成切分」
- **当** 文档已是 `completed` 时再次向量化
- **那么** 返回 HTTP 409「文档已完成向量化」
- **当** 文档不是 `chunked` 时向量化
- **那么** 返回 HTTP 409「请先完成文档切分」

### 需求：切分失败可恢复

系统应当在切分失败时清空切片、记录错误，并允许重试。

#### 场景：切分异常

- **当** 加载或切分抛出异常
- **那么** 删除该文档已有切片，`chunkCount=0`，`status=failed`，`errorMessage` 写入异常信息
- **并且** `AiEngineError` 映射为 HTTP 400（透出具体原因），其他异常映射为 HTTP 500「文档切分失败」
- **并且** 之后可再次调用切分接口（`failed` 允许 → `processing`）

### 需求：向量化切片

系统应当为切片生成向量并写入 `chunks.embedding`。

#### 场景：向量化成功

- **当** `POST /api/knowledge-bases/{kbId}/documents/{docId}/vectorize` 且文档为 `chunked`
- **那么** 对全部切片调用嵌入模型（默认 `doubao-embedding-vision`），向量写回并在同一事务内把文档置为 `completed`
- **并且** 返回更新后的 `DocumentItem`

#### 场景：维度一致性校验

- **当** 返回向量为空、含非有限值，或各向量维度不一致
- **那么** 判为失败，返回 HTTP 400「文档向量化服务返回的向量维度不一致」或「文档向量化服务返回了无效结果」

#### 场景：向量化失败回退

- **当** 向量化抛错
- **那么** 文档状态回退为 `chunked`，写入 `errorMessage`，允许重试
- **并且** `AiEngineError` 映射 400，其他映射 500「文档向量化失败」

#### 场景：图片切片的多模态向量

- **当** 切片 `metadata.contentType` 为图片且文档是图片文件（仅 NestJS 实现）
- **那么** 调用 `/embeddings/multimodal` 以 base64 `image_url` 方式生成图片向量
- **并且** FastAPI 实现不做图片多模态向量化，仅对图片理解后的文本做嵌入（**已记录偏差**）

#### 场景：没有切片

- **当** 文档没有任何切片
- **那么** 返回 HTTP 400「文档没有可向量化的切片」

### 需求：删除文档

系统应当删除文档、其切片与磁盘文件。

#### 场景：删除成功

- **当** `DELETE /api/knowledge-bases/{kbId}/documents/{docId}`
- **那么** 删除 `documents` 行（切片经外键级联删除），删除磁盘文件（失败忽略），刷新知识库统计
- **并且** 返回 `{ data: { id }, success: true }`

#### 场景：文档不存在或非本人

- **当** 文档不属于该知识库或已被删除
- **那么** 返回 HTTP 404「文档不存在」

### 需求：前端导入编排

前端应当在一次用户操作内串联三步，并给出明确的进度与失败反馈。

#### 场景：一次点击完成导入

- **当** 用户在导入页选择文件、选择切分方式、填写切片参数后点击「完成」
- **那么** 依次调用 `uploadDocument → processDocument → vectorizeDocument`
- **并且** 三步全部成功时提示「{文件名} 已完成上传、切片和向量化」并跳回文档列表
- **并且** 任一步失败时中断后续步骤，保留错误提示与 Toast，用户可重新发起

#### 场景：切分方式说明

- **当** 展示切分方式选择
- **那么** 提供四项可选卡片：智能切分（按文件结构自动切分）、长度切分（按固定字符）、页切分（按页码）、标题切分（按标题层级）
- **并且** 选择智能切分时提示「优先保留文件结构，仅在单个结构单元超长时按以下参数继续切分」

#### 场景：文档列表状态展示

- **当** 浏览文档列表
- **那么** 状态以中文徽标呈现：等待处理 / 处理中 / 切分完成 / 向量化中 / 处理完成 / 处理失败
- **并且** 表格列包含文档名称、文档 ID、状态、处理策略、切片数、导入方式、更新时间、操作（切片详情、删除）
- **并且** 支持按名称搜索；删除需二次确认并提示「该文档生成的全部切片也会一并删除」
