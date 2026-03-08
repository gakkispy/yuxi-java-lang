# Agent Service KBQA & LLM Q&A Enhancement Plan

## Executive Summary

Migrate Python agent capabilities (middleware pattern, multi-agent orchestration, dynamic tool generation) to Java [agent-service](agent-service) using **Spring AI 1.x + LangChain4j 1.11x + LangGraph4j 1.18x**. Current Java foundation has basic LangGraph4j structure but lacks Python's middleware interception, SubAgent composition, per-KB dynamic tools, true LLM streaming, and MCP integration. The plan prioritizes **middleware pattern** (enabling runtime config injection) → **multi-agent registry** → **dynamic tools** → **streaming + context management** over 6-8 weeks.

### Key Decisions

- **Middleware via custom LangGraph4j node wrappers** (not Spring AOP) for state access
- **Agent registry using Spring component scanning** with `@AgentComponent` annotation
- **Per-KB tool instances** replacing single KnowledgeTool
- **LangChain4j streaming → Reactor Flux → SSE** for true token-by-token streaming
- **Context window management** with auto-summarization when token threshold exceeded

### Current State Analysis

#### Python Implementation (Yuxi-Know folder)

**Core Architecture:**
- LangGraph v1 + LangChain + FastAPI
- BaseAgent abstract class with lifecycle management
- Three primary agents: ChatbotAgent, DeepAgent, ReporterAgent
- Rich middleware stack: RuntimeConfigMiddleware, AttachmentMiddleware, SummaryMiddleware, SubAgentMiddleware
- Dynamic tool generation per knowledge base
- RAG integration via LightRAG
- MCP server management for external tools

**Key Python Files:**
- `src/agents/common/base.py` - BaseAgent abstract class (238 lines)
- `src/agents/chatbot/graph.py` - ChatbotAgent implementation (50 lines)
- `src/agents/deep_agent/graph.py` - DeepAgent with SubAgents (200 lines)
- `src/agents/common/tools.py` - Tool definitions (391 lines)
- `src/agents/common/middlewares/runtime_config_middleware.py` - Dynamic config (136 lines)
- `src/services/chat_stream_service.py` - Streaming service (673 lines)
- `server/routers/chat_router.py` - Chat API endpoints (804 lines)

#### Java Current State (yuxi-java-lang)

**Core Architecture:**
- Spring Boot 3.5 + Dubbo 3.2.9 + LangGraph4j 1.8.4 + LangChain4j 1.11.0
- Basic AgentOrchestratorService with StateGraph structure
- Chat-service → Dubbo → agent-service call chain established
- Basic tools: KnowledgeTool, WebSearchTool, CalculatorTool, DatabaseTool
- RedisCheckpointer for state persistence
- RAGService with Milvus integration

**Critical Gaps:**
- ❌ **No middleware pattern** - All dynamic configuration missing
- ❌ **No multi-agent support** - SubAgents are placeholders
- ❌ **Static tool registration** - Cannot generate per-KB tools
- ❌ **No context window management** - Will hit token limits
- ❌ **Incomplete MCP integration** - External tools blocked
- ❌ **Fake streaming** - Chunks complete response instead of token-by-token
- ❌ **No human-in-the-loop** - Interrupt/resume not implemented

**Key Java Files:**
- `agent-service/src/main/java/com/yuxi/agentservice/service/AgentOrchestratorService.java` - Main orchestration (884 lines)
- `agent-service/src/main/java/com/yuxi/agentservice/dubbo/AgentDubboServiceImpl.java` - Dubbo service (649 lines)
- `agent-service/src/main/java/com/yuxi/agentservice/service/RAGService.java` - RAG retrieval (362 lines)
- `agent-service/src/main/java/com/yuxi/agentservice/tools/KnowledgeTool.java` - Knowledge tool (120 lines)
- `chat-service/src/main/java/com/yuxi/chatservice/service/ChatService.java` - Chat service (230 lines)
- `yuxi-api/src/main/java/com/yuxi/api/agent/AgentService.java` - Dubbo interface (88 lines)

---

## Implementation Steps

### Step 1: Implement Middleware Pattern Foundation

**Status:** ✅ Completed (2026-03-05)

**Goal:** Create middleware infrastructure to support Python's dynamic runtime configuration injection pattern.

**Files to Create/Modify:**

1. **Create** `agent-service/src/main/java/com/yuxi/agentservice/middleware/AgentMiddleware.java`
   - Base middleware interface
   - Methods: `beforeModelCall(ChatbotState)`, `afterModelCall(ChatbotState, String response)`, `wrapNode(Function<ChatbotState, ChatbotState> node)`

2. **Create** `agent-service/src/main/java/com/yuxi/agentservice/middleware/MiddlewareChain.java`
   - Composable middleware execution chain
   - Methods: `add(AgentMiddleware)`, `execute(ChatbotState)`, `wrap(Function<ChatbotState, ChatbotState>)`

3. **Create** `agent-service/src/main/java/com/yuxi/agentservice/middleware/RuntimeConfigMiddleware.java`
   - Port Python's `runtime_config_middleware.py` logic
   - Features:
     - Model switching based on runtime config
     - Tool filtering by enabled/disabled list
     - System prompt injection
     - Knowledge base tool loading
     - MCP tool integration
   - Reference: [Yuxi-Know/src/agents/common/middlewares/runtime_config_middleware.py](Yuxi-Know/src/agents/common/middlewares/runtime_config_middleware.py)

4. **Modify** `agent-service/src/main/java/com/yuxi/agentservice/service/AgentOrchestratorService.java`
   - Wrap `agent` node with middleware chain invocation
   - Pattern: `middlewareChain.wrap(this::agentNode)`
   - Inject `MiddlewareChain` as Spring bean

**Pattern Rationale:**
Use custom node wrappers rather than Spring AOP to maintain access to LangGraph4j `ChatbotState`. LangGraph4j nodes are functional interfaces returning state; Spring AOP proxy would lose direct state access.

**Acceptance Criteria:**
- Middleware chain can intercept all LLM calls
- RuntimeConfigMiddleware can dynamically change model/tools
- System prompt injection works
- Code compiles without errors

---

### Step 2: Build Multi-Agent Registry System

**Status:** ✅ Completed (2026-03-05)

**Goal:** Enable dynamic agent discovery and selection matching Python's agent ecosystem.

**Files to Create/Modify:**

1. **Create** `agent-service/src/main/java/com/yuxi/agentservice/annotation/AgentComponent.java`
   - Annotation for agent registration
   - Fields: `name`, `description`, `capabilities` (String array)

2. **Create** `agent-service/src/main/java/com/yuxi/agentservice/agent/IAgent.java`
   - Interface for all agents
   - Methods:
     - `AgentInfo getInfo()` - Returns metadata (name, description, capabilities)
     - `Flux<String> stream(AgentRequest)` - Streaming execution
     - `AgentResponse execute(AgentRequest)` - Synchronous execution

3. **Create** `agent-service/src/main/java/com/yuxi/agentservice/agent/ChatbotAgent.java`
   - Port [chatbot/graph.py](Yuxi-Know/src/agents/chatbot/graph.py)
   - Implements `IAgent`
   - Annotated with `@AgentComponent(name="chatbot", capabilities={"file_upload"})`
   - Middleware: FilesystemMiddleware, RuntimeConfigMiddleware, ModelRetryMiddleware

4. **Create** `agent-service/src/main/java/com/yuxi/agentservice/agent/DeepAgent.java`
   - Port [deep_agent/graph.py](Yuxi-Know/src/agents/deep_agent/graph.py)
   - Implements `IAgent`
   - Annotated with `@AgentComponent(name="deep_agent", capabilities={"file_upload", "todo", "files"})`
   - Features: TodoList management, SubAgent support
   - Middleware: FilesystemMiddleware, TodoListMiddleware, SubAgentMiddleware, SummaryOffloadMiddleware

5. **Create** `agent-service/src/main/java/com/yuxi/agentservice/registry/AgentRegistry.java`
   - Spring component scanner for `@AgentComponent` beans
   - Methods:
     - `IAgent getAgent(String name)` - Get agent by name
     - `List<AgentInfo> listAgents()` - List all available agents
     - `void registerAgent(IAgent agent)` - Register agent at runtime

6. **Update** `yuxi-api/src/main/java/com/yuxi/api/agent/AgentService.java`
   - Add `AgentInfo` DTO with `capabilities` field
   - Add method: `List<AgentInfo> listAgents()`

7. **Update** `agent-service/src/main/java/com/yuxi/agentservice/dubbo/AgentDubboServiceImpl.java`
   - Implement `listAgents()` using `AgentRegistry`
   - Replace hardcoded agent selection with registry lookup

**Acceptance Criteria:**
- Agent registry discovers ChatbotAgent and DeepAgent on startup
- `listAgents()` returns both agents with correct metadata
- Frontend can select agent by name
- Code compiles without errors

---

### Step 3: Implement SubAgent Orchestration

**Status:** ✅ Completed (2026-03-05)

**Goal:** Port Python's SubAgentMiddleware for composite agent workflows.

**Execution Packages (Recommended Order):**

1. **P3-A: SubAgent contract + state baseline (0.5 day) ✅ Completed (2026-03-05)**
   - Add `SubAgentState` and a minimal sub-agent execution contract (input/output/error/metadata).
   - Keep schema lean first, avoid introducing attachment/todo fields in this step.
   - **DoD:** `SubAgentState` can be serialized and reused across both sub-agents.

2. **P3-B: ResearchSubAgent graph completion (1 day) ✅ Completed (2026-03-05)**
   - Replace placeholders with real nodes: `planning -> research -> critique`.
   - Use existing `LLMService` + existing tool path; no new tool system in Step 3.
   - **DoD:** One end-to-end path returns structured output with `plan/findings/critique`.

3. **P3-C: EvaluateSubAgent graph completion (1 day) ✅ Completed (2026-03-05)**
   - Replace placeholders with real nodes: `analyze -> score -> report`.
   - Score output should be deterministic schema (`overallScore`, `dimensions`, `summary`).
   - **DoD:** End-to-end output can be parsed by `DeepAgent` without string heuristics.

4. **P3-D: SubAgentMiddleware routing (1 day) ✅ Completed (2026-03-05)**
   - Implement task classification and route to `research` / `evaluate` / fallback.
   - Routing source priority: explicit user intent > request metadata > lightweight heuristic.
   - **DoD:** Same input under same metadata always routes to same sub-agent.

5. **P3-E: DeepAgent integration + fallback (0.5 day) ✅ Completed (2026-03-05)**
   - Integrate `SubAgentMiddleware` into `DeepAgent` flow.
   - Fallback to existing `chatbot` path when route confidence is low.
   - **DoD:** DeepAgent can execute with/without sub-agent selection and never hard-fail.

6. **P3-F: Validation and compile gate (0.5 day) ✅ Completed (2026-03-05)**
   - Compile: `mvn clean compile -pl agent-service -am`.
   - Add smoke coverage for 3 routes: research/evaluate/fallback.
   - **DoD:** compile success + smoke cases pass + no TODO placeholders left in subagent classes.

**Implementation Constraints (Step 3 only):**
- Do not couple with Step 4 dynamic tool generation yet.
- Do not change Dubbo external API contracts.
- Do not introduce parallel sub-agent execution in this step.
- Keep checkpoint behavior unchanged (reuse existing `RedisCheckpointer`).

**Step 3 Exit Criteria (Hard Gate):**
- `ResearchSubAgent` and `EvaluateSubAgent` are no longer placeholder implementations.
- `DeepAgent` has active sub-agent routing path.
- Sub-agent execution result is structured and reusable by orchestrator.
- Agent-service compiles and basic route smoke tests pass.

**Files to Create/Modify:**

1. **Create** `agent-service/src/main/java/com/yuxi/agentservice/middleware/SubAgentMiddleware.java`
   - Port [sub_agent_middleware.py](Yuxi-Know/src/agents/common/middlewares/sub_agent_middleware.py)
   - Features:
     - Sub-agent routing based on task type
     - Default middleware chain for sub-agents
     - General purpose agent fallback
   - Pattern: Intercepts tool calls, routes to appropriate sub-agent

2. **Implement** `agent-service/src/main/java/com/yuxi/agentservice/subagent/ResearchSubAgent.java`
   - Complete LangGraph4j StateGraph with nodes:
     - `planning` - Generate research plan using LLM
     - `research` - Execute research steps using tools (web search, KB search)
     - `critique` - Synthesize findings and critique
   - Remove TODO placeholders
   - Reference: Python implementation pattern in [deep_agent/graph.py](Yuxi-Know/src/agents/deep_agent/graph.py)

3. **Implement** `agent-service/src/main/java/com/yuxi/agentservice/subagent/EvaluateSubAgent.java`
   - Complete LangGraph4j StateGraph with nodes:
     - `analyze` - Analyze content using LLM
     - `score` - Generate scores based on criteria
     - `report` - Generate evaluation report
   - Remove TODO placeholders

4. **Update** `agent-service/src/main/java/com/yuxi/agentservice/agent/DeepAgent.java`
   - Integrate SubAgentMiddleware with routing logic
   - Configure sub-agents: ResearchSubAgent, EvaluateSubAgent
   - Add routing decision logic based on user request

5. **Create** `agent-service/src/main/java/com/yuxi/agentservice/state/SubAgentState.java`
   - State definition for sub-agents
   - Fields: `taskType`, `input`, `output`, `metadata`

**Reference:** Python's [deep_agent/graph.py](Yuxi-Know/src/agents/deep_agent/graph.py#L90-L130) for sub-agent composition pattern.

**Acceptance Criteria:**
- ResearchSubAgent executes full planning → research → critique workflow
- EvaluateSubAgent executes full analyze → score → report workflow
- DeepAgent routes to correct sub-agent based on task
- Sub-agents inherit middleware chain from parent
- Code compiles without errors

---

### Step 4: Dynamic Tool Generation for Knowledge Bases

**Status:** ✅ Completed (2026-03-05)

**Goal:** Refactor from single `KnowledgeTool` to per-KB tool instances matching Python's explicit tool naming.

**Files to Create/Modify:**

1. **Create** `agent-service/src/main/java/com/yuxi/agentservice/tools/KnowledgeBaseToolFactory.java`
   - Factory for generating per-KB tool instances
   - Methods:
     - `List<Tool> createToolsForKnowledgeBases(List<Long> kbIds)` - Generate tools
     - `Tool createSearchTool(KnowledgeBase kb)` - Create search tool with name "查询知识库-{db_name}"
     - `Tool createMindmapTool(KnowledgeBase kb)` - Create mindmap tool with name "获取思维导图-{db_name}"
   - Integration: Call `knowledge-service` via Dubbo to get KB metadata

2. **Modify** `agent-service/src/main/java/com/yuxi/agentservice/registry/ToolRegistry.java`
   - Add methods:
     - `void registerDynamicTool(Tool tool)` - Register tool at runtime
     - `void unregisterTool(String toolName)` - Remove tool
     - `void refreshKnowledgeBaseTools(List<Long> kbIds)` - Refresh KB tools
   - Support runtime tool list updates

3. **Create** `agent-service/src/main/java/com/yuxi/agentservice/tools/KnowledgeGraphTool.java`
   - Port Python's `query_knowledge_graph` from [tools.py](Yuxi-Know/src/agents/common/tools.py#L123)
   - Integration: Call `graph-service` via Dubbo
   - Methods:
     - `String queryGraph(String query)` - Natural language graph query
     - `String findEntity(String entityName)` - Entity-based retrieval

4. **Update** `agent-service/src/main/java/com/yuxi/agentservice/middleware/RuntimeConfigMiddleware.java`
   - Load KB tools from runtime config's `knowledgeBaseIds`
   - Call `KnowledgeBaseToolFactory.createToolsForKnowledgeBases()`
   - Register tools in ToolRegistry before LLM call

5. **Deprecate** `agent-service/src/main/java/com/yuxi/agentservice/tools/KnowledgeTool.java`
   - Mark as deprecated
   - Keep for backward compatibility
   - Document migration to per-KB tools

**Reference:** Python's [tools.py](Yuxi-Know/src/agents/common/tools.py#L159-L252) for dynamic tool generation pattern.

**Pattern Rationale:**
Each KB gets a separate tool instance for clearer LLM reasoning. Instead of "search knowledge base with ID 1,2,3", the LLM sees "查询知识库-产品文档", "查询知识库-技术规范", making tool selection more explicit.

**Acceptance Criteria:**
- One tool per KB appears in ToolRegistry
- Tool names include KB name for clarity
- Graph tool can query Neo4j via graph-service
- RuntimeConfigMiddleware loads tools dynamically
- Code compiles without errors

---

### Step 5: MCP Client Integration

**Status:** ✅ Completed (2026-03-05)

**Goal:** Enable external tool integration via Model Context Protocol.

**Prerequisites (mcp-service hard gate):**

- **P0 (must complete first):** Replace execution stubs in `mcp-service` with production-ready minimum behavior.
   - `calculator` must perform real expression evaluation (not placeholder return values).
   - Remove/avoid placeholder execution paths for critical tool routes.
- **P1 (must complete before Step 5 implementation in agent-service):** Add at least one usable external MCP custom tool execution path in `mcp-service`.
   - Support custom tool execution via a safe HTTP adapter pattern (allowlist/timeout/size guardrails).
   - Ensure execution is trackable in existing MCP execution records.

**Prerequisite Status:** ✅ P0/P1 Completed in `mcp-service` (2026-03-05)

**Current Blocker:** ✅ Resolved. Runtime smoke via `spring-ai-starter-mcp-client` now passes end-to-end (`discover + invoke`) against local `mcp-service`, and the previous `input_data jsonb` persistence error has been fixed.

**Fixed Regression Commands (Step 5):**

```bash
# 1) Build MCP server and Agent client modules
mvn -pl mcp-service -am compile
mvn -pl agent-service -am compile

# 2) Start mcp-service locally (keep this terminal running)
mvn -pl mcp-service spring-boot:run "-Dspring-boot.run.arguments=--POSTGRES_USER=postgres --POSTGRES_PASSWORD=postgres --POSTGRES_DB=yuxi_know --spring.cloud.nacos.discovery.enabled=false"

# 3) Run Step 5 MCP smoke tests (new terminal)
mvn -pl agent-service -Dtest=McpGatewayClientSmokeTest,McpGatewayClientRuntimeIT test
```

**Files to Create/Modify:**

1. **Update** `agent-service/pom.xml`
   - Uncomment Spring AI MCP dependency (lines 136-142)
   ```xml
   <dependency>
       <groupId>org.springframework.ai</groupId>
       <artifactId>spring-ai-starter-mcp-client</artifactId>
       <version>1.1.2</version>
   </dependency>
   ```

2. **Implement** `agent-service/src/main/java/com/yuxi/agentservice/service/McpGatewayClient.java`
   - Spring AI MCP client integration
   - Methods:
     - `void connectToServer(String serverUrl)` - Connect to MCP server
     - `List<McpTool> discoverTools()` - Discover available tools
     - `String invokeTool(String toolName, Map<String, Object> args)` - Execute tool
     - `void disconnectFromServer()` - Clean disconnect
   - Reference: Python's [mcp_service.py](Yuxi-Know/src/services/mcp_service.py) for lifecycle management

3. **Create** `agent-service/src/main/java/com/yuxi/agentservice/tools/McpToolAdapter.java`
   - Wraps MCP tools as LangChain4j `@Tool` instances
   - Methods:
     - `Tool wrapMcpTool(McpTool mcpTool)` - Convert MCP tool to LangChain4j tool
     - `String execute(String toolName, String args)` - Execute via McpGatewayClient
   - Schema conversion between MCP and LangChain4j formats

4. **Update** `agent-service/src/main/java/com/yuxi/agentservice/middleware/RuntimeConfigMiddleware.java`
   - Load MCP tools from runtime config's `mcps` field
   - Call `McpGatewayClient.discoverTools()` for each configured MCP server
   - Wrap MCP tools using `McpToolAdapter`
   - Register in ToolRegistry

5. **Create** `agent-service/src/main/java/com/yuxi/agentservice/config/McpConfig.java`
   - Configuration properties for MCP servers
   - Fields: `servers` (list of server URLs), `timeout`, `retryPolicy`
   - Binding to `mcp.*` properties

**Acceptance Criteria:**
- MCP client can connect to external MCP servers
- MCP tools appear in ToolRegistry
- LLM can call MCP tools like native tools
- Tool execution results return correctly
- Code compiles without errors

---

### Step 6: True LLM Streaming Implementation

**Status:** ✅ Completed (2026-03-05)

**Current Status:** ✅ Resolved. Runtime verification on local `agent-service` confirms true token-by-token SSE output (`type=data`) and successful stream completion (`type=done`) using SiliconFlow.

**Step 6 Runtime Fixes Applied:**

- Disabled Spring AI Milvus VectorStore auto-configuration in `agent-service` startup path to remove startup blocker (`EmbeddingModel` missing bean).
- Fixed SSE error emission null-safety in `emitErrorAndComplete` (avoid `Map.of(...)` null NPE).
- Fixed streaming-state mutation path for immutable state map scenarios; streaming tool execution now runs inline in streaming loop.
- Prevented post-`done` checkpoint persistence failures from overriding successful stream completion semantics.

**Fixed Regression Commands (Step 6):**

```bash
# 1) Build agent-service and dependencies
mvn -pl agent-service -am compile

# 2) Start agent-service (current project config)
mvn spring-boot:run -pl agent-service

# 3) Verify true streaming from agent-service SSE endpoint
curl -N -X POST "http://localhost:8088/api/agent/chat/stream" \
   -H "Content-Type: application/json" \
   -d '{"sessionId":"step6-verify","userId":1,"message":"请用一句话介绍知识图谱","knowledgeBaseIds":[]}'
```

**Goal:** Replace fake streaming (chunking complete response) with token-by-token LLM streaming.

**Files to Create/Modify:**

1. **Modify** `agent-service/src/main/java/com/yuxi/agentservice/service/LLMService.java`
   - Implement `Flux<String> streamResponse(ChatbotState state)` using LangChain4j's `StreamingChatLanguageModel`
   - Replace blocking `ChatLanguageModel` with `StreamingChatLanguageModel`
   - Use `onNext()` handler to emit tokens as they arrive
   - Add metadata events: `tool_call_start`, `tool_call_end`, `source_citation`

2. **Update** `agent-service/src/main/java/com/yuxi/agentservice/service/AgentOrchestratorService.java`
   - Add `Flux<ChatbotState> streamExecute(AgentRequest request)` returning state snapshots per token
   - Emit state after each token for SSE transmission
   - Handle tool calls within stream (pause → execute → resume)

3. **Modify** `agent-service/src/main/java/com/yuxi/agentservice/dubbo/AgentDubboServiceImpl.java`
   - Replace TODO streaming (lines 200-251) with true Reactor Flux
   - Emit SSE events in format:
     ```json
     {"type": "data", "content": "token"}
     {"type": "tool_call", "tool": "search", "args": {...}}
     {"type": "source", "kb_id": 1, "doc_id": 123}
     {"type": "done", "usage": {...}}
     ```
   - Use Dubbo async callback for streaming transport

4. **Update** `chat-service/src/main/java/com/yuxi/chatservice/service/ChatService.java`
   - Replace fake streaming (lines 123-131) with true streaming
   - Use Dubbo streaming response from agent-service
   - Map to SseEmitter events:
     ```java
     emitter.send(SseEmitter.event()
         .name("message")
         .data(chunk));
     ```

**Pattern:** LangChain4j streaming → Reactor Flux<String> → Dubbo async callback → SSE

**Acceptance Criteria:**
- ✅ Tokens appear in real-time, not after complete response
- ✅ Tool calls visible in stream with start/end events
- ✅ Source citations appear as separate events
- ✅ Usage statistics sent at stream end
- ✅ Code compiles without errors

---

### Step 7: Context Window Management & State Enhancement

**Status:** ✅ Completed (2026-03-05)

**Current Progress:**
- ✅ Added `TokenCountService` with `jtokkit`-based token counting
- ✅ Added `SummaryMiddleware` with threshold trigger and retention ratio compaction
- ✅ Added Step7 state fields in `ChatbotState` (`todoList`, `filesystemState`, `attachments`)
- ✅ Enhanced `RedisCheckpointer` with separate filesystem hash persistence and state hooks (`onStateSave` / `onStateLoad`)
- ✅ Added Redis-safe checkpoint payload serialization/reconstruction for `ChatbotState` messages
- ✅ Runtime smoke passed on streaming path with summary compaction log (`SummaryMiddleware compacted context`)
- ✅ Compile gate passed: `mvn -pl agent-service -am compile`

**Current Limitations (recorded before Step 8):**
- ⚠️ Non-stream endpoint (`POST /api/agent/chat`) still returns `success=false,error=null` due legacy `graph.invoke` mutable-state path; Step7 runtime verification currently uses streaming endpoint (`/api/agent/chat/stream`).
- ⚠️ Checkpoint message persistence currently stores a simplified message snapshot (`role/text`), so advanced message structures (e.g., tool request metadata/thinking fields) are not fully restored yet.
- ⚠️ `ToolExecutionResultMessage` entries are serialized but not reconstructed into conversation history during checkpoint load, which may reduce full-fidelity replay in edge flows.

**Goal:** Add auto-summarization to prevent token overflow and enhance state with additional fields.

**Files to Create/Modify:**

1. **Create** `agent-service/src/main/java/com/yuxi/agentservice/middleware/SummaryMiddleware.java`
   - Port [summary_middleware.py](Yuxi-Know/src/agents/common/middlewares/summary_middleware.py)
   - Features:
     - Token counting using `TokenCountService`
     - Trigger summarization on threshold (default: 8000 tokens)
     - Configurable retention ratio (default: 0.3)
     - Summarize old messages, keep recent N messages
   - Pattern: Check token count before LLM call → summarize if needed → update state

2. **Create** `agent-service/src/main/java/com/yuxi/agentservice/service/TokenCountService.java`
   - Use `jtokkit` library (Java port of tiktoken) for GPT token counting
   - Methods:
     - `int countTokens(List<ChatMessage> messages, String model)` - Count tokens
     - `int countTokens(String text, String model)` - Count text tokens
   - Support models: gpt-4, gpt-3.5-turbo, etc.

3. **Add dependency** to `agent-service/pom.xml`
   ```xml
   <dependency>
       <groupId>com.knuddels</groupId>
       <artifactId>jtokkit</artifactId>
       <version>1.0.0</version>
   </dependency>
   ```

4. **Modify** `agent-service/src/main/java/com/yuxi/agentservice/state/ChatbotState.java`
   - Add fields:
     - `Map<String, Object> todoList` - Todo items for DeepAgent
     - `Map<String, String> filesystemState` - File paths/content
     - `List<Attachment> attachments` - Uploaded files
     - `Map<String, Object> metadata` - Additional metadata
   - Add methods for state manipulation

5. **Update** `agent-service/src/main/java/com/yuxi/agentservice/checkpoint/RedisCheckpointer.java`
   - Add file system state persistence
   - Store files separately from main state (use Redis hashes)
   - Integrate with LangGraph4j checkpointer hooks:
     - `onStateSave()` - Save to Redis
     - `onStateLoad()` - Load from Redis
   - Add TTL management for old states

**Reference:** Python's [summary_middleware.py](Yuxi-Know/src/agents/common/middlewares/summary_middleware.py) for summarization logic.

**Acceptance Criteria:**
- ✅ Context window auto-summarization triggers at threshold
- ✅ Token counting accurate for GPT models
- ✅ State includes todo list, filesystem, attachments
- ✅ Redis persists all state fields
- ✅ Code compiles without errors

---

### Step 8: Human-in-the-Loop Support

**Status:** ✅ Completed (2026-03-05)

**Current Progress:**
- ✅ Added `HumanInterruptTool` (`requestApproval(action, reason)`) for LLM tool-call based interrupt requests
- ✅ Added `InterruptedResponse` DTO
- ✅ Added `AgentInterruptController` endpoints:
   - `GET /api/agent/interrupt/{threadId}`
   - `POST /api/agent/resume` (SSE resume flow)
   - `POST /api/agent/reject`
- ✅ Integrated interrupt metadata lifecycle in orchestrator (`pendingAction/reason/timestamp/requiresApproval`)
- ✅ Added pending interrupt persistence helpers in `RedisCheckpointer`
- ✅ Compile gate passed: `mvn -pl agent-service -am compile`
- ✅ Runtime smoke passed on local `agent-service` (`http://localhost:18088`):
   - `requestApproval` tool call emits SSE `type=interrupted`
   - `GET /api/agent/interrupt/{threadId}` returns pending interrupt payload
   - `POST /api/agent/resume` with `approval=true` resumes from checkpoint (and can re-enter interrupt when model requests approval again)
   - `POST /api/agent/resume` with `approval=false` returns `type=done` with `rejected=true` and clears pending state
   - `POST /api/agent/reject` returns success and clears pending state
- ✅ Fixed Step8 runtime defect: `/api/agent/reject` previously failed with `UnsupportedOperationException` on immutable state map; added safe completed-state mutation in orchestrator

**Pending Validation:**
- None

**Goal:** Enable approval workflows for sensitive operations.

**Files to Create/Modify:**

1. **Create** `agent-service/src/main/java/com/yuxi/agentservice/tools/HumanInterruptTool.java`
   - Port Python's `human` tool from [tools.py](Yuxi-Know/src/agents/common/tools.py#L89)
   - Triggers LangGraph4j interrupt
   - Methods:
     - `@Tool String requestApproval(String action, String reason)` - Request user approval
     - Returns: `"PENDING"` status
   - Saves pending action to state

2. **Modify** `agent-service/src/main/java/com/yuxi/agentservice/service/AgentOrchestratorService.java`
   - Add conditional edge routing to `__interrupt__` node
   - Pattern: When tool calls `requestApproval` → route to interrupt node
   - Interrupt node:
     - Save state to checkpointer
     - Return `InterruptedResponse` to user
     - Wait for resume/reject call

3. **Create** `agent-service/src/main/java/com/yuxi/agentservice/controller/AgentInterruptController.java`
   - REST endpoints:
     - `POST /api/agent/resume` - Resume with approval
       - Parameters: `threadId`, `approval: true/false`, `feedback: String`
     - `POST /api/agent/reject` - Reject and end conversation
   - Load state from Redis, continue execution if approved

4. **Update** `agent-service/src/main/java/com/yuxi/agentservice/checkpoint/RedisCheckpointer.java`
   - Store pending interrupt state with metadata:
     - `pendingAction` - What agent wants to do
     - `reason` - Why approval needed
     - `timestamp` - When interrupt occurred
   - Resume from checkpoint on approval

5. **Create** `agent-service/src/main/java/com/yuxi/agentservice/dto/InterruptedResponse.java`
   - DTO for interrupted conversations
   - Fields: `threadId`, `action`, `reason`, `requiresApproval: true`

**Pattern:** Tool call → interrupt node → save state → wait for user input → resume from checkpoint

**Acceptance Criteria:**
- Human tool triggers interrupt correctly
- State saved to Redis with pending action
- Resume endpoint continues execution
- Reject endpoint terminates conversation
- Code compiles without errors

---

### Step 9: Attachment Processing Pipeline

**Status:** ✅ Completed (2026-03-06)

**Current Progress:**
- ✅ Added shared attachment DTO in `yuxi-api` and extended request payloads with `attachments`
   - `StreamCompleteWithRAGRequest`
   - `ExecuteAgentRequest`
   - `ExecuteAgentSyncRequest`
- ✅ `chat-service` now loads thread attachments from storage and forwards attachment payloads in Dubbo stream requests
- ✅ Added `FilesystemMiddleware` in `agent-service` to map attachments into `filesystemState` (`/attachments/{fileName}`)
- ✅ Added `AttachmentMiddleware` in `agent-service` to inject attachment context into model system prompt before inference
- ✅ Wired `AgentDubboServiceImpl` to map API attachment DTOs → `agent-service` state attachments and pass into orchestrator streaming path
- ✅ Compile gate passed: `mvn -pl chat-service,agent-service -am compile`
- ✅ Runtime blocking fixes completed for immutable checkpoint state writes in `ChatbotState`
   - Attachment list write fallback when top-level state map is immutable
   - Filesystem map write fallback when top-level state map is immutable
   - Attachment/filesystem reads now fallback to metadata cache when top-level state is empty
- ✅ Runtime E2E verification passed on local stack
   - Attachment upload/list APIs succeed (`/api/chat/thread/{id}/attachments`)
   - Stream no longer emits `unknown_error` for attachment path
   - Model can output uploaded text attachment token (`MAGIC_STEP9_TEXT_92731`) and report visible attachment filename(s)

**Pending Validation:**
- None

**Goal:** Pass file attachments from chat-service to agent-service and inject into prompts.

**Files to Create/Modify:**

1. **Modify** `yuxi-api/src/main/java/com/yuxi/api/agent/dto/AgentRequest.java`
   - Add field: `List<Attachment> attachments`
   - `Attachment` class:
     - `Long fileId`
     - `String fileName`
     - `String mimeType`
     - `String content` (or `byte[] data` for binary)

2. **Create** `agent-service/src/main/java/com/yuxi/agentservice/middleware/AttachmentMiddleware.java`
   - Port [attachment_middleware.py](Yuxi-Know/src/agents/common/middlewares/attachment_middleware.py)
   - Features:
     - Inject file content into system prompt
     - Convert to StateBackend format
     - Support text files (markdown, code) and images (base64)
   - Pattern: Before LLM call → check for attachments → inject into prompt

3. **Update** `chat-service/src/main/java/com/yuxi/chatservice/service/ChatService.java`
   - Load thread attachments from database:
     ```java
     List<Attachment> attachments = threadAttachmentRepository
         .findByThreadId(threadId);
     ```
   - Pass to `AgentRequest.attachments` field
   - Add attachment content loading (from MinIO or local storage)

4. **Modify** `agent-service/src/main/java/com/yuxi/agentservice/state/ChatbotState.java`
   - Add `filesystemState` map for file paths/content
   - Methods:
     - `void addFile(String path, String content)` - Store file
     - `String getFile(String path)` - Retrieve file
     - `List<String> listFiles()` - List all files

5. **Create** `agent-service/src/main/java/com/yuxi/agentservice/middleware/FilesystemMiddleware.java`
   - Manages filesystem state
   - Converts attachments to file-like structure
   - Pattern: Python's StateBackend equivalent

**Reference:** Python's [chat_stream_service.py](Yuxi-Know/src/services/chat_stream_service.py#L28-L50) for attachment processing.

**Acceptance Criteria:**
- Attachments passed from chat-service to agent-service
- File content injected into system prompt
- Filesystem state persisted in Redis
- Multi-modal support (text + images)
- Code compiles without errors

---

### Step 10: Integration Testing & Validation

**Status:** ✅ Completed (2026-03-06)

**Goal:** Verify parity with Python agent behavior and ensure production readiness.

**Files to Create/Modify:**

1. **Fix** `integration-tests/src/test/java/com/yuxi/integration/WorkflowIT.java`
   - Fix compilation errors
   - Add missing imports
   - Update test cases for new architecture

2. **Create** `integration-tests/src/test/java/com/yuxi/integration/AgentWorkflowIT.java`
   - Test cases:
     - `testMultiAgentRouting()` - Verify agent selection by name
     - `testSubAgentExecution()` - Verify ResearchSubAgent and EvaluateSubAgent
     - `testDynamicToolLoading()` - Verify per-KB tool generation
     - `testStreaming()` - Verify token-by-token streaming
     - `testHumanInTheLoop()` - Verify interrupt/resume workflow
     - `testMiddlewareChain()` - Verify middleware execution order
     - `testContextWindowManagement()` - Verify auto-summarization

3. **Create** `integration-tests/src/test/java/com/yuxi/integration/RAGAccuracyIT.java`
   - Run knowledge semantic regression script
   - Compare Python vs Java responses:
     - Retrieval quality (precision, recall)
     - Response latency
     - Token usage
   - Load test cases from CSV/JSON
   - Assert similarity threshold (e.g., cosine similarity > 0.85)

4. **Create** `integration-tests/src/test/java/com/yuxi/integration/McpIntegrationIT.java`
   - Test MCP client integration
   - Mock MCP server or use test MCP server
   - Verify tool discovery and execution

5. **Update** `agent-service/README.md`
   - Document completed features
   - Add usage examples:
     - Basic chat
     - Multi-agent routing
     - Dynamic tool loading
     - Human-in-the-loop
     - MCP integration
   - Configuration guide for deployment

6. **Create** `docs/vibe/AGENT_SERVICE_IMPLEMENTATION_COMPLETE.md`
   - Migration completion report
   - Feature parity matrix (Python vs Java)
   - Performance benchmarks
   - Known limitations

**Validation Script:**
Run [scripts/run-knowledge-semantic-regression.ps1](scripts/run-knowledge-semantic-regression.ps1) to ensure KB retrieval parity.

**Acceptance Criteria:**
- All integration tests pass
- Semantic regression test shows >85% similarity
- Performance meets SLA (< 2s p95 latency)
- Documentation complete
- Zero critical bugs

---

## Verification

### Testing Commands

```bash
# Compile all services
mvn clean install -DskipTests

# Run unit tests
mvn -pl agent-service test

# Run integration tests
mvn -pl integration-tests verify

# Run semantic regression
powershell -ExecutionPolicy Bypass -File .\scripts\run-knowledge-semantic-regression.ps1 -EnvFile .env
```

### Manual Testing

1. **Start Infrastructure**
   ```bash
   docker compose up -d nacos postgres milvus neo4j redis
   ```

2. **Start Agent Service**
   ```bash
   cd agent-service
   mvn spring-boot:run
   ```

3. **Test Streaming**
   ```bash
    curl -N http://localhost:8088/api/agent/chat/stream \
     -H "Content-Type: application/json" \
       -d '{"sessionId":"manual-test-001","userId":1,"message":"什么是知识图谱？","knowledgeBaseIds":[]}'
   ```

4. **Test Multi-Agent**
   - Call DeepAgent
   - Verify SubAgent invocation in logs
   - Check for planning → research → critique workflow

5. **Test Dynamic Tools**
   - Load knowledge base
   - Verify per-KB tool registration in ToolRegistry
   - Check tool list endpoint

6. **Test MCP**
   - Configure MCP server in application.yml
   - Verify tool discovery
   - Test tool execution

7. **Test Human-in-the-Loop**
   - Trigger interrupt via HumanInterruptTool
   - Verify state saved to Redis
   - Test resume endpoint
   - Test reject endpoint

### Success Criteria

- ✅ Middleware chain intercepts all LLM calls
- ✅ Agent registry discovers ChatbotAgent, DeepAgent
- ✅ SubAgent routing functional (ResearchSubAgent, EvaluateSubAgent)
- ✅ One tool per KB in ToolRegistry
- ✅ MCP tools appear in tool list
- ✅ True token streaming, not chunked complete response
- ✅ Context window auto-summarization triggers
- ✅ Human interrupt saves state, resume works
- ✅ Attachments injected into prompt
- ✅ Integration tests pass
- ✅ Semantic regression shows >85% similarity to Python

---

## Key Technical Decisions

### 1. Middleware Pattern: Custom LangGraph4j Node Wrappers

**Decision:** Use custom LangGraph4j node wrappers rather than Spring AOP.

**Rationale:**
- LangGraph4j nodes are functional interfaces returning state
- Spring AOP proxy would lose direct state access
- Custom wrappers maintain full control over state flow

**Pattern:**
```java
MiddlewareChain.wrap(originalNode) 
  → returns new node function that calls:
    beforeModelCall() 
    → originalNode.apply() 
    → afterModelCall()
```

### 2. Agent Discovery: Spring Component Scanning

**Decision:** Use Spring component scanning with `@AgentComponent` annotation.

**Rationale:**
- Automatic discovery at application startup
- Type-safe with compile-time validation
- Co-located metadata with agent implementation
- Rejected alternative: Manual registry in `application.yml` (lacks code-config co-location)

### 3. Dynamic Tool Registration: Runtime Registry Updates

**Decision:** Runtime `ToolRegistry.registerDynamicTool()` instead of compile-time `@Tool` discovery only.

**Rationale:**
- Knowledge bases created/deleted at runtime
- MCP servers may connect/disconnect
- LangChain4j's `@Tool` annotation will be complemented by runtime registration

### 4. Streaming Architecture: LangChain4j → Reactor → Dubbo → SSE

**Decision:** LangChain4j `StreamingChatLanguageModel` → Reactor `Flux<String>` → Dubbo async callback → SSE.

**Rationale:**
- True token-by-token streaming from LLM
- Reactor provides backpressure handling
- Dubbo supports async streaming transport
- Rejected alternative: WebFlux SSE endpoint in agent-service (breaks single protocol principle)

### 5. Context Window: Token Counting with jtokkit

**Decision:** Use `jtokkit` (Java port of tiktoken) for token counting.

**Rationale:**
- Accurate token counting for GPT models
- Same algorithm as OpenAI's tiktoken
- Rejected alternative: Character-based estimation (too inaccurate, risks context overflow)

### 6. SubAgent Execution: Sequential Processing

**Decision:** Synchronous SubAgent calls within main graph.

**Rationale:**
- Python implementation is also sequential (see [deep_agent/graph.py](Yuxi-Know/src/agents/deep_agent/graph.py))
- Simpler reasoning about state flow
- Parallel execution deferred to P2 optimization

### 7. Checkpointer Integration: Manual Redis Serialization

**Decision:** Manual Redis serialization with hooks into LangGraph4j state transitions.

**Rationale:**
- LangGraph4j lacks native Redis checkpointer
- Custom implementation required
- Provides control over serialization format and TTL

### 8. MCP Integration: Spring AI MCP Client

**Decision:** Use Spring AI MCP client (`1.0.0-M5`).

**Rationale:**
- Spring AI provides schema conversion
- Connection management built-in
- Rejected alternative: Direct MCP protocol implementation (reinventing wheel)

---

## Timeline Estimate

**Total Duration:** 6-8 weeks with dedicated engineering resources

| Phase | Duration | Deliverables |
|-------|----------|--------------|
| Step 1: Middleware Foundation | 1 week | AgentMiddleware, MiddlewareChain, RuntimeConfigMiddleware |
| Step 2: Multi-Agent Registry | 1 week | AgentRegistry, ChatbotAgent, DeepAgent, IAgent |
| Step 3: SubAgent Orchestration | 1 week | SubAgentMiddleware, ResearchSubAgent, EvaluateSubAgent |
| Step 4: Dynamic Tools | 1 week | KnowledgeBaseToolFactory, KnowledgeGraphTool, per-KB tools |
| Step 5: MCP Integration | 0.5 week | McpGatewayClient, McpToolAdapter |
| Step 6: True Streaming | 1 week | LLMService streaming, SSE transport |
| Step 7: Context Management | 1 week | SummaryMiddleware, TokenCountService, enhanced state |
| Step 8: Human-in-the-Loop | 0.5 week | HumanInterruptTool, interrupt/resume endpoints |
| Step 9: Attachment Pipeline | 1 week | AttachmentMiddleware, FilesystemMiddleware |
| Step 10: Integration Testing | 1 week | AgentWorkflowIT, RAGAccuracyIT, documentation |

**Critical Path:** Steps 1 → 2 → 3 → 6 → 10 (core agent functionality)

**Parallel Work Opportunities:** Steps 4, 5, 7, 8, 9 can be partially parallelized with Steps 2-3

---

## Risk Mitigation

### Technical Risks

1. **LangGraph4j API Limitations**
   - Risk: LangGraph4j may not support all Python LangGraph v1 features
   - Mitigation: Prototype middleware pattern early (Step 1), fallback to custom graph implementation if needed

2. **Streaming Performance Bottlenecks**
   - Risk: Dubbo async streaming may introduce latency
   - Mitigation: Performance testing in Step 6, consider direct WebSocket if needed

3. **MCP Client Stability**
   - Risk: Spring AI MCP is milestone release (1.0.0-M5), may have bugs
   - Mitigation: Wrap in circuit breaker, graceful degradation if MCP unavailable

4. **Context Window Edge Cases**
   - Risk: Summarization may lose critical information
   - Mitigation: Configurable retention ratio, user override option

### Project Risks

1. **Scope Creep**
   - Risk: Additional features requested during implementation
   - Mitigation: Strict adherence to 10-step plan, defer non-critical features to Phase 2

2. **Python Parity Ambiguity**
   - Risk: Unclear which Python behaviors to replicate exactly
   - Mitigation: Document decisions in `AGENT_SERVICE_IMPLEMENTATION_COMPLETE.md`, stakeholder review

3. **Testing Coverage Gaps**
   - Risk: Integration tests may not catch all edge cases
   - Mitigation: Semantic regression script (Step 10), manual QA before production

---

## Success Metrics

### Functional Metrics

- ✅ **Agent Parity:** ChatbotAgent and DeepAgent match Python behavior
- ✅ **Tool Coverage:** All Python tools ported (KB search, graph query, web search, calculator, human)
- ✅ **SubAgent Success Rate:** >95% correct routing to appropriate sub-agent
- ✅ **Streaming Latency:** First token < 500ms, subsequent tokens < 50ms
- ✅ **Context Management:** Auto-summarization prevents token overflow

### Performance Metrics

- ✅ **Response Latency:** p95 < 2s for simple queries, p95 < 5s for complex multi-step workflows
- ✅ **Throughput:** >100 concurrent conversations per agent-service instance
- ✅ **RAG Accuracy:** Semantic regression similarity >85% vs Python

### Quality Metrics

- ✅ **Test Coverage:** >80% line coverage for agent-service
- ✅ **Zero Critical Bugs:** No P0 bugs in production
- ✅ **Documentation Completeness:** All features documented in README

---

## Post-Implementation Roadmap

### Phase 2: Advanced Features (Future Work)

1. **Parallel SubAgent Execution**
   - Execute multiple sub-agents concurrently
   - Aggregate results
   - Estimated effort: 2 weeks

2. **Multi-Modal Enhancement**
   - Image understanding beyond base64 injection
   - Audio/video processing
   - Estimated effort: 3 weeks

3. **Agent Observability**
   - Detailed tracing with OpenTelemetry
   - Cost tracking per conversation
   - Performance analytics dashboard
   - Estimated effort: 2 weeks

4. **Advanced RAG Patterns**
   - Hybrid search (vector + keyword)
   - Query rewriting
   - Result re-ranking with cross-encoder
   - Estimated effort: 3 weeks

### Phase 3: Production Optimization (Future Work)

1. **Horizontal Scaling**
   - Stateless agent-service instances
   - Redis cluster for checkpointing
   - Load testing and tuning
   - Estimated effort: 2 weeks

2. **Cost Optimization**
   - Prompt caching
   - Model selection by complexity
   - Token budget management
   - Estimated effort: 2 weeks

3. **Security Hardening**
   - Tool execution sandboxing
   - Rate limiting per user
   - Prompt injection detection
   - Estimated effort: 3 weeks

---

## Conclusion

This plan provides a comprehensive roadmap for migrating Python agent capabilities to Java agent-service. The 10-step approach prioritizes foundational patterns (middleware, multi-agent registry) before building advanced features (streaming, context management, human-in-the-loop). With an estimated 6-8 weeks of focused development and rigorous testing, the Java implementation will achieve feature parity with Python while leveraging Spring ecosystem benefits (DI, observability, production-grade infrastructure).

**Key Success Factor:** Early prototyping of middleware pattern (Step 1) to validate LangGraph4j extensibility. If limitations discovered, custom graph implementation may be required, adding 2-3 weeks to timeline.

**Next Steps:**
1. Review plan with stakeholders
2. Allocate engineering resources
3. Begin Step 1 implementation
4. Weekly progress reviews against 10-step checklist
