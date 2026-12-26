# YW RAG AI Java 服务端

与 `apps/backend/server-python`（FastAPI）对标的 Java 实现，接口契约、数据库结构与切片/检索行为保持一致，可直接替换前端使用的 Python 服务。

## 技术栈

- Java 21 + Maven 3.9
- Spring Boot 3.5（Web、Validation、Spring Data JPA、开发者工具链）
- Spring AI 1.0（OpenAI 兼容协议，接入火山方舟豆包对话与向量模型）
- PostgreSQL 18 + pgvector（`hibernate-vector` 映射 `vector` 列）
- JJWT 0.12（HS256）+ Spring Security Crypto（BCrypt）
- Apache PDFBox 3（PDF）、Apache POI 5（Word / Excel）

## 目录结构

```text
apps/backend/server-java/
  pom.xml
  src/main/java/com/yw/rag/
    ai/            Spring AI 对话、向量化、图片理解与文档切片
    auth/          登录鉴权
    common/        统一响应、异常、SSE、健康检查
    config/        配置属性与 Web 配置（CORS、拦截器、枚举转换）
    document/      文档与切片管理
    knowledgebase/ 知识库管理
    knowledgeqa/   知识问答（含 SSE 流式）
    retrieval/     pgvector 检索
    security/      JWT 与当前用户解析
    servicecall/   API 化服务调用
    storage/       本地文件存储
  src/main/resources/
    application.yml
    db/schema.sql  可选的建表脚本（DB_INIT_MODE=always 时启用）
```

## 环境要求

- JDK 21
- Maven 3.9+
- PostgreSQL 18 + pgvector（可复用 `.devcontainer/docker-compose.yml` 启动的实例）

## 配置

复制环境变量模板并按需修改：

```bash
cp .env.example .env
```

Spring Boot 通过环境变量读取配置，字段与 Python 服务完全一致：`PORT`、`CORS_ORIGIN`、`DATABASE_*`、`JWT_SECRET`、`DOCUMENT_STORAGE_PATH`、`MAX_UPLOAD_SIZE_BYTES`、`OPENAI_BASE_URL`、`OPENAI_API_KEY`、`RAG_EMBEDDING_MODEL`、`RAG_CHAT_MODEL`、`RAG_VISION_MODEL`。

除 Python 侧的变量外，额外支持：

- `DB_INIT_MODE`：默认 `never`，表示不自动建表（复用 Python 服务的迁移结构）；设为 `always` 时会执行 `db/schema.sql` 建表。

## 启动

```bash
# 开发模式，默认监听 3002
mvn spring-boot:run

# 打包运行
mvn -DskipTests package
java -jar target/rag-ai-server-0.1.0.jar
```

- 健康检查：<http://localhost:3002/api/health>
- 端口默认 `3002`，避免与 NestJS（3000）、FastAPI（3001）冲突。

前端切换到 Java 服务时，在 `apps/frontend/web/.env.local` 中配置：

```bash
VITE_API_PROXY_TARGET=http://localhost:3002
```

## 接口

与 `server-python` 一一对应（统一响应体 `{"data": ..., "success": true}`，错误体 `{"error": ..., "message": ..., "statusCode": ...}`）：

| 方法 | 路径 |
| --- | --- |
| POST | `/api/user/register` |
| POST | `/api/auth/login` |
| POST | `/api/auth/logout` |
| GET | `/api/currentUser` |
| GET / POST | `/api/knowledge-bases` |
| GET / PATCH / DELETE | `/api/knowledge-bases/{id}` |
| GET / POST | `/api/knowledge-bases/{id}/documents` |
| POST | `/api/knowledge-bases/{id}/documents/{documentId}/process` |
| POST | `/api/knowledge-bases/{id}/documents/{documentId}/vectorize` |
| DELETE | `/api/knowledge-bases/{id}/documents/{documentId}` |
| GET | `/api/knowledge-bases/{id}/chunks` |
| PATCH | `/api/knowledge-bases/{id}/chunks/{chunkId}/enabled` |
| DELETE | `/api/knowledge-bases/{id}/chunks/{chunkId}` |
| POST | `/api/retrieval/search` |
| POST | `/api/knowledge-qa/chat` |
| POST | `/api/knowledge-qa/chat/stream`（SSE） |
| GET / POST | `/api/service-calls` |
| POST | `/api/service-calls/{id}/api-keys` |
| POST | `/api/service-calls/{id}/retrieval`（API Key 鉴权） |
| POST | `/api/service-calls/{id}/chat/stream`（API Key 鉴权，SSE） |
| GET | `/api/health`、`/health` |

## 测试

```bash
mvn test
```

覆盖切片算法、文档解析元数据、JWT 签发与校验、检索参数默认值以及本地文件存储。

## 与 Python 实现的差异

- 对话与向量化改用 Spring AI 的 `ChatModel` / `EmbeddingModel`，模型名、提示词、温度、错误信息保持一致。
- Spring AI 1.0 的 OpenAI 适配目前不解析 `reasoning_content` 字段，因此 SSE 流式响应中不会出现 `reasoning_delta` 事件；`retrieval`、`answer_delta`、`done`、`error` 事件结构与 Python 服务一致，前端可正常消费。
- 切片器按 LangChain 的 `CharacterTextSplitter`、`RecursiveCharacterTextSplitter`、`MarkdownTextSplitter` 语义复刻，切片元数据字段（`contentType`、`loader`、`strategy`、`chunkNo`、`sourceName`、`pageNo`、`rowNumber`、`sheetName`、`sectionNo`）完全对齐。
- 上传文件同样支持 PDF、图片（视觉模型解析）、Excel、Word、Markdown、CSV、纯文本，默认上限 50 MB。
