# 切片管理规格

## 目的

切片（chunk）是检索的最小单位。切片管理提供对切片原文的查看、按文档筛选、按切片 ID 搜索，以及**生效开关**——被禁用的切片不参与向量检索，但保留在库中以便随时恢复。

## 需求

### 需求：列出知识库下的全部切片

系统应当返回指定知识库的全部切片，供运营侧审阅。

#### 场景：查看切片列表

- **当** 携带有效令牌请求 `GET /api/knowledge-bases/{kbId}/chunks`
- **那么** 返回 `{ data: ChunkItem[], success: true }`，按 `chunkNo asc, id asc` 排序
- **并且** 每条包含 `id`、`knowledgeBaseId`、`documentId`、`chunkNo`、`sourceName`、`content`、`charCount`、`embedded`（`embedding` 是否非空）、`enabled`、`metadata`、`createdAt`、`updatedAt`

#### 场景：知识库不属于当前用户

- **当** 知识库不存在或归属他人
- **那么** 返回 HTTP 404「知识库不存在」

#### 场景：空切片

- **当** 知识库尚无切片
- **那么** 返回空数组，前端展示「未找到匹配的切片」空态

### 需求：切片启用开关

系统应当允许逐条禁用/启用切片，禁用后立即从检索候选中排除。

#### 场景：禁用切片

- **当** 请求 `PATCH /api/knowledge-bases/{kbId}/chunks/{chunkId}/enabled`，body 为 `{ "enabled": false }`
- **那么** 将 `enabled` 写入 `chunks.metadata.enabled`，返回更新后的 `ChunkItem`
- **并且** 检索 SQL 使用 `COALESCE((chunk.metadata ->> 'enabled')::boolean, TRUE)` 过滤，因此未显式设置过的切片默认为启用

#### 场景：启用切片

- **当** 同样的请求 body 为 `{ "enabled": true }`
- **那么** 切片重新参与检索，`embedded` 状态不变

#### 场景：开关状态展示

- **当** 前端渲染切片
- **那么** `enabled` 取自 `metadata.enabled !== false`，即缺省视为启用
- **并且** 切换时按钮进入更新中态，失败以 Toast 提示「切片启用状态更新失败」

### 需求：删除切片

系统应当支持删除单条切片并同步计数。

#### 场景：删除成功

- **当** 请求 `DELETE /api/knowledge-bases/{kbId}/chunks/{chunkId}`
- **那么** 删除该行，重算该文档的 `chunkCount`（重算而非自减，NestJS 实现按 count 回写；FastAPI 实现按 `max(0, chunkCount-1)` 递减），并刷新知识库统计
- **并且** 返回 `{ data: { id }, success: true }`

#### 场景：切片不存在

- **当** 切片不属于该知识库或已被删除
- **那么** 返回 HTTP 404「切片不存在」

#### 场景：删除确认

- **当** 前端点击删除
- **那么** 二次确认文案为「确定删除切片 #{chunkNo+1} 吗？该操作无法撤销。」

### 需求：前端切片审阅体验

前端应当提供高效的切片浏览与定位能力。

#### 场景：按文档筛选

- **当** 打开 `/knowledge-bases/{id}/chunks`
- **那么** 顶部提供文档下拉筛选（默认「全部文档」，选项按文档名排序）
- **并且** 选项与 URL 查询参数 `?documentId=` 双向同步，可从文档列表「切片详情」直接定位到某文档的切片

#### 场景：按切片 ID 搜索

- **当** 在搜索框输入关键字
- **那么** 以切片 ID 字符串包含匹配做前端过滤，并实时显示「共 N 个切片」

#### 场景：切片卡片信息

- **当** 展示单条切片
- **那么** 显示序号（`chunkNo + 1`）、字符数、正文（保留换行）、来源文档名、文档 ID、切片 ID、更新时间
- **并且** 悬停/聚焦时才显示启停开关与删除按钮，移动端常显
