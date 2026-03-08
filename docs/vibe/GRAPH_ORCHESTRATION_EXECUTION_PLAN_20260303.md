# Graph 编排落地计划（2026-03-03）

## 背景与目标

在已完成 knowledge-service 与 Python `src/knowledge`（排除 lightrag）核心能力对齐后，下一阶段重点是将 **Agent 调用链** 与 **Graph 服务能力** 连通，形成可用于生产验证的“检索 + 图谱”闭环。

当前关键缺口：
- `agent-service` 的 `DatabaseTool` 仍为占位实现，未真正调用 graph Dubbo 服务。
- `graph-service` 已具备 REST + Dubbo 图查询能力，但未被 agent 侧有效消费。

---

## 实施顺序（建议）

### P0（本轮立即实施）—— Agent 图工具接线

**目标**
- 将 `agent-service` 的 `DatabaseTool` 从占位实现升级为可调用 graph Dubbo 的真实实现。
- 最小闭环支持：
  - `queryGraph(...)`：可执行图查询请求。
  - `findEntity(...)`：可按实体名进行图查询。

**范围**
- 模块：`agent-service`
- 文件：
  - `agent-service/src/main/java/com/yuxi/agentservice/tools/DatabaseTool.java`
- 依赖：复用已有 `yuxi-api` 的 `GraphService` / `QueryGraphRequest` / `QueryGraphResponse`

**交付标准（DoD）**
- 代码中已接入 Dubbo `GraphService` 引用并发起真实调用。
- 失败场景具备可观测日志与可读错误返回。
- `agent-service` 模块编译通过。

**验收方式**
- 静态验收：代码检查确认不再返回“under development”占位文案。
- 构建验收：`mvn -pl agent-service -am -DskipTests compile` 通过。

---

### P1—— 图查询语义层（Graph Facade）

**目标**
- 在 graph-service 或 agent-service 引入“语义查询 façade”，支持关键词/阈值/hops 等参数风格，收敛为受控 Cypher。

**建议输出**
- 新增/扩展查询接口（Dubbo + REST）以支持 `keyword + threshold + hops + return_format`。
- 降低 agent 侧直接拼接 Cypher 的复杂度与风险。

---

### P2—— Knowledge→Graph 增量编排

**目标**
- 在文档 parse/index 成功后，异步触发图谱增量构建流程（事件或任务）。

**建议输出**
- 建立 `db_id -> graph_id` 映射关系。
- 失败重试与幂等机制。

---

### P3—— 安全与质量补强

**目标**
- URL 白名单策略、解析链路深度、参数治理与观测完善。

**建议输出**
- URL 抓取白名单与禁用开关对齐。
- 文档解析能力从占位 markdown 向更真实解析策略推进。
- 统一日志字段、错误码、链路追踪。

---

## 本轮实施决策

- 先落地 **P0**（Agent 图工具接线），保证最小可用闭环。
- P1/P2/P3 作为后续迭代，按“可用性优先、风险收敛”推进。

---

## P0 实施结果（2026-03-03）

### 已完成
- `agent-service` `DatabaseTool` 已从占位实现升级为真实 Dubbo 调用：
  - 接入 `com.yuxi.api.graph.GraphService`
  - 通过 `QueryGraphRequest/Response` 发起图查询
  - `queryGraph(...)` 支持：
    - 直接 Cypher（自动识别）
    - 关键词查询（自动生成基础 Cypher）
    - 可选前缀 `graph_id=<id>; ...`
  - `findEntity(...)` 支持实体名检索（基于默认 graph id）
- 新增配置：`agent.graph.default-id`（环境变量 `AGENT_GRAPH_DEFAULT_ID`）

### 构建验证
- 命令：`mvn -pl agent-service -am -DskipTests compile`
- 结果：`BUILD SUCCESS`

### 备注
- 当前 P0 目标是先打通调用链；自然语言到高质量 Cypher 的语义转换将在 P1 继续增强。

---

## P1 实施结果（2026-03-03）

### 已完成
- 新增 Graph Dubbo 语义查询契约（yuxi-api）：
  - `SemanticQueryRequest`
  - `SemanticQueryResponse`
  - `GraphService.semanticQuery(...)`
- graph-service 已实现语义查询 façade：
  - Dubbo：`GraphDubboServiceImpl.semanticQuery(...)`
  - Service：`GraphService.semanticQuery(graphId, keyword, threshold, hops, maxNodes)`
  - REST：`POST /api/graph/{graphId}/query/semantic`
- agent-service 已切换调用路径：
  - `DatabaseTool.queryGraph(...)` 对非 Cypher 输入优先走 `semanticQuery(...)`
  - `DatabaseTool.findEntity(...)` 走语义查询 façade（不再走本地占位逻辑）

### 构建验证
- 命令：`mvn -pl graph-service,agent-service -am -DskipTests compile`
- 结果：`BUILD SUCCESS`

### 当前状态
- P0 + P1 均已落地，Agent → Graph 的“可调用闭环”已完成。
- 后续可进入 P2（Knowledge→Graph 增量编排）。

---

## P2 实施结果（2026-03-03）

### 已完成
- 在 `knowledge-service` 新增异步图谱增量编排服务：
  - `KnowledgeGraphOrchestrationService`
  - 在文档 `index` 成功后触发异步增量同步
- 建立并持久化 `db_id -> graph_id` 映射：
  - 存储在 `knowledge_bases.additional_params.graph_id`
  - 首次无映射时自动创建图并回写映射
- 增加失败重试机制：
  - 可配置重试次数与间隔
  - 失败场景下记录告警/错误日志
- 幂等保障：
  - 同步写入使用 `MERGE` 语义，重复触发不会重复创建主节点关系

### 关键改动
- `knowledge-service/src/main/java/com/yuxi/knowledgeservice/service/KnowledgeGraphOrchestrationService.java`
- `knowledge-service/src/main/java/com/yuxi/knowledgeservice/service/DocumentFileService.java`
- `knowledge-service/src/main/java/com/yuxi/knowledgeservice/service/KnowledgeBaseService.java`
- `knowledge-service/src/main/java/com/yuxi/knowledgeservice/KnowledgeServiceApplication.java`
- `knowledge-service/src/main/resources/application.yml`
- `knowledge-service/src/main/resources/application-dev.yml`

### 构建验证
- 命令：`mvn -pl knowledge-service -am -DskipTests compile`
- 结果：`BUILD SUCCESS`

### 可配置项
- `KNOWLEDGE_GRAPH_SYNC_ENABLED`（默认 `true`）
- `KNOWLEDGE_GRAPH_MAX_RETRIES`（默认 `3`）
- `KNOWLEDGE_GRAPH_RETRY_DELAY_MS`（默认 `1000`）

### 端到端冒烟（2026-03-03，本地）
- 已验证通过：
  - 上传并索引成功（`INDEX_OK=True`）
  - `additional_params.graph_id` 已自动写入（示例：`5ce47992aaf74aa7bf878b0701485d2e`）
  - 临时资源清理成功（测试库删除）
- 当前阻塞：
  - `graph-service` 查询类接口返回 `500`（`/api/graph/{graphId}/query`、`/stats`）
  - 推断为本地图存储基础设施不可用或连接异常（典型为 Neo4j 侧）
- 结论：
  - P2 的“编排触发与映射写回”链路已验证可用
  - “图节点可查询验证”依赖图存储运行环境，待 Neo4j/graph-service 环境恢复后复测

---

## P2 复测结果（2026-03-03，Neo4j 密码修正后）

### 复测结论
- 本次复测已完成“索引触发 → graph_id 回写 → 图查询接口可用”闭环验证。

### 复测过程与结果
- 使用本地独立模式启动 `graph-service` 与 `knowledge-service`（关闭 nacos config/discovery）。
- 文档上传与索引（兼容接口）成功：
  - `DB_ID=ff8c78b25d2946f1b177c9bc560def10`
  - `FILE_ID=2a2da8210d824114817d526f40c09530`
  - `INDEX_OK=True`
- 自动映射写回成功：
  - `GRAPH_ID=e1d0fc2f871c4cc8b0c798de04ac5d04`
- 图查询验证成功：
  - `POST /api/graph/{graphId}/query/semantic` 返回成功（`GRAPH_SEMANTIC_OK=YES`）
  - `GET /api/graph/{graphId}/stats` 返回成功（`GRAPH_STATS_OK=YES`）
- 清理结果：临时文件/临时知识库删除成功。

### 复测说明
- `POST /api/knowledge/files/process` 在当前本地环境下依赖 `TaskService` provider；未启动 task-service 时会返回 provider 不可用错误。
- 本次复测使用 `POST /api/knowledge/databases/{dbId}/documents/index`（兼容路径）完成本地索引验证，覆盖了 P2 关注的编排触发与图查询可用性。
