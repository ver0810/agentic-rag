# AgenticRAG 架构设计优化方案

> 版本：v1.0  
> 生成日期：2026-07-27  
> 范围：Java 后端（bootstrap / infra-ai / framework）、前端（React + Vite）、Python 文档解析服务

---

## 1. 当前架构概览

项目采用 Java 多模块 Maven 构建 + React 前端 + Python 文档解析服务的组合：

```
agenticrag/
├── bootstrap/              # Spring Boot 应用入口，承载所有业务与基础设施适配
├── infra-ai/               # AI 抽象门面与 Spring AI 集成
├── framework/              # Redis、RocketMQ、限流、缓存等基础中间件适配
├── frontend/               # React 19 + Vite + TypeScript 单页应用
├── doc-parser-service/     # Python FastAPI + DeepDoc/ONNX 文档解析服务
└── resources/databases/    # PostgreSQL + pgvector schema
```

### 1.1 当前优势

1. **端口-适配器模式初具规模**：`VectorIndexPort`、`DocumentStoragePort`、`KnowledgeEmbeddingPort`、`RerankerPort` 等抽象降低了部分耦合。
2. **RAG pipeline 功能完整**：改写 → 向量+关键词混合检索 → RRF 合并 → 重排序 → 上下文扩展 → 生成 → trace 记录。
3. **多模型供应商支持**：基于 `AiProviderRouter` + `OpenAiCompatibleModelFactory` 支持 DeepSeek、Qwen、OpenAI 等。
4. **异步摄取能力**：RocketMQ + 轮询 Worker 两种模式并存。
5. **可观测性雏形**：trace、eval、cost estimator 已落地。

---

## 2. 核心问题诊断

### 2.1 `bootstrap` 模块过度臃肿

`bootstrap` 几乎承载了所有业务逻辑与基础设施实现：

- RAG 编排、文档解析、chunking、embedding、向量存储、reranker
- trace、eval、observability、feedback
- 用户/认证/会话管理
- AI 供应商配置

典型现象：

- `DefaultRagQueryService.java` 单类 **710 行**
- `UserAiProviderConfigServiceImpl.java` 单类 **682 行**
- `ChatServiceImpl.java` 混合会话管理、消息持久化、RAG/聊天路由、元数据序列化

**影响**：单点改动可能波及整条链路，单元测试难以编写，团队并行开发冲突高。

### 2.2 领域层与基础设施层耦合

- `infra-ai` 中放置了 `RagProperties`、`AiObservabilityProperties`，这些属于业务领域配置，不应由 AI 基础设施层持有。
- `bootstrap` 的 service 直接依赖 `KnowledgeChunkMapper`、`VectorIndexPort`、`KnowledgeEmbeddingPort`，领域逻辑和持久化/外部调用混在一起。
- `DocumentParserFactory` 直接持有 `PythonDocumentParser` Bean，fallback 逻辑写在工厂内部。

### 2.3 RAG Pipeline 单点复杂度过高

`DefaultRagQueryService` 同时负责：

- query rewrite
- 向量检索 + 关键词检索 + 并行控制
- RRF 合并
- rerank
- context expansion（window/parent）
- prompt 组装
- answer generation
- trace 记录
- self-RAG verification
- token/cost 估算

**具体问题**：

1. **SRP 严重违反**：一个类改动会影响整条链路。
2. **Self-RAG 阻塞生成**：`evaluateEvidence()` 在生成前调用 LLM，显著增加首 token 延迟。
3. **上下文扩展需要回查 DB**：`expandByWindow` 要根据 chunkIndex 去 `knowledgeChunkMapper` 批量查询，增加一次 DB 往返。
4. **embedding 缓存是本地 Caffeine**：多实例部署时缓存失效，且无法共享。
5. **RRF 与属性权重并存但不一致**：`RagProperties` 有 `vectorWeight`/`keywordWeight`，但实际使用 RRF，配置项产生误导。

### 2.4 摄取链路双轨并行，职责不清

当前同时存在两套机制：

1. `KnowledgeBaseServiceImpl.enqueueProcessDocument()` 发送 RocketMQ 事件
2. `DocumentIngestionWorker` 定时轮询 DB 抢任务 + lease 心跳

**问题**：

- 一个任务可能被 MQ 和轮询 Worker 同时处理（虽有 lease，但逻辑复杂）。
- `processDocument()` 是同步阻塞的，大文件会长期占用线程。
- 文档解析调用 Python HTTP 服务是同步的，容易超时。
- 解析 → chunk → embed → persist 全部在一个线程内完成，任何一步失败都要全量重试。
- pipeline 表（`t_ingestion_pipeline`、`t_ingestion_pipeline_node`）已定义但实际未使用。

### 2.5 AI 模型层抽象不足

1. `OpenAiCompatibleModelFactory` 注释写“非 AiModelFactory 实现”，却直接被 `UserAiProviderConfigServiceImpl` 依赖，而 `AiProviderRouter` 本应是统一入口。
2. 供应商目录 `PROVIDERS` 是 `static final Map` 硬编码，新增供应商必须改代码。
3. API Key 以**明文**存储在 `t_user_ai_provider_config`。
4. `DefaultAiChatService` 按 `conversationId` 缓存 `ChatClient`，但 system prompt / model 可能变化，缓存 key 不够细。
5. `ChatClient` 默认使用 `MessageChatMemoryAdvisor`，但 conversationId 通过 `defaultAdvisors` 参数设置，容易错用全局记忆。

### 2.6 向量与检索层可扩展性差

1. **单表承载所有 KB**：`t_knowledge_vector` 没有按 collection 隔离；删除 KB 走 `DELETE WHERE metadata->>'kbId' = ?`，大 KB 删除慢。
2. **缺少 HNSW 索引**：pgvector 默认没有建 `hnsw`/`ivfflat` 索引，高维向量检索在大数据量下性能差。
3. **全文检索质量有限**：`ts_rank_cd` + 简单中文 bigram，未集成更优的中文分词（如 pg_jieba/zhparser）。
4. **metadata 过滤使用 JSONB**：`metadata @> ?::jsonb` 虽然可用，但无法高效利用 JSONB 上的 GIN 索引过滤多字段。
5. **向量维度未做约束**：不同 embedding 模型可能产生不同维度，写入同一张表会报错。

### 2.7 前端架构单薄

1. `ChatInterface.tsx` 单个组件 660 行，管理 30+ 个 state。
2. 没有全局状态管理，所有 API 直接调用 axios。
3. 流式响应处理、消息 metadata 解析、feedback 都堆在组件里。
4. 缺少类型化的 API client、错误统一处理、loading 状态管理。

### 2.8 可观测性与评测体系待完善

- trace 数据写入 DB，但没有对接 OpenTelemetry / Micrometer metrics。
- 没有 latency/token/cost 的 histogram，无法做 SLO 监控。
- RAGAS 评测是同步 REST 调用，大数据集会超时。
- 用户 feedback（点赞/点踩）数据未用于模型或检索优化闭环。

### 2.9 安全与运维缺口

| 问题 | 风险 | 建议 |
|------|------|------|
| API Key 明文落库 | 泄露风险 | 加密或接入 Vault |
| JWT secret 配置默认值 | 弱密钥 | 启动强制校验长度 |
| 文件 path 未校验 | 路径遍历 | 校验 path，禁止 `..` |
| 无 Docker Compose | 部署困难 | 提供 compose + init sql |
| 无 API 文档 | 集成成本高 | 接入 springdoc-openapi |
| 测试覆盖极低 | 回归风险 | 核心 domain 补单测/集成测试 |

---

## 3. 优化目标

1. **清晰的分层与模块边界**：`bootstrap` 只负责启动与装配，业务逻辑下沉到领域模块。
2. **可编排的 RAG Pipeline**：支持节点级替换、异步后置校验、A/B 测试。
3. **可靠的异步摄取**：统一事件驱动，节点级失败重试，批量写入。
4. **统一的 AI 抽象**：`AiProviderRouter` 成为唯一入口，供应商配置化，密钥加密。
5. **高性能检索**：HNSW 索引、检索引擎可插拔、关键词检索升级。
6. **现代化前端**：状态管理、服务端状态缓存、组件拆分。
7. **生产级可观测性**：metrics、trace、alert、feedback 闭环。

---

## 4. 推荐架构蓝图

优化后的模块结构：

```
agenticrag/
├── bootstrap/                     # Spring Boot 启动 + 全局配置 + REST Controller 组装
├── framework/                       # Redis / RocketMQ / 限流 / 缓存 / 事件总线
├── infra-ai/                        # AI 抽象端口：ChatModel / EmbeddingModel / Reranker
├── domain-user/                     # 用户、认证、会话、AI 供应商配置
├── domain-knowledge/                # 知识库、文档、chunk、摄取 pipeline
├── domain-rag/                      # RAG pipeline 编排、trace、eval
├── adapter-persistence/             # MyBatis-Plus / PostgreSQL 实现
├── adapter-vector/                  # pgvector / Milvus / OpenSearch
├── adapter-storage/                 # 本地文件 / S3 / OSS
├── adapter-parser/                  # Java parser + Python parser client
├── adapter-reranker/                # DashScope / Cross-Encoder / Lexical
├── frontend/                        # React + Vite + Zustand + React Query
└── doc-parser-service/              # Python FastAPI（可独立仓库）
```

分层设计：

```
表现层 (Presentation)
  └── REST Controllers / React Components

应用层 (Application)
  ├── ChatApplicationService
  ├── KnowledgeApplicationService
  ├── RagQueryApplicationService
  └── IngestionPipelineApplicationService

领域层 (Domain)
  ├── entity: KnowledgeBase, Document, Chunk, ChatSession, Message...
  ├── repository.port: DocumentRepository, ChunkRepository, ChatSessionRepository...
  ├── service: RagPipeline, IngestionPipeline, QueryRewriteEngine...
  └── event: DocumentUploaded, ChunkEmbedded, RagQueryCompleted...

基础设施层 (Infrastructure)
  ├── persistence: MyBatis-Plus mappers
  ├── ai: Spring AI / OpenAI-compatible adapters
  ├── vector: pgvector / Milvus / OpenSearch
  ├── storage: local / S3 / OSS
  ├── parser: Java/ONNX/Python parsers
  ├── mq: RocketMQ publishers/listeners
  └── cache: Redis / Caffeine
```

---

## 5. 关键优化方案

### 5.1 RAG Pipeline 节点化重构

将 `DefaultRagQueryService` 拆分为可插拔的 Pipeline Node：

```java
interface RagNode<I, O> {
    O execute(I input, RagContext ctx);
}

class RewriteNode implements RagNode<String, List<String>> {}
class HybridRetrieveNode implements RagNode<List<String>, List<RetrievedChunk>> {}
class MergeNode implements RagNode<MergeInput, List<RetrievedChunk>> {}      // RRF / Weighted
class RerankNode implements RagNode<List<RetrievedChunk>, List<RetrievedChunk>> {}
class ContextExpandNode implements RagNode<List<RetrievedChunk>, List<RetrievedChunk>> {}
class GenerateNode implements RagNode<List<RetrievedChunk>, AnswerStream> {}
class FaithfulnessVerifyNode implements RagNode<AnswerStream, VerificationResult> {} // 异步
```

配合策略模式：

- `RewriteStrategy`：`SimpleRewrite`、`MultiQueryRewrite`、`NullRewrite`
- `MergeStrategy`：`RRFMerge`、`WeightedMerge`、`MaxScoreMerge`
- `RerankStrategy`：`DashScopeRerank`、`CrossEncoderRerank`、`LexicalRerank`
- `ContextExpandStrategy`：`WindowExpand`、`ParentExpand`、`NoopExpand`

**关键改进**：

- Self-RAG verification 改为**异步后置**，先生成答案返回流，faithfulness/groundedness 校验在流结束后异步执行并更新 trace。
- embedding 缓存迁移到 Redis，支持多实例共享。
- 明确 `RagProperties` 中 RRF 与 weight 的互斥关系，避免配置误导。

### 5.2 摄取 Pipeline 节点化与事件驱动

设计显式的 Pipeline DAG：

```
[Upload] → [Parse] → [Chunk] → [Embed] → [Index] → [Notify]
   ↑          ↑          ↑         ↑         ↑
 S3/本地   Python     多策略    Batch    pgvector
```

**关键改进**：

1. 统一 MQ 驱动，**去掉轮询 Worker**，保留 RocketMQ Consumer；使用 `lease_owner` + `lease_until` 做分布式锁防止重复消费。
2. Python 解析改为**异步任务-回调**模式：Java 侧发任务后立即返回任务 ID，Python 解析完成后通过 MQ 或回调回传结果。
3. 每个 pipeline 节点是独立幂等任务，失败后可按节点重试（如只重试 embed）。
4. 向量写入改为批量 `INSERT` 或 `COPY`，避免逐条 JDBC update。
5. 激活 `t_ingestion_pipeline` 与 `t_ingestion_pipeline_node` 表。

### 5.3 AI 模型层统一抽象

1. 让 `OpenAiCompatibleModelFactory` 实现 `AiModelFactory` 接口，`AiProviderRouter` 成为唯一入口。
2. 供应商目录从硬编码改为**配置化**：YAML 或 DB 表 `t_ai_provider_catalog`，支持热扩展。
3. API Key **加密存储**：使用 Jasypt / Spring Cloud Config 加密，或接入 Vault。
4. 增加**熔断/降级**：当用户指定供应商失败时，自动 fallback 到默认供应商。
5. Chat memory 抽象为 `ConversationMemoryPort`，由 `DatabaseChatMemory` 实现，避免 Spring AI advisor 隐藏实现细节。

### 5.4 向量检索性能优化

1. 创建 pgvector HNSW 索引：

```sql
CREATE INDEX idx_kv_embedding_hnsw ON t_knowledge_vector
  USING hnsw (embedding vector_cosine_ops)
  WITH (m = 16, ef_construction = 64);
```

2. 评估按 `kbId` 分区或分 collection 隔离，避免大 KB 删除时全表扫描。
3. 关键词检索升级：集成 pg_jieba / zhparser 中文分词，或引入 Elasticsearch/OpenSearch 做混合检索。
4. 向量维度校验：写入前校验模型输出维度，不同维度数据拒绝写入并提示重新索引。
5. 检索引擎可插拔：pgvector 做中小规模兜底，Milvus/Pinecone/OpenSearch 做大规模可选实现。

### 5.5 前端架构升级

1. 引入状态管理：**Zustand** 或 **Jotai**。
2. 引入服务端状态缓存：**TanStack Query (React Query)** 或 **SWR**。
3. 拆分 `ChatInterface`：
   - `ChatContainer`：编排
   - `useChatSession` hook
   - `useStreamingMessage` hook
   - `ChatStateStore`
4. 统一 API 层：`apiClient` 封装 axios interceptors，统一 JWT refresh、错误码、取消令牌。

### 5.6 可观测性与评测增强

1. 接入 **Micrometer + Prometheus**：
   - `rag.query.latency`（按 stage 拆分：rewrite/retrieve/rerank/generate）
   - `rag.retrieval.recall`
   - `ai.tokens.total` / `ai.cost.usd`
   - `ingestion.duration` / `ingestion.failure`
2. 接入 **OpenTelemetry**：trace 跨 Java/Python 服务透传。
3. RAGAS 评测改为**异步任务队列**，结果写入 `t_rag_eval_run`。
4. Feedback 数据回流：定期汇总 bad cases，生成 fine-tune / prompt 优化数据集。

---

## 6. 分阶段实施路线

### 阶段 1：治理与拆分（2–3 周，低风险）

1. 提取 `RagProperties`、`AiObservabilityProperties` 到 `domain-rag`。
2. 将 `DefaultRagQueryService` 拆分为 `RagPipeline` + Node 策略。
3. 将 `KnowledgeBaseServiceImpl` 拆分为 CRUD service + `IngestionPipelineOrchestrator`。
4. 统一 AI 入口：`OpenAiCompatibleModelFactory` 实现 `AiModelFactory`。
5. 供应商目录配置化（YAML/DB）。
6. 增加 pgvector HNSW 索引 + 向量维度元数据。
7. API Key 加密存储、JWT secret 启动校验、文件 path 校验。
8. 补齐 Docker Compose、springdoc-openapi、核心 domain 单元测试。

### 阶段 2：异步与可扩展（3–4 周）

1. 摄取 pipeline 节点化，MQ 统一驱动，去掉轮询 Worker。
2. Python parser 改为任务-回调或结果 MQ 回传。
3. RAGAS / eval 改为异步任务。
4. 引入 Micrometer + Prometheus + OpenTelemetry trace。
5. 前端引入 Zustand + React Query，拆分 `ChatInterface`。

### 阶段 3：智能化与高级检索（4–6 周）

1. 支持多向量索引、混合检索引擎（ES/OpenSearch）。
2. 引入查询意图识别（`t_intent_node` 已预留）。
3. Self-RAG / Agentic RAG：基于 verification 结果自动重检索。
4. 反馈闭环：bad case 收集、prompt A/B test、embedding fine-tune。
5. MCP 工具集成（`t_intent_node.mcp_tool_id` 已预留）。

---

## 7. 优先级最高的 10 项具体改动

| 优先级 | 改动项 | 目标收益 |
|--------|--------|----------|
| P0 | `DefaultRagQueryService` 拆为 Pipeline Node 架构 | 解耦、可测试、可扩展 |
| P0 | Self-RAG verification 改为异步后置 | 降低首 token 延迟 |
| P0 | 统一摄取事件驱动，去掉 `DocumentIngestionWorker` 轮询 | 避免双轨冲突 |
| P0 | 节点化摄取 pipeline，激活 `t_ingestion_pipeline_node` | 按节点重试、可观测 |
| P1 | `OpenAiCompatibleModelFactory` 实现 `AiModelFactory` | 统一 AI 入口 |
| P1 | 供应商目录配置化 | 热扩展供应商 |
| P1 | pgvector 加 HNSW 索引，评估按 kbId 分区 | 检索性能 |
| P1 | API Key 加密存储 | 安全合规 |
| P1 | 前端拆分 `ChatInterface` 并引入 Zustand + React Query | 可维护性 |
| P2 | 补齐 Docker Compose、OpenAPI、核心 domain 单元测试 | 工程化 |

---

## 8. 总结

当前 AgenticRAG 已经具备一个完整 RAG 产品的骨架，但在**模块边界、领域分层、pipeline 可编排性、可观测性、安全与运维**方面还有较大提升空间。

建议优先做：

1. **领域拆分**：让 `bootstrap` 回归启动器职责。
2. **RAG pipeline 节点化**：这是后续支持多 KB、多检索引擎、Agentic 能力扩展的基础。
3. **摄取链路事件化与节点化**：提升可靠性、可观测性和重试粒度。
4. **AI 模型层统一与配置化**：降低供应商接入成本，提升安全性。

完成以上改造后，项目将具备支撑大规模知识库、多租户、多检索引擎、Agentic RAG 演进的架构基础。

---

## 9. 实施状态

> 本章节记录当前已落地与待完成的优化项。

| 阶段 | 改动项 | 状态 |
|------|--------|------|
| 阶段 1 | `DefaultRagQueryService` 拆出 `HybridRetrieveService` | 已完成 |
| 阶段 1 | Self-RAG verification 改为异步后置 | 已完成 |
| 阶段 1 | 统一摄取事件驱动，引入 `NoOpEventPublisherAdapter`，MQ 可条件化关闭 | 已完成 |
| 阶段 1 | 节点化摄取 pipeline（`IngestionPipelineExecutor` + 5 个 Node） | 已完成 |
| 阶段 1 | `OpenAiCompatibleModelFactory` 统一 AI 入口，删除重复实现 | 已完成 |
| 阶段 1 | 供应商目录配置化（`AiProviderCatalogProperties`） | 已完成 |
| 阶段 1 | pgvector HNSW 索引 + schema 初始化 | 已完成 |
| 阶段 1 | API Key 加密存储（Jasypt） | 已完成 |
| 阶段 1 | JWT secret 启动长度校验 | 已内置 |
| 阶段 1 | 文件 path 校验 | 已完成 |
| 阶段 1 | 补齐 springdoc-openapi 与 Controller 注解 | 已完成（所有 RestController 已加 `@Tag`/`@Operation`） |
| 阶段 1 | 核心 domain 单元测试 | 持续补充中（`ApiKeyEncryptorTests`、`LocalDocumentStorageAdapterTests`、`IngestionPipelineExecutorTests` 已添加） |
| 阶段 2 | 去掉 `DocumentIngestionWorker` 轮询，MQ 完全统一 | 部分完成（Worker 仍存在，可关闭） |
| 阶段 2 | Python parser 改为任务-回调/结果 MQ 回传 | 待完成 |
| 阶段 2 | RAGAS / eval 改为异步任务 | 待完成 |
| 阶段 2 | 引入 Micrometer + Prometheus + OpenTelemetry trace | 待完成 |
| 阶段 2 | 前端引入 Zustand + React Query，拆分 `ChatInterface` | 待完成 |
| P2 | Docker Compose 开发环境 | 按用户要求保留到后续阶段 |

