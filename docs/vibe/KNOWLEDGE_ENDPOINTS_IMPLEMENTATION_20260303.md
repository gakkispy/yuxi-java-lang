# Knowledge Endpoint Implementation Report (2026-03-03)

## Scope

Based on parity review (`KNOWLEDGE_SERVICE_PARITY_REVIEW_20260303.md`), complete missing non-lightrag Python-compatible endpoints in Java `knowledge-service` and provide actual working logic.

## Implemented Endpoints

### 1) Database Export
- `GET /api/knowledge/databases/{dbId}/export`
- Logic:
  - Validate KB ownership by `x-user-id`
  - Export KB core metadata (`db_id/name/description/kb_type/query_params/sample_questions`)
  - Export file list (`file_id/filename/status/content_type/file_size/parent_id/is_folder`)

### 2) Document Basic / Content
- `GET /api/knowledge/databases/{dbId}/documents/{docId}/basic`
- `GET /api/knowledge/databases/{dbId}/documents/{docId}/content`
- Logic:
  - `basic`: lightweight document metadata
  - `content`: reads file bytes from MinIO and returns UTF-8 content
  - folders are explicitly blocked for download/content

### 3) Folder & Move
- `POST /api/knowledge/databases/{dbId}/folders`
- `PUT /api/knowledge/databases/{dbId}/documents/{docId}/move`
- Logic:
  - folder persisted in `document_files` as first-class node (`is_folder=true`, `content_type=application/x-folder`)
  - `parent_id` relationship supported
  - move validates target parent exists and is folder

### 4) URL Ingestion
- `POST /api/knowledge/files/fetch-url`
- Logic:
  - HTTP GET remote content
  - validate non-empty response + status code
  - upload content into MinIO via existing `MinioService`
  - create `document_files` metadata record with hash

### 5) Utility Endpoints
- `GET /api/knowledge/files/supported-types`
- `POST /api/knowledge/files/markdown`
- Logic:
  - supported types endpoint returns allowed extension list
  - markdown endpoint returns UTF-8 text content as `markdown_content`

### 6) Embedding Status
- `GET /api/knowledge/embedding-models/{modelId}/status`
- `GET /api/knowledge/embedding-models/status`
- Logic:
  - active config check
  - runtime probe to embedding API (real request)
  - return availability + dimension + message

### 7) Description Generation
- `POST /api/knowledge/generate-description`
- Logic:
  - deterministic description generation based on KB name, existing description and file list
  - no new model dependency introduced

---

## Service/Data Model Changes

### Entity/DTO
- `DocumentFile`
  - added: `parentId`, `isFolder`, `markdownFilePath`
- `FileInfoDto`
  - added: `parentId`, `isFolder`, `markdownFilePath`
- `KnowledgeBase`
  - added: `shareConfig`, `additionalParams`
- `KBResponseDto`
  - added: `shareConfig`, `additionalParams`

### Repository
- `DocumentFileRepository`
  - added folder/parent query/update methods

### Service
- `DocumentFileService`
  - added methods:
    - `getDocumentBasic`
    - `getDocumentContent`
    - `createFolder`
    - `moveDocument`
    - `fetchUrlToDocument`
    - `getSupportedFileTypes`
    - `renderMarkdown`
  - enhanced parse/index chain:
    - `parseDocumentLocally` now produces markdown content, uploads markdown to MinIO, and persists `markdownFilePath`
    - `indexDocumentLocally` ensures parse step exists and indexes from markdown path when present
    - `getDocumentContent` prefers markdown path over raw file path
    - `getDocumentBasic` now includes `markdown_file_path`
- `KnowledgeBaseService`
  - added: `exportKnowledgeBase`
  - added: `listAccessibleKnowledgeBases(userId, role, departmentId)`
  - added: `updateCompatibilityConfig(dbId, userId, shareConfig, additionalParams)`
  - added share policy evaluation helpers for department-based visibility
- `KnowledgeQueryCompatService`
  - added:
    - `getEmbeddingModelStatus`
    - `getAllEmbeddingModelsStatus`

### Controllers
- `KnowledgeBaseController`
  - added `/databases/{dbId}/export`
  - enhanced compat create flow to persist `share_config` and `additional_params`
  - enhanced `/databases/accessible` to support role/department filtering via headers
- `KnowledgeDocumentCompatController`
  - added `/documents/{docId}/basic`, `/documents/{docId}/content`, `/folders`, `/documents/{docId}/move`
- new `KnowledgeUtilityCompatController`
  - added `/files/fetch-url`, `/files/supported-types`, `/files/markdown`, `/embedding-models/*`, `/generate-description`

---

## Validation

### Build
- `mvn -pl knowledge-service -DskipTests clean compile` ✅
- `mvn -pl knowledge-service -am -DskipTests compile` ✅ (continuation round)

### Smoke test (runtime)
- validated in one flow:
  - create KB
  - create folder
  - upload file
  - move file into folder
  - get basic/content
  - export DB
  - call supported-types
  - call embedding-models/status
- result summary:
  - `folderOk=true`
  - `moveOk=true`
  - `basicOk=true`
  - `contentOk=true`
  - `exportOk=true`
  - `typesOk=true`
  - `embedOk=true`

### Continuation smoke (runtime, focused)
- target scope:
  - `/databases/accessible` with `share_config.department_ids`
  - `/documents/parse` → `/documents/{docId}/basic` (`markdown_file_path`) → `/documents/{docId}/content`
  - `/documents/index`
- run result (2026-03-03):
  - `dbId=32dc02a76f8d4535b2bb220b66b4a28d`
  - `fileId=ce38f5e580fa4fbeb144daa79280dd6b`
  - `accessibleByDept=true`
  - `parseStatus=parsed`
  - `markdownPathPresent=true`
  - `contentLength=81`
  - `indexStatus=completed`
  - `indexChunkCount=1`
  - `allPassed=true`

---

## Remaining Non-endpoint Gaps

Current status after continuation:

1. Parse/index markdown pipeline: **implemented baseline parity** (parse→markdown persistence→markdown-first indexing).
2. Share/department governance: **implemented baseline parity** (`share_config` + department-based accessible listing).

Potential future hardening (optional):
- stricter URL whitelist policy for remote fetch
- richer parser routing strategies beyond current baseline conversion
- broader policy matrix for organization-level ACL models
