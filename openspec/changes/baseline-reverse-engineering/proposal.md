# 变更提案：基线逆向建档

## 为什么

代码已经实现了完整的多知识库 RAG 工作台（双后端 + 双前端 + AI 引擎包），但**没有与之匹配的需求与设计文档**：

1. 新成员只能靠读代码理解系统边界与业务规则，尤其「文档状态机」「多库加权检索」「SSE 事件序列」这三块规则分散在多个文件里。
2. NestJS 与 FastAPI 两套实现已出现若干不一致（`description` 上限、API Key 上限、图片多模态向量），没有权威文本可比对。
3. 存在「契约声明了但未实现」的能力（`rerank` / `denseWeight`），容易被误认为已生效。
4. 仓库中 `README.md` 只覆盖启动与接口清单，缺少数据模型、时序、状态机与安全边界说明。

因此需要一次**逆向建档**：把现状固化为可验证的 OpenSpec 规格 + 设计方案，作为后续迭代与双后端对齐的基线。

## 变更内容

本变更为**纯文档变更**，不修改任何运行时代码。

### 新增

- `openspec/project.md`：项目约定（技术栈、结构、命令、端口、环境变量、代码规范、测试现状、偏差索引）。
- `openspec/specs/user-auth/spec.md`
- `openspec/specs/knowledge-base/spec.md`
- `openspec/specs/document-ingestion/spec.md`
- `openspec/specs/chunk-management/spec.md`
- `openspec/specs/retrieval/spec.md`
- `openspec/specs/knowledge-qa/spec.md`
- `openspec/specs/service-call/spec.md`
- `openspec/specs/web-workspace/spec.md`
- `openspec/specs/shared-contracts/spec.md`
- `openspec/specs/platform-infra/spec.md`
- `openspec/specs/python-parity/spec.md`
- `openspec/changes/baseline-reverse-engineering/design.md`：架构、数据模型、接口契约、关键时序、AI 引擎、前端架构、安全、决策记录、风险与演进路线。

### 修改

- 无运行时文件。

## 影响

### 能力

全部 11 个能力域被首次纳入规格管理；后续任何实现变更都将产生「规格 delta」。

### 代码

无。文档与代码存在 6 处已知偏差，已在 `openspec/project.md §10` 与 `specs/python-parity` 中显式登记，并汇总为设计方案 §13 的整改清单（含 P0 密钥泄漏项）。

### 流程

- 新功能开发应先改 `openspec/specs/**`，再改代码。
- 涉及双后端的变更必须在同一变更内对齐，或在 `python-parity` 中登记差异。

## 未决问题

1. `rerank` / `denseWeight`：是实现重排与混合检索，还是先在 UI 上明确标注「未启用」？
2. FastAPI 是否补齐图片多模态向量化，作为双后端切换的前置条件？
3. 双后端长期策略：保留并行、择一收敛，还是 NestJS 作为 BFF + FastAPI 作为 AI 服务？
