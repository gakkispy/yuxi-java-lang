# Python → Java Migration Status (Routers + Agents)

## Scope

This document tracks migration progress from Python (FastAPI + agent stack) to Java microservices, with focus on:

- Python routers under `Yuxi-Know/server/routers`
- Python agent implementation under `Yuxi-Know/src/agents`
- Java controllers/services in this repository

## Summary

- **Knowledge domain**: High parity achieved (many compatibility endpoints already implemented in Java).
- **Chat domain**: P1/P2 compatibility is completed (including `attachments`, `feedback`, `image upload`).
- **Agent domain**: Java has orchestrator + LLM integration, but Python multi-agent/runtime features are not fully migrated.
- **Evaluation and auxiliary domains**: Basic Java service exists, parity verification still incomplete.

## Domain Matrix

### 1) Knowledge

Status: **Mostly migrated**

Observed Java side:

- `knowledge-service` contains compatibility controllers and services for legacy/compat API surfaces.
- Document operations, folder/content/export/query utility endpoints have broad coverage.

Assessment:

- Major parity gaps identified in earlier reviews have largely been closed.
- Remaining work is mostly behavioral parity validation and edge-case compatibility.

### 2) Chat

Status: **Mostly migrated (P1/P2 completed)**

Observed Java side:

- `chat-service` provides major conversation/session/message routes.
- `agent-service` supports orchestration-based chat execution path.

Known Python-side capabilities needing confirmation/migration:

- Deep behavior parity validation (error model, payload shape, edge-case semantics)

Assessment:

- Java chat is functional for core scenarios and has completed P1/P2 + `/call` compatibility endpoint implementation.
- Remaining chat work is primarily behavior-level parity verification.

### 2.1) LLM Provider Strategy Decision (2026-03-04)

Decision:

- Do **not** pursue full Python-style multi-provider parity inside `chat-service`.
- Keep `chat-service` as frontend-facing API/compatibility facade.
- Keep model capability focus in `agent-service` (orchestration + LLM runtime), not in chat routing layer.

Context (Python vs Java chain):

- Python supports provider-driven loading (e.g., `OPENAI_API_KEY` / provider env lookup) and can route across multiple model providers.
- Java currently has:
	- `evaluation-service` direct scoring key path via `llm.openai.api-key` in `RelevanceCalculator`.
	- `evaluation-service` generation path already switched to Dubbo → `agent-service`.
	- `agent-service` loads LLM config from `llm.openai.api-key: ${OPENAI_API_KEY:...}` and executes model calls through `LLMService`.

Implication:

- Chat migration target is API compatibility for frontend integration, not full provider-runtime duplication.
- Provider expansion and advanced runtime behavior should be prioritized in agent module parity backlog.

### 3) Agent

Status: **Partially migrated**

Observed Java side:

- Java has `AgentController`, orchestrator flow, and LLM invocation service.
- Integration path for chat + task orchestration exists.

Python baseline characteristics still requiring parity confirmation:

- Rich multi-agent runtime composition
- Dynamic agent/tool routing behavior
- Python-specific middleware/state handling patterns

Assessment:

- Java has a solid foundation but does not yet demonstrate full parity with Python agent ecosystem complexity.

### 4) Evaluation / Other Routers

Status: **In progress**

- Service skeletons and key controllers exist on Java side.
- Route-level one-to-one parity and behavior-level parity are not yet fully documented end-to-end.

## Chat / Evaluation Route Parity Checklist (Executable)

Execution preference: **evaluation first**, then chat long-tail APIs.

Status legend:

- `✅ Covered`: Java already has equivalent endpoint/behavior
- `🟡 Adapt`: Java has close capability but lacks Python-compatible route/contract
- `❌ Missing`: Java has no equivalent endpoint yet

### A) Chat Router Endpoint Matrix (Python baseline)

| Python endpoint | Java status | Java endpoint/evidence | Executable migration task |
|---|---|---|---|
| `GET /default_agent` | ✅ Covered | `GET /api/chat/default_agent` | No action |
| `POST /set_default_agent` | ✅ Covered | `POST /api/chat/set_default_agent` | No action |
| `POST /call` | ✅ Covered | `POST /api/chat/call` | No action |
| `GET /agent` | ✅ Covered | `GET /api/chat/agent` | No action |
| `GET /agent/{agent_id}` | ✅ Covered | `GET /api/chat/agent/{agentId}` | No action |
| `GET /agent/{agent_id}/configs` | ✅ Covered | `GET /api/chat/agent/{agentId}/configs` | No action |
| `GET /agent/{agent_id}/configs/{config_id}` | ✅ Covered | `GET /api/chat/agent/{agentId}/configs/{configId}` | No action |
| `POST /agent/{agent_id}/configs` | ✅ Covered | `POST /api/chat/agent/{agentId}/configs` | No action |
| `PUT /agent/{agent_id}/configs/{config_id}` | ✅ Covered | `PUT /api/chat/agent/{agentId}/configs/{configId}` | No action |
| `POST /agent/{agent_id}/configs/{config_id}/set_default` | ✅ Covered | `POST /api/chat/agent/{agentId}/configs/{configId}/set_default` | No action |
| `DELETE /agent/{agent_id}/configs/{config_id}` | ✅ Covered | `DELETE /api/chat/agent/{agentId}/configs/{configId}` | No action |
| `POST /agent/{agent_id}` | ✅ Covered | `POST /api/chat/agent/{agentId}` | No action |
| `GET /models` | ✅ Covered | `GET /api/chat/models` | No action |
| `POST /models/update` | ✅ Covered | `POST /api/chat/models/update` | No action |
| `POST /agent/{agent_id}/resume` | ✅ Covered | `POST /api/chat/agent/{agentId}/resume` | No action |
| `POST /agent/{agent_id}/config` | ✅ Covered | `POST /api/chat/agent/{agentId}/config` | No action |
| `GET /agent/{agent_id}/history` | ✅ Covered | `GET /api/chat/agent/{agentId}/history` | No action |
| `GET /agent/{agent_id}/state` | ✅ Covered | `GET /api/chat/agent/{agentId}/state` | No action |
| `GET /agent/{agent_id}/config` | ✅ Covered | `GET /api/chat/agent/{agentId}/config` | No action |
| `POST /thread` | ✅ Covered | `POST /api/chat/thread` | No action |
| `GET /threads` | ✅ Covered | `GET /api/chat/threads` | No action |
| `DELETE /thread/{thread_id}` | ✅ Covered | `DELETE /api/chat/thread/{threadId}` | No action |
| `PUT /thread/{thread_id}` | ✅ Covered | `PUT /api/chat/thread/{threadId}` | No action |
| `POST /thread/{thread_id}/attachments` | ✅ Covered | `POST /api/chat/thread/{threadId}/attachments` | No action |
| `GET /thread/{thread_id}/attachments` | ✅ Covered | `GET /api/chat/thread/{threadId}/attachments` | No action |
| `DELETE /thread/{thread_id}/attachments/{file_id}` | ✅ Covered | `DELETE /api/chat/thread/{threadId}/attachments/{fileId}` | No action |
| `POST /message/{message_id}/feedback` | ✅ Covered | `POST /api/chat/message/{messageId}/feedback` | No action |
| `GET /message/{message_id}/feedback` | ✅ Covered | `GET /api/chat/message/{messageId}/feedback` | No action |
| `POST /image/upload` | ✅ Covered | `POST /api/chat/image/upload` | No action |

### B) Evaluation Router Endpoint Matrix (Python baseline)

| Python endpoint | Java status | Java endpoint/evidence | Executable migration task |
|---|---|---|---|
| `GET /databases/{db_id}/benchmarks/{benchmark_id}` | ❌ Missing | No benchmark-by-db API | Add benchmark detail API in `evaluation-service` |
| `DELETE /benchmarks/{benchmark_id}` | ❌ Missing | No benchmark delete API | Add benchmark delete API + cascading policy |
| `GET /databases/{db_id}/results/{task_id}` | ❌ Missing | Existing is `/api/v1/evaluation/results/{executionId}` | Add db/task-compatible query endpoint and ID mapping layer |
| `DELETE /databases/{db_id}/results/{task_id}` | ❌ Missing | No delete result by db/task API | Add result cleanup endpoint |
| `POST /databases/{db_id}/benchmarks/upload` | ❌ Missing | No upload endpoint | Add benchmark file upload + parse + validation flow |
| `GET /databases/{db_id}/benchmarks` | ❌ Missing | No benchmark list by db API | Add benchmark list API |
| `POST /databases/{db_id}/benchmarks/generate` | ❌ Missing | No benchmark generation endpoint | Add benchmark generation API |
| `POST /databases/{db_id}/run` | 🟡 Adapt | `POST /api/v1/evaluation/testcases/{id}/execute`, `/batch-execute` | Add top-level run API accepting db scope and benchmark set |
| `GET /databases/{db_id}/history` | ❌ Missing | Existing execution list has no db scope | Add db-scoped history endpoint and response schema |

### C) Actionable Execution Backlog (Prioritized)

#### Evaluation (P0 first)

- [x] P0: Implement Python-compatible `run` + `history` APIs under db scope.
- [x] P0: Add benchmark CRUD/list/detail endpoints (`benchmarks`, `benchmarks/{id}`).
- [x] P1: Add benchmark upload/generate endpoints with async task support.
- [x] P1: Add result query/delete by `db_id + task_id` compatibility contract.

#### Chat (P1/P2)

- [x] P1: Add model endpoints (`GET /models`, `POST /models/update`).
- [x] P1: Add `thread` alias compatibility layer (`/thread*` ↔ `/sessions*`).
- [x] P2: Add thread attachment APIs.
- [x] P2: Add message feedback APIs.
- [x] P2: Add image upload API.

## Risks

1. **False completion signal**: service exists but feature parity is incomplete.
2. **Behavior drift**: same endpoint name but different semantics/validation/error model.
3. **Operational inconsistency**: port/config drift causes unstable local verification and rollout delays.

## Recommended Next Execution Order

1. **Freeze and publish the Java port/config baseline** (completed in current pass).
2. **Execute P3 (chat behavior parity closure)**.
3. **Run scenario-based parity validation** (focus on high-value user paths first).
4. **Execute P4 (agent capability parity and enhancement)**.
5. **Consolidate end-to-end KBQA acceptance and rollout**.

## Current Phase Decision

Migration should be treated as **Phase: Core migrated, parity completion pending**.

This project should **not** yet claim full Python replacement until chat/agent/evaluation parity checklists are closed.

## P2 Execution Gate

- P2 implementation execution plan is documented in [CHAT_P2_EXECUTION_PLAN.md](CHAT_P2_EXECUTION_PLAN.md).
- Current status: **Implemented in `chat-service`; compile verified, runtime parity validation pending.**

## Post-P2 Execution Plan (P3 - Chat Focus)

Goal:

- Close remaining Python↔Java chat behavior gaps after P1/P2 route completion.

### P3-1: Add `/call` Compatibility Route (High Priority)

- [x] Add `POST /api/chat/call` in `chat-service` to align with Python `POST /chat/call` contract.
- [x] Map Python payload (`query`, `meta`) to existing Java agent sync path with minimal behavior drift.
- [x] Preserve compatibility response core shape (`response`, `request_id`) inside Java response envelope.

### P3-2: Behavior-Level Parity Validation (High Priority)

- Build endpoint-by-endpoint parity checklist for chat routes with focus on:
	- request/response payload shape
	- error code and message model
	- auth boundary and access control behavior
	- edge cases (empty/oversize file, invalid rating, missing thread/message)
- Run scenario-based smoke and regression tests against high-value user paths.

Current execution snapshot (2026-03-04):

- [x] Payload shape compatibility in frontend API layer: `agentApi`/`threadApi` now auto-unwrap Java `Result<T>` and remain compatible with Python raw JSON.
- [x] `/api/chat/call` raw mode error semantics aligned: `raw=true` now returns HTTP non-2xx with `detail` body on failure (instead of HTTP 200 error payload).
- [x] `/api/chat/call` success payload compatibility retained: raw body keeps `response` + `request_id`, wrapped mode keeps `Result<T>`.
- [x] First-round controller behavior smoke evidence added:
	- `chat-service/src/test/java/com/yuxi/chatservice/controller/ChatControllerBehaviorTest.java`
	- Verified cases: `/call` raw success payload, `/call` raw error HTTP status + detail, `/call` wrapped error envelope, `/models` non-admin 403 policy.
	- Test run result: **passed=5, failed=0**.
- [x] High-value six-path smoke evidence completed in this round:
	- `thread CRUD`: create/list/update/delete
	- `attachments`: upload/list/delete
	- `feedback`: submit/get
	- `image upload`
	- `agent history`
	- `agent state`
	- Executed via extended `ChatControllerBehaviorTest`; run result: **passed=10, failed=0**.
- [x] Edge-case and error-model smoke evidence completed:
	- attachment invalid upload path → 422 error mapping
	- feedback invalid rating path → 422 error mapping
	- agent history forbidden path → 403 error mapping
	- Updated run result after extension: **passed=13, failed=0**.

### P3-3: Permission and Contract Hardening (Medium Priority)

- [x] Align admin-only semantics for sensitive endpoints (`/models` and `/models/update`) with expected policy.
- [x] Verify response wrapper compatibility expectations (`Result<T>` vs Python raw JSON) and add compatibility mapping if needed.

Current implementation note:

- `chat-service` now enforces `admin/superadmin` role for `/api/chat/models` and `/api/chat/models/update` via gateway-injected `userRole` request attribute.
- `POST /api/chat/call` now supports optional `raw=true` for Python-style raw JSON output (`response`, `request_id`) while keeping default `Result<T>` envelope for existing Java contracts.
- Frontend `agentApi.simpleCall` has been aligned to call `/api/chat/call?raw=true` and safely handle both wrapped and unwrapped payloads.

### P3-4: Attachment/Image Storage Strategy Finalization (Medium Priority)

- [x] Strategy decision locked for P3: **continue local storage as temporary default**.
- [x] Runtime config guardrails have been fixed in `chat-service/src/main/resources/application.yml`:
	- `chat.attachment.storage-dir`
	- `chat.attachment.max-size-bytes`
	- `chat.attachment.allowed-extensions`
	- `chat.image.max-size-bytes`
- [x] Rollout guardrail: object storage abstraction migration is deferred to P4 backlog and should be promoted before production-scale rollout.

## P3 Acceptance Criteria

- `/call` compatibility endpoint implemented and validated.
- Chat behavior parity checklist completed with pass/fail evidence.
- Auth and error semantics documented and verified for critical endpoints.
- Storage strategy decision recorded and implementation path confirmed.

P3 status: **Closed (all acceptance criteria satisfied in current pass).**

## Phase-4 Plan (P4 - Agent Focus)

Goal:

- Complete Python→Java agent-side capability parity and strengthen KBQA核心能力。

### P4-1: Agent Parity Target Definition

- Define mandatory parity set for Python agent runtime features (routing, tool orchestration, state/checkpoint behavior).
- Freeze acceptance scenarios for agent-led KBQA paths.

Current execution snapshot (2026-03-04):

- [x] Logic-preserving alignment fix in `agent-service` sync path:
	- `AgentDubboServiceImpl.executeAgentSync` now honors request `sessionId` and `userId` when provided (fallback only when missing), avoiding prior semantic drift caused by forced random session and implicit user.
	- This keeps Java behavior closer to Python call-chain context propagation expectations without changing business logic intent.
- [x] Python `/chat/call` model-selection context propagation aligned end-to-end:
	- `chat-service` now propagates `model_provider`, `model_name`, and `model_spec` (fallback `model`) into `ExecuteAgentSyncRequest`.
	- `agent-service` now consumes provider/model context in orchestrator execution instead of always forcing default provider/model.
	- Model precedence is preserved as Python intent: `model_spec` > `model` (and `model_name` as fallback when model spec is absent in agent sync path).
- [x] Added targeted regression test:
	- `agent-service/src/test/java/com/yuxi/agentservice/dubbo/AgentDubboServiceImplExecuteSyncTest.java`
	- `chat-service/src/test/java/com/yuxi/chatservice/controller/ChatControllerBehaviorTest.java` (added model propagation assertion)
	- Test run result (targeted suites): **passed=18, failed=0**.

### P4-2: Agent Runtime Capability Closure

- Implement/align missing orchestration behaviors in `agent-service`.
- Ensure model/provider runtime expansion remains in agent layer (not chat facade).

Current execution snapshot (2026-03-04):

- [x] MCP boundary-preserving runtime wiring in `agent-service`:
	- Added `McpGatewayClient` to call `mcp-service` REST API for MCP tool discovery and execution.
	- `AgentOrchestratorService` now maps `enabled_mcps` (runtime context) to dynamic MCP tool exposure and routes MCP tool execution to `mcp-service`.
	- No MCP business logic is duplicated into `agent-service`; local tool logic remains local, MCP tool logic remains in `mcp-service`.
- [x] Runtime config guardrails retained:
	- Existing `enabled_tools` filtering for local tools remains effective.
	- MCP tool execution is constrained to MCP tools discovered from selected MCP providers (`enabled_mcps`).
- [x] Validation:
	- Compile: `mvn -pl agent-service,chat-service -am -DskipTests compile` => **BUILD SUCCESS**.
	- Targeted regression tests: **passed=18, failed=0**.

### P4-3: End-to-End KBQA Validation

- Validate full链路: knowledge-base management → retrieval → agent reasoning → answer + citations/feedback.
- Produce pass/fail evidence and remediation list.

Current execution snapshot (2026-03-04):

- [x] Executed KB semantic regression entrypoint:
	- Command: `./scripts/run-knowledge-semantic-regression.ps1`
	- First run result: **Failed** (connection refused to `http://localhost:8084`, knowledge-service not running).
	- Second run result (after starting `knowledge-service`): **Executed with retrieval-quality failure**.
		- `vectorModeCount=3/3` (retrieval path is active)
		- `catTopCount=0/3` (top-1 relevance incorrect; expected `tmp-cat.txt` for all semantic-cat queries)
		- Sample top sources: `tmp-biology.txt`, `tmp-network.txt`, `tmp-astronomy.txt`
- [x] Unblocked integration test module wiring for P4-3 execution:
	- `integration-tests/pom.xml` parent fixed to root parent (`yuxi-know-parent:1.0.0-SNAPSHOT`, `relativePath=../pom.xml`).
	- Root `pom.xml` now includes `integration-tests` module in reactor.
- [x] Executed E2E workflow validation entrypoint:
	- Command: `mvn -pl integration-tests -am -Dtest=WorkflowIT '-Dsurefire.failIfNoSpecifiedTests=false' test`
	- Result: **Failed at test-compile** due missing imports/symbols in `integration-tests` test sources (e.g. `SpringBootTest`, `DisplayName`, `WebClient`, `ObjectMapper`, Lombok/Spring config annotations not imported in test classes).

Remediation list (P4-3 closure prerequisites):

1. Fix KB retrieval relevance regression (highest priority):
	 - Review embedding/rerank/query path in `knowledge-service` to restore semantic top-1 correctness for intent-equivalent cat queries.
	 - Re-run `run-knowledge-semantic-regression.ps1` and target `catTopCount=3/3`.
2. Repair `integration-tests` source compilation baseline:
	 - Add missing imports in test classes under `integration-tests/src/test/java/**`.
	 - Re-run `WorkflowIT` after compile baseline is restored.
3. After the above fixes, rerun full P4-3 evidence set and attach pass/fail matrix for:
	 - KB retrieval correctness, agent answer path, MCP tool path, context sharing path.

## P4 Acceptance Criteria

- Agent parity target checklist is fully closed or explicitly waived with rationale.
- Core KBQA scenarios pass end-to-end validation under production-like configuration.
- Chat remains thin compatibility facade; no leakage of advanced runtime logic into chat layer.
