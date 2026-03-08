# Knowledge-Service Parity Review (2026-03-03)

Scope: align Java `knowledge-service` with Python `Yuxi-Know/src/knowledge` + `server/routers/knowledge_router.py`.

Exclusion: `lightrag` capability intentionally excluded per requirement.

## 1) Already implemented in Java knowledge-service

- Database lifecycle (`/api/knowledge/databases*`): create/list/get/update/delete, accessible list, stats/types.
- Document compatibility routes:
  - list/add/parse/index/get/delete/download
  - query/query-test/query-params/sample-questions
- Milvus vector indexing + retrieval path:
  - local sync indexing fallback (without task provider)
  - vector-first query with metadata fallback
  - Milvus DB binding support in search param and client connect

## 2) Python capabilities not yet implemented in Java knowledge-service

### A. Knowledge router endpoints missing

1. `/api/knowledge/databases/{db_id}/export`
   - Python has export payload endpoint.
   - Java missing equivalent export API.

2. `/api/knowledge/databases/{db_id}/documents/{doc_id}/basic`
   - Python has lightweight/basic metadata endpoint.
   - Java only has full `get` endpoint.

3. `/api/knowledge/databases/{db_id}/documents/{doc_id}/content`
   - Python can read parsed markdown/content.
   - Java missing parsed-content retrieval API.

4. Folder/file-tree management
   - `/api/knowledge/databases/{db_id}/folders`
   - `/api/knowledge/databases/{db_id}/documents/{doc_id}/move`
   - Java currently has no folder tree model / move operation.

5. URL ingestion helper
   - `/api/knowledge/files/fetch-url`
   - Python supports URL fetch + whitelist + minio archive + hash dedup.
   - Java currently supports file upload only.

6. Utility endpoints
   - `/api/knowledge/files/supported-types`
   - `/api/knowledge/files/markdown`
   - Java has validation in service but no explicit utility endpoints.

7. Embedding model status checks
   - `/api/knowledge/embedding-models/{model_id}/status`
   - `/api/knowledge/embedding-models/status`
   - Java lacks runtime embedding model health-check API.

8. AI description generation
   - `/api/knowledge/generate-description`
   - Python uses LLM to generate KB tool description for agent selection.
   - Java missing endpoint.

### B. Capability-level gaps (beyond endpoint count)

1. Rich parse pipeline parity
   - Python supports URL/file parsing pipelines with parser variants and markdown persistence flows.
   - Java currently uses simplified text decode + chunking (works, but not fully equivalent quality/features).

2. Share/dept access governance depth
   - Python manager supports `share_config`, dept-based accessibility checks.
   - Java has `accessible` endpoint compatibility but lacks full share/dept policy model parity.

## 3) Graph orchestration question (for Agent RAG)

Conclusion: **Yes, graph orchestration is agent-facing retrieval capability** (not just storage admin).

Evidence in Python:
- Agent tools call graph query directly (`query_knowledge_graph` -> `graph_base.query_node`).
- KB tools are dynamically exposed to agents via `knowledge_base.get_retrievers()`.
- Graph router provides unified subgraph/labels/stats and upload-graph indexing workflows.

## 4) If not fully implemented yet, where should it live in Java?

Recommended placement:

1. **Graph orchestration core**: `graph-service`
   - Own Neo4j graph build/query/index orchestration and graph retrieval APIs.
   - Keep graph-domain logic isolated from document CRUD.

2. **Knowledge-service responsibilities**
   - Keep KB/document lifecycle + vector indexing/query.
   - Add lightweight bridge fields/events (e.g., graph build status references), not heavy graph algorithms.

3. **Agent-facing assembly layer**: `agent-service`
   - Compose hybrid retrieval plan (vector KB + graph subgraph) for tool calls.
   - Implement policy and routing rules (when call graph, when call vector, when blend).

4. **Cross-service contract**
   - Add explicit RPC/REST contract:
     - `RetrieveContextRequest { query, kbId, mode(vector|graph|hybrid), topK }`
     - `RetrieveContextResponse { vectorHits, graphTriples, mergedContext, trace }`

Why this layout is best:
- Avoid coupling graph-specific complexity into `knowledge-service`.
- Reuse existing `graph-service` boundary.
- Keep agent orchestration in the service that already handles tool/runtime strategy (`agent-service`).

## 5) Suggested implementation priority (excluding lightrag)

P0:
1. `documents/{id}/content`
2. `files/fetch-url`
3. `embedding-models/status`

P1:
4. folder/move API
5. `generate-description`
6. `databases/{id}/export`

P2:
7. rich parser parity improvements and governance parity details
