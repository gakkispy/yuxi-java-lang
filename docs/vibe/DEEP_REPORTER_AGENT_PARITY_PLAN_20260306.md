# Deep + Reporter Agent Parity Plan (2026-03-06)

> 本文档已升级为“实施版蓝图”（Execution Blueprint）。
> 目标是：团队可直接按任务清单开工，不再需要二次拆解。

## 0. Latest Implementation Delta (2026-03-06)

本次已按“先拆骨架再增强行为”的策略完成第二版骨架重构（v2）：

- 已新增共享执行抽象：`BaseAgentGraphOrchestrator`
   - 统一承接 checkpoint/tool dispatch/interrupt/runtime metadata 的公共执行入口
   - 各 agent orchestrator 仅覆盖自身 context 与 metadata 扩展
- 已实现 3 个独立 orchestrator（入口隔离）：
   - `ChatbotGraphOrchestrator`
   - `DeepGraphOrchestrator`
   - `ReporterGraphOrchestrator`
- 已实现 3 个 agent 入口薄层（metadata + delegate）：
   - `ChatbotAgent`
   - `DeepAgent`
   - `ReporterAgent`
- 已补齐 3 个 context 配置命名空间：
   - `agent.chatbot.*`
   - `agent.deep.*`
   - `agent.reporter.*`
- 已从 `AgentOrchestratorService` 下沉共享能力组件：
   - `service/runtime/AgentToolRuntime`（tool discovery + dispatch）
   - `service/runtime/AgentInterruptRuntime`（pending interrupt state lifecycle）
- 已从 `AgentOrchestratorService` 下沉 graph 节点处理器：
   - `service/runtime/node/PrepareNodeHandler`
   - `service/runtime/node/AgentNodeHandler`
   - `service/runtime/node/ToolNodeHandler`
- 已从 `AgentOrchestratorService` 下沉 streaming 回合协调器：
   - `service/runtime/stream/StreamingRoundCoordinator`
   - 职责：LLM token streaming + tool-call event 发射 + 多轮 tool 执行 + interrupt 分支收敛
- 已把 interrupt 的 resume 决策链路下沉：
   - `AgentInterruptRuntime.prepareResume(...)`
   - 编排器只负责将 `ResumeDirective` 映射为 SSE 响应或继续执行
   - 批准路径在续跑前会先持久化“已清除 pending interrupt”的 state，避免旧 checkpoint 残留
- 已把执行态初始化与 runtime metadata 注入下沉：
   - `service/runtime/ExecutionStateInitializer`
   - 职责：load/create state、provider/model/systemPrompt 注入、attachments 初始化、completion 指标写回
- 已新增执行生命周期门面：
   - `service/runtime/OrchestrationExecutionFacade`
   - 职责：sync/stream 的外层执行模板（计时、checkpoint 保存、done/error SSE payload 组装）
   - `AgentOrchestratorService` 改为委托 facade，进一步弱化“流程外壳”样板代码
- 已下沉 StateGraph 组装逻辑：
   - `service/runtime/graph/GraphAssemblyFactory`
   - 职责：统一编排 prepare/agent/tools 节点和条件边，`AgentOrchestratorService` 仅在 `initGraph` 调用
- 已完成一轮功能对齐（非结构性）：
   - stream 路径与 sync 路径统一透传 `systemPrompt/enabledTools/enabledMcps`
   - `DeepAgent` 子代理命中路径补齐 deep runtime 元数据（`deep_graph_enabled` 等）
   - 新增 Deep/Reporter orchestrator 单测覆盖策略透传与 MCP 合并
   - Reporter 同步执行补齐最小语义闭环：最终 `AiMessage` 归一为 markdown 报表，并输出
     `report_sql_count/report_chart_count/report_sources/report_chart_degraded/report_markdown`
     等 metadata
   - stream `done` 事件补齐 Reporter 报表 metadata（与 sync 同源组装逻辑）
    - stream 初始化阶段支持注入 agent 专属 metadata，Deep/Reporter 已与 sync 路径保持一致
   - Java 端新增 SQL 工具硬约束能力（只读 SQL 校验 + 超时 + 行数限制 + Reporter 默认 SQL 工具集）
   - SQL 约束参数已收口到 `agent.reporter.sql.*`（timeout/maxRows）并由 `ReporterContextProperties` 统一承载
  
当前 `AgentOrchestratorService` 已进一步收敛为“流程编排 + streaming 协调”，
节点业务逻辑由可复用组件承接。

> 说明：`AgentOrchestratorService` 当前已被收敛为“共享 runtime engine（legacy core）”，
> 下一阶段将继续把其内部节点实现按能力拆分为可复用组件，逐步降低单体复杂度。

## 1. Goal

在 Java `agent-service` 中补齐：

1. `DeepAgent` 独立编排图（不再仅复用通用 `AgentOrchestratorService`）
2. `DeepContext` 配置类（对齐 Python `context.py` 的系统提示词与 `subagents_model`）
3. `ReporterAgent` 独立逻辑（SQL 报表 + Chart MCP 能力）
4. 与 Python 行为“接近等价”，满足网关入口调用与可观测性要求

### 1.1 North Star

- 架构目标：`AgentOrchestratorService` 从“单体编排”演进为“共享能力层”，各 agent 持有独立 orchestrator。
- 运行目标：`chatbot` / `deep_agent` / `reporter` 通过统一入口（网关）调用，但执行图互相隔离。
- 配置目标：每个 agent 具备独立 context 配置命名空间（可观测、可覆盖、可回滚）。

---

## 2. Current Baseline (Gap Summary)

### 2.1 Deep Agent

- Python DeepAgent：`create_agent(...)` + 专属 middleware 栈 + `DeepContext` + sub-agent model 独立配置
- Java DeepAgent：
  - 顶层 agent 已注册
  - 存在 subagent 路由（research/evaluate）
   - 已有独立 `DeepGraphOrchestrator` 骨架（仍复用 shared runtime engine 执行内核）
   - 已有 `DeepContextProperties` 配置模型

### 2.2 Reporter Agent

- Python Reporter：`SqlReporterAgent` + `ReporterContext` + MySQL tools + Chart MCP
- Java Reporter：已具备 `ReporterAgent + ReporterGraphOrchestrator + ReporterContextProperties` 骨架，
   已完成第一批对齐（最终 markdown 报表 + chart 不可用降级 metadata），
   下一阶段继续细化 SQL/Chart 专属执行节点。

---

## 3. Target Architecture

## 3.0 Chatbot Agent (Java)

- `ChatbotAgent` 仅负责入口与元数据
- `ChatbotGraphOrchestrator` 负责默认会话 graph 委托
- `ChatbotContextProperties` 负责 chatbot 专属 context 配置

## 3.1 Deep Agent (Java)

- `DeepAgent` 仅负责：
  - 接收请求
  - 组装 `DeepRuntimeConfig`
  - 委托 `DeepGraphOrchestrator`
- `DeepGraphOrchestrator` 负责独立图：
  - `deep_prepare` → `deep_plan` → `deep_execute` → `deep_review` → (`deep_tools`?) → `END`
  - 支持中断恢复（与现有 interrupt 机制兼容）
- `DeepContextProperties`：
  - `systemPrompt`
  - `subagentsModel`
  - `summaryTriggerTokens`
  - `summaryRetentionRatio`
  - `defaultSubAgents`

### 3.1.1 Deep Agent Contract (Java)

- 输入契约：`AgentExecutionRequest`
   - 必填：`sessionId`, `userId`, `message`
   - 可选：`knowledgeBaseIds`, `provider`, `model`, `systemPrompt`, `enabledTools`, `enabledMcps`, `metadata`
- 输出契约：`ChatbotState`
   - 必含：`messages`, `metadata`, `completed`
   - Deep扩展：`metadata.sub_agent_type`, `metadata.sub_agent_output`
- 行为契约：
   - 命中子代理路由时：走 deep graph 的子流程节点，不回退通用 graph。
   - 未命中子代理路由时：仍在 deep graph 内执行默认路径。

## 3.2 Reporter Agent (Java)

- 新增 `ReporterAgent`（实现 `IAgent`）
- 新增 `ReporterGraphOrchestrator`：
  - `report_prepare` → `sql_plan` → `sql_execute` → `chart_render` → `report_finalize`
- 新增 `ReporterContextProperties`：
  - `systemPrompt`
  - `defaultMcps`（默认含 chart server）
  - `allowSqlTools`
  - `reportLanguagePolicy`
- 依赖：
  - DB 查询工具（复用 `DatabaseTool` 或新增 `SqlReportTool`）
  - MCP chart tool（经 `McpGatewayClient` + dynamic tool adapter）

### 3.2.1 Reporter Agent Contract (Java)

- 输入契约：`AgentExecutionRequest`
   - 建议 metadata：`reportTheme`, `timeRange`, `metrics`, `dimensions`, `chartTypes`
- 输出契约：`ChatbotState`
   - 最终 `AiMessage` 为 markdown 报表
   - metadata 附加：`report_sql_count`, `report_chart_count`, `report_sources`
- 行为契约：
   - chart MCP 不可用时自动降级（纯文本报表 + 降级说明）
   - SQL 工具只读执行，强制行数与超时限制

---

## 3.3 Shared Base Layer (New)

为了对齐 Python `BaseAgent` 思路，新增 Java 共享能力层（抽象类或组合式基类）：

- `BaseGraphAgent`（建议路径：`agent-service/.../agent/base/BaseGraphAgent.java`）
   - 统一封装：
      - agent 元数据构建（info/capabilities）
- `BaseAgentGraphOrchestrator`（路径：`agent-service/.../service/graph/BaseAgentGraphOrchestrator.java`）
   - 统一封装：
      - sync/stream 执行主流程
      - runtime metadata 初始化
      - common merge helper（prompt/tools/mcps）
   - 下沉机制：各 agent orchestrator 仅覆盖 `resolve*` 与 `enrichMetadata`

> 约束：先不对外改 Dubbo API；在内部抽象层完成解耦。

---

## 4. Scope & Deliverables

## 4.1 Code Deliverables

1. Deep 独立编排
   - `agent-service/.../agent/DeepAgent.java`（重构调用入口）
   - `agent-service/.../service/deep/DeepGraphOrchestrator.java`（新建）
   - `agent-service/.../config/DeepContextProperties.java`（新建）
   - `agent-service/.../service/deep/DeepStateFactory.java`（新建，可选）

2. Reporter 新增
   - `agent-service/.../agent/ReporterAgent.java`（新建）
   - `agent-service/.../service/reporter/ReporterGraphOrchestrator.java`（新建）
   - `agent-service/.../config/ReporterContextProperties.java`（新建）
   - `agent-service/.../tools/SqlReportTool.java`（若 `DatabaseTool` 不足则新建）

3. Registry + Dubbo
   - `AgentRegistry` 自动发现新增 agent
   - `AgentDubboServiceImpl`：`listAgents` 能返回 reporter；`executeAgent` 可按 `agentId=reporter` 路由

4. 配置
   - `agent-service/src/main/resources/application.yml` 增加 deep/reporter context 配置段
   - `application-local.yml`/测试配置同步补齐

### 4.4 Mandatory File Backlog (Execution Order)

1. 共享层
   - `agent-service/src/main/java/com/yuxi/agentservice/agent/base/BaseGraphAgent.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/service/graph/BaseAgentGraphOrchestrator.java` (new)

2. Chatbot
   - `agent-service/src/main/java/com/yuxi/agentservice/config/ChatbotContextProperties.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/service/chatbot/ChatbotGraphOrchestrator.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/agent/ChatbotAgent.java` (refactor)

3. Deep
   - `agent-service/src/main/java/com/yuxi/agentservice/config/DeepContextProperties.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/service/deep/DeepGraphOrchestrator.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/agent/DeepAgent.java` (refactor)

4. Reporter
   - `agent-service/src/main/java/com/yuxi/agentservice/config/ReporterContextProperties.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/service/reporter/ReporterGraphOrchestrator.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/agent/ReporterAgent.java` (new)
   - `agent-service/src/main/java/com/yuxi/agentservice/tools/SqlReportTool.java` (new/optional)

5. 接入层
   - `agent-service/src/main/java/com/yuxi/agentservice/registry/AgentRegistry.java` (verify discoverability)
   - `agent-service/src/main/java/com/yuxi/agentservice/dubbo/AgentDubboServiceImpl.java` (route + list)

6. 配置与文档
   - `agent-service/src/main/resources/application.yml` (update)
   - `agent-service/README.md` (update)
   - `docs/vibe/DEEP_AGENT_GRAPH_IMPLEMENTATION_20260306.md` (new)
   - `docs/vibe/REPORTER_AGENT_IMPLEMENTATION_20260306.md` (new)

## 4.2 Test Deliverables

1. `DeepAgentGraphIT`
   - graph 路由、subagent 模型独立配置、生效优先级验证
2. `ReporterAgentIT`
   - SQL 报表生成、chart MCP 调用、最终 markdown 报告结构
3. `AgentRegistryIT`
   - `chatbot/deep_agent/reporter` 均可发现
4. 网关链路验收（通过 gateway，不直连业务服务）

## 4.3 Documentation Deliverables

- 更新 `agent-service/README.md`
- 新增实现记录：
  - `docs/vibe/DEEP_AGENT_GRAPH_IMPLEMENTATION_20260306.md`
  - `docs/vibe/REPORTER_AGENT_IMPLEMENTATION_20260306.md`

---

## 5. Execution Plan (Phased)

## Phase A: Design Freeze (0.5 day)

- 明确 Deep graph 节点与迁移边界
- 明确 Reporter 最小闭环（SQL + Chart + markdown 输出）
- 冻结配置结构（DeepContextProperties / ReporterContextProperties）

**Exit Criteria**
- API 契约与配置 schema 评审通过

**Deliverables**
- Deep/Reporter context YAML schema 定稿
- 节点命名与状态字段白名单定稿
- 共享层抽象（BaseGraphAgent）接口定稿

## Phase B: Deep Agent Independent Graph (1.5 days)

- 实现 `DeepGraphOrchestrator`
- 把 `DeepAgent` 从“通用 orchestrator fallback”切换为“优先走 deep graph”
- 对齐 middleware 执行顺序（filesystem/runtime/attachments/todo/subagent/summary）
- 引入 `subagentsModel` 独立配置并在 sub-agent 执行时透传

**Exit Criteria**
- deep_agent 调用不依赖通用 graph
- sub-agent model 可单独配置并在日志中可观测

**Implementation Checklist**
- [x] 新增 `DeepContextProperties`
- [x] 新增 `DeepGraphOrchestrator`
- [x] `DeepAgent` 重构为仅做入口/委托
- [ ] 补齐 Deep graph 节点 telemetry（节点耗时、命中路径）
- [ ] 补齐中断恢复路径验证

## Phase C: Reporter Agent Implementation (1.5 days)

- 新增 `ReporterAgent` + `ReporterGraphOrchestrator`
- 接入 SQL 工具与 chart MCP 工具发现/执行
- 输出结构化 markdown 报告（含图表嵌入语法）

**Exit Criteria**
- `agentId=reporter` 可端到端生成报表
- 无 chart MCP 时可降级返回文本报告并给出提示

**Implementation Checklist**
- [x] 新增 `ReporterContextProperties`
- [x] 新增 `ReporterGraphOrchestrator`
- [x] 新增 `ReporterAgent`
- [x] SQL 只读防护（denylist + row limit + timeout）
- [ ] chart MCP 降级策略与错误码定义

## Phase D: Integration & Validation (1 day)

- 扩展集成测试与网关验收
- 验证 `listAgents` 返回 3 个 Java agents
- 回归 `chatbot` 与 `deep_agent` 既有链路

**Exit Criteria**
- `integration-tests` 编译通过
- 关键 IT 用例通过
- 无新增 critical 回归

**Implementation Checklist**
- [x] `DeepAgentGraphIT`
- [x] `ReporterAgentIT`
- [x] `AgentRegistryIT`
- [ ] 网关路径 smoke（非直连）

## Phase E: Docs & Rollout (0.5 day)

- 更新 README 与实施文档
- 输出上线 checklist（配置、监控、回滚）

**Exit Criteria**
- 文档齐全，可按 runbook 执行

**Implementation Checklist**
- [x] README 更新
- [x] 2份实施记录文档
- [ ] 发布回滚说明

---

## 6. Risk & Mitigation

1. **Risk**: Deep graph 与通用 graph 行为分叉导致维护成本高
   - **Mitigation**: 抽取共用节点能力（RAG/tool exec/interrupt）为可复用组件

2. **Risk**: Reporter SQL 工具安全风险（大查询/危险语句）
   - **Mitigation**: 增加 SQL allowlist/只读限制/行数上限/超时

3. **Risk**: Chart MCP 不可用导致 reporter 失败
   - **Mitigation**: 降级文本报告 + 明确错误提示 + 指标告警

4. **Risk**: 上下文膨胀导致 token 超限
   - **Mitigation**: 在 Deep graph 中强制 summary offload 与 token budget

---

## 7. Acceptance Criteria

1. `deep_agent` 使用独立 graph 执行，不依赖通用 graph fallback
2. `DeepContext` 配置项可热读/可观测（至少在日志中打印生效值）
3. `reporter` agent 可被 registry 发现并可执行
4. Reporter 能完成：SQL 检索 → 图表工具调用 → markdown 报告输出
5. 通过网关的集成验收用例通过

### 7.1 Definition of Done (DoD)

- 编译：`agent-service` 与 `integration-tests` `test-compile` 均通过
- 功能：3个 agent 均可通过 `listAgents` 被发现并可执行
- 行为：Deep 不再复用通用 graph；Reporter 具备独立图与降级策略
- 可观测：日志中可看到 agent context 生效值（脱敏）与关键节点耗时
- 文档：README 与 implementation docs 更新完成

### 7.2 DoD Verification Snapshot (2026-03-06)

- [x] `agent-service` `test-compile` 通过（`mvn -pl agent-service -am test-compile -DskipTests`）
- [x] `integration-tests` `test-compile` 通过（`mvn -pl integration-tests -am test-compile -DskipTests`）
- [x] 实施文档已补齐：
   - `docs/vibe/DEEP_AGENT_GRAPH_IMPLEMENTATION_20260306.md`
   - `docs/vibe/REPORTER_AGENT_IMPLEMENTATION_20260306.md`
- [ ] 网关路径 smoke（非直连）执行记录
- [ ] 发布回滚说明落档

### 7.3 Direct Endpoint Smoke Evidence (2026-03-06)

验证路径：`POST /api/chat/agent/{agentId}`（先 `POST /api/chat/thread` 创建会话，再携带 `config.thread_id` 发起对话）。

- `chatbot`
   - thread: `bbd2d42e40dd435a8e6c735b8989b9eb`
   - 结果：收到 `event:message`（`content: "OK"`）与 `event:complete`
- `deep_agent`
   - thread: `0b32ef9097554216a5ab55f1b2164ba5`
   - 结果：收到多段 token 流（含 `deep_agent ok`）与 `event:complete`
- `reporter`
   - thread: `6251e17b5d624b4e9aaf3d9e62a9bcce`
   - 结果：收到消息流与 `event:complete`

说明：该路径为直连 chat-service 的 agent 入口 smoke，不经过网关链路。

### 7.4 Realistic Prompt Validation (Tool-aware)

本轮使用更真实问题进行验证，并检查 SSE 事件中是否出现 `tool_call`：

- `chatbot`（算术问题）
   - thread: `76a16f7540074a689875237ff4f0f370`
   - 证据：`tmp-real-chatbot-sse.txt` 中出现 `event:tool_call`
      - tool: `calculateOperation`
      - phase: `start` / `end`
   - 同时出现 `event:complete`
- `deep_agent`（趋势研究问题）
   - thread: `198c0e1bd6574d7cb147ba6b4bb3146f`
   - 证据：`tmp-real-deep_agent-sse.txt` 中出现 `event:tool_call`
      - tool: `searchWeb`
      - phase: `start` / `end`
   - 同时出现 `event:complete`
- `reporter`（结构化周报，不依赖外部数据库）
   - thread: `d3fe433081c84e92b53b1b989255858d`
   - 证据：`tmp-real-reporter-sse.txt` 中产出大段结构化 markdown 文本并出现 `event:complete`
   - 本轮未观察到 `tool_call` 事件（符合“无需外部数据库”约束）

补充：直连 `/api/chat/agent/{agentId}` 链路要求会话先创建；未创建会话会返回 `Session not found`。

### 7.5 Nacos Fix + Three-Agent Smoke (2026-03-08)

本轮对“`/api/chat/agent/{agentId}` 返回 500/503”进行了根因定位与修复，并完成重新冒烟。

- 根因
   - chat-service 作为 Dubbo consumer 未显式匹配 provider 的 `group/version`。
   - agent-service provider 注册为：`group=yuxi-know`、`version=1.0.0`。
   - 现象：chat-service 日志报 `No provider available ... com.yuxi.api.agent.AgentService`。

- 修复
   - 文件：`chat-service/src/main/resources/application.yml`
   - 新增：`dubbo.consumer` 默认配置
      - `group: yuxi-know`
      - `version: 1.0.0`
      - `timeout: 120000`
      - `retries: 0`
      - `check: false`

- 注册与健康校验
   - Nacos 端口：`8848/9848` 监听正常。
   - Nacos 中可见 Dubbo provider：
      - `providers:com.yuxi.api.agent.AgentService:1.0.0:yuxi-know`
      - 实例健康：`ip=172.28.144.1, port=20888, healthy=true`

- 重新冒烟结果（直连 chat-service）
   - `chatbot`
      - `HTTP=200`，SSE 正常，`event:complete=1`
   - `deep_agent`
      - `HTTP=200`，SSE 正常，`event:complete=1`
      - 额外检索用例观测到 `tool_call/searchWeb`
   - `reporter`
      - `HTTP=200`，长流式输出正常，`event:complete=1`，无 `event:error`

结论：Nacos + Dubbo 消费侧匹配问题已修复，`POST /api/chat/agent/{agentId}` 三 agent 冒烟通过。

---

## 8. Suggested Commands

```bash
# compile
mvn -pl agent-service -am test-compile

# focused tests
mvn -pl agent-service -Dtest=DeepAgentGraphIT,ReporterAgentIT,AgentRegistryIT test

# integration checks
mvn -pl integration-tests -am test-compile -DskipTests
mvn -pl integration-tests "-Dtest=AgentWorkflowIT,McpIntegrationIT" test -DfailIfNoTests=false
```

---

## 8.1 First Implementation Batch (Recommended)

第一批落地建议仅做“可运行骨架”，避免一次性大改：

1. `BaseGraphAgent` + `DeepContextProperties` + `ReporterContextProperties`
2. `DeepGraphOrchestrator`（最小节点：prepare→agent→tools）
3. `ReporterAgent` + `ReporterGraphOrchestrator`（最小节点：prepare→sql→finalize）
4. `AgentRegistry`/`Dubbo` 路由接通

完成后先过 `test-compile` 与 `listAgents` 验收，再进入功能增强。

---

## 9. Out of Scope (This Plan)

- Python 行为 100% bit-level 等价
- 新增前端复杂交互
- 非必要的跨服务协议重构

---

## 10. Next Action

按 Phase A 先冻结 Java 侧 Deep/Reporter 的节点契约与配置 schema，再开始编码实现（Phase B/C）。

### 10.1 Immediate Next Step (Actionable)

- 在当前分支按“First Implementation Batch”开工：先提交骨架，再迭代行为对齐，降低回归风险。
