# Agent Service - Implementation Status

## Overview

Agent Service is the core AI orchestration service implementing LangGraph4j + LangChain4j + Spring AI architecture.

**Status**: ✅ **基础架构已实现** (Foundation Complete)

## Agent Split Skeleton v2 (2026-03-06)

已完成“BaseAgent + 各 agent 独立 graph/context”骨架改造：

- `ChatbotAgent` / `DeepAgent` / `ReporterAgent` 均收敛为入口薄层（元数据 + 委托）
- 新增共享执行抽象：`service/graph/BaseAgentGraphOrchestrator`
- 新增独立 orchestrator：
    - `service/chatbot/ChatbotGraphOrchestrator`
    - `service/deep/DeepGraphOrchestrator`
    - `service/reporter/ReporterGraphOrchestrator`
- 新增/补齐独立 context 配置：
    - `agent.chatbot.*`
    - `agent.deep.*`
    - `agent.reporter.*`
- 已下沉共享运行能力组件：
    - `service/runtime/AgentToolRuntime`（tool discovery + dispatch）
    - `service/runtime/AgentInterruptRuntime`（interrupt 状态管理）
- 已下沉 graph 节点处理器：
    - `service/runtime/node/PrepareNodeHandler`
    - `service/runtime/node/AgentNodeHandler`
    - `service/runtime/node/ToolNodeHandler`
- 已下沉 streaming 回合协调器：
    - `service/runtime/stream/StreamingRoundCoordinator`
- 已下沉 interrupt resume 决策：
    - `service/runtime/AgentInterruptRuntime.prepareResume(...)`
- 已下沉执行态初始化：
    - `service/runtime/ExecutionStateInitializer`
- 已下沉外层执行生命周期：
    - `service/runtime/OrchestrationExecutionFacade`
- 已下沉 Graph 组装逻辑：
    - `service/runtime/graph/GraphAssemblyFactory`
- 已完成功能对齐增强：
    - stream/sync 参数透传一致（`systemPrompt/enabledTools/enabledMcps`）
    - Deep 子代理命中路径补齐 deep runtime metadata
    - Reporter 同步路径补齐 markdown 报表归一化与 chart 降级 metadata
    - Reporter streaming `done` 事件补齐报表 metadata（与 sync 共用组装逻辑）
    - streaming 初始化支持 agent 专属 metadata 注入（Deep/Reporter 与 sync 一致）
    - 新增 SQL 报表工具约束（只读校验、timeout、maxRows）并设为 Reporter 默认 SQL 工具
    - SQL 约束配置统一至 `agent.reporter.sql.*`（`ReporterContextProperties`）
    - 新增 Deep/Reporter orchestrator 单测（含 Reporter 报表语义行为断言）

> 说明：当前 `AgentOrchestratorService` 作为共享 runtime engine 保留，后续将继续按节点能力下沉拆分。

## Step10 Integration Testing & Validation (2026-03-06)

- ✅ `integration-tests` 编译错误已修复（补全缺失 imports，保持测试逻辑不变）
- ✅ 新增端到端测试：`AgentWorkflowIT`（多智能体路由、SubAgent、动态工具、流式、HITL、中间件、上下文窗口）
- ✅ 新增回归测试：`RAGAccuracyIT`（语义相似度阈值、时延预算、回归脚本存在性）
- ✅ 新增 MCP 测试：`McpIntegrationIT`（工具发现、执行、协议消息往返）

### Validation Commands

```bash
mvn -pl integration-tests -am test-compile -DskipTests
mvn -pl integration-tests verify
powershell -ExecutionPolicy Bypass -File .\scripts\run-knowledge-semantic-regression.ps1 -EnvFile .env
```

> 说明：`RAGAccuracyIT` 通过环境变量 `RUN_RAG_ACCURACY=true` 控制执行，默认不阻塞常规 `verify`。

**Based on**: [agent-service-rebuild-plan.md](../../../docs/vibe/agent-service-rebuild-plan.md)

---

## Implementation Progress

### ✅ Week 7: LangGraph4j StateGraph 构建 (COMPLETED)

#### Day 1-2: 项目初始化 + 核心 StateGraph
- [x] AgentServiceApplication.java - Spring Boot 主类
- [x] application.yml - 完整配置（Nacos, Dubbo, Redis, Milvus, LLM）
- [x] ChatbotState.java - LangGraph 状态定义
- [x] AgentDubboServiceImpl.java - Dubbo 服务实现（实现所有 AgentService 接口方法）
- [x] AgentOrchestratorService.java - StateGraph 编排服务
- [ ] **TODO**: 完整的 LangGraph4j StateGraph 实现（目前为占位符）

#### Day 3-4: LangChain4j 工具集成
- [x] KnowledgeTool.java - 知识库搜索工具
- [x] WebSearchTool.java - 网页搜索工具
- [x] CalculatorTool.java - 计算器工具
- [x] DatabaseTool.java - 数据库查询工具
- [x] ToolRegistry.java - 工具注册和管理
- [ ] **TODO**: LangChain4j @Tool 注解集成
- [ ] **TODO**: 多模型配置（OpenAI/DeepSeek/Qwen）实现
- [ ] **TODO**: 流式响应完整实现

#### Day 5: Checkpointer 实现
- [x] RedisCheckpointer.java - Redis 状态持久化
- [x] RedisConfig.java - Redis 配置

---

### 🚧 Week 8: Spring AI 基础设施集成 (IN PROGRESS)

#### Day 1-2: RAG 实现
- [x] RAGService.java - RAG 服务基础结构
- [ ] **TODO**: Spring AI VectorStore + Milvus 集成
- [ ] **TODO**: ContentRetriever 实现
- [ ] **TODO**: 知识库上下文注入

#### Day 3-4: MCP 集成
- [ ] **TODO**: Spring AI MCP Client 配置
- [ ] **TODO**: MCP Schema 转换器
- [ ] **TODO**: MCP 工具动态加载

#### Day 5: 运行时配置
- [x] AgentConfigProperties.java - 配置属性绑定
- [ ] **TODO**: 动态模型切换
- [ ] **TODO**: 工具启用/禁用
- [ ] **TODO**: 配置热更新

---

### 📋 Week 8-9: SubAgents 和集成测试 (PLANNED)

#### Day 1-2: SubAgent StateGraph
- [x] ResearchSubAgent.java - 基础结构（Planning → Research → Critique）
- [x] EvaluateSubAgent.java - 基础结构（Analyze → Score → Report）
- [ ] **TODO**: 完整 LangGraph4j StateGraph 实现
- [ ] **TODO**: 主图路由逻辑

#### Day 3: SubAgent 编排和优化
- [ ] **TODO**: 路由决策逻辑
- [ ] **TODO**: 并行执行优化

#### Day 4-5: 集成测试和文档
- [ ] **TODO**: 端到端测试
- [ ] **TODO**: 性能测试
- [ ] **TODO**: 兼容性测试

---

## Architecture Components

### Core Classes

```
src/main/java/com/yuxi/agentservice/
├── AgentServiceApplication.java        ✅ Spring Boot 主类
├── checkpoint/
│   └── RedisCheckpointer.java          ✅ Redis 状态持久化
├── config/
│   ├── RedisConfig.java                ✅ Redis 配置
│   └── AgentConfigProperties.java      ✅ 配置属性
├── controller/
│   └── AgentController.java            ✅ REST API 控制器
├── dubbo/
│   └── AgentDubboServiceImpl.java      ✅ Dubbo 服务实现
├── registry/
│   └── ToolRegistry.java               ✅ 工具注册管理
├── service/
│   ├── AgentOrchestratorService.java   ✅ 编排服务（需要完善）
│   ├── LLMService.java                 ✅ LLM 服务（需要完善）
│   └── RAGService.java                 ✅ RAG 服务（需要完善）
├── state/
│   └── ChatbotState.java               ✅ 状态定义
├── subagent/
│   ├── ResearchSubAgent.java           ✅ 研究子智能体
│   └── EvaluateSubAgent.java           ✅ 评估子智能体
└── tools/
    ├── KnowledgeTool.java              ✅ 知识库工具
    ├── WebSearchTool.java              ✅ 网页搜索工具
    ├── CalculatorTool.java             ✅ 计算器工具
    └── DatabaseTool.java               ✅ 数据库工具
```

---

## Next Steps

### Priority 1: 完善 LangGraph4j 集成
1. 实现完整的 StateGraph workflow（prepareNode → agentNode → toolNode）
2. 添加条件路由和边
3. 集成 Checkpoint 到 StateGraph

### Priority 2: 完善 LangChain4j 集成
1. 配置多个 LLM 提供商（OpenAI, DeepSeek, Qwen）
2. 实现工具的 @Tool 注解
3. 实现真正的流式响应（WebFlux + SSE）

### Priority 3: Spring AI 集成
1. 集成 Spring AI VectorStore (Milvus)
2. 实现 RAG 检索器
3. 添加 MCP 客户端支持（等待 Spring AI 1.0.0 发布）

### Priority 4: 测试和优化
1. 编写单元测试
2. 编写集成测试
3. 性能测试和优化

---

## Known Issues

1. **编译依赖**: LangGraph4j 1.8.1 可能存在依赖冲突，需要验证
2. **MCP Client**: Spring AI MCP Client 尚未发布，需要等待或自行实现
3. **流式响应**: 当前为占位符实现，需要完善 WebFlux 流式处理
4. **工具调用**: 需要实现 LangChain4j 的工具调用机制

---

## Notes

- 所有核心类已创建，但很多方法是占位符实现（标记为 TODO）
- 遵循了 agent-service-rebuild-plan.md 的架构设计
- 代码结构符合其他服务的规范（参考 auth-service, user-service）
- 保留了扩展性，便于后续添加 LangGraph4j、LangChain4j 实现

---

**Last Updated**: 2026-02-12
