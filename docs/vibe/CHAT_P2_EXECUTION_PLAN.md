# Chat P2 Execution Plan (Java)

## Goal

Implement remaining Chat parity items after P1, while keeping architecture decision unchanged:

- `chat-service` stays as frontend-facing compatibility/API facade.
- Advanced model/provider runtime capability remains in `agent-service`.

## Scope (P2 Only)

1. Thread attachments
   - `POST /api/chat/thread/{threadId}/attachments`
   - `GET /api/chat/thread/{threadId}/attachments`
   - `DELETE /api/chat/thread/{threadId}/attachments/{fileId}`
2. Message feedback
   - `POST /api/chat/message/{messageId}/feedback`
   - `GET /api/chat/message/{messageId}/feedback`
3. Image upload
   - `POST /api/chat/image/upload`

Out of scope:

- Full Python multi-provider runtime parity in `chat-service`
- Agent orchestration redesign
- Evaluation domain changes

## Contract Baseline

Python reference:

- `Yuxi-Know/server/routers/chat_router.py`

Java target service:

- `chat-service`

Compatibility principles:

- Prefer Python-compatible route shape and key field names.
- Keep existing Java auth flow (`@RequestAttribute("userId")`).
- Keep current `Result<T>` envelope style unless endpoint already streams/files.

## Data Model Plan

## 1) Thread attachments

New table suggestion: `chat_thread_attachments`

- `id` (PK, bigint)
- `file_id` (string, unique)
- `thread_id` (string, indexed)
- `user_id` (int, indexed)
- `file_name` (string)
- `file_type` (string, nullable)
- `file_size` (bigint)
- `status` (string: uploaded/parsed/failed)
- `storage_path` (string)
- `truncated` (boolean)
- `created_at`, `updated_at`

Return model alignment:

- Attachment item: `file_id`, `file_name`, `file_type`, `file_size`, `status`, `uploaded_at`, `truncated`
- List payload includes `limits` (`allowed_extensions`, `max_size_bytes`)

## 2) Message feedback

New table suggestion: `chat_message_feedback`

- `id` (PK, bigint)
- `message_id` (bigint, indexed)
- `user_id` (int, indexed)
- `rating` (string: like/dislike)
- `reason` (string, nullable)
- `created_at`

Constraints:

- One feedback record per `(message_id, user_id)` (upsert semantics).

## 3) Image upload

Storage strategy:

- Phase-1: local or existing object storage abstraction (follow current deployment default).
- Persist minimal metadata needed for response + downstream referencing.

## Implementation Tasks

## A. API + DTO

- Add DTOs for:
  - `AttachmentResponse`, `AttachmentLimits`, `AttachmentListResponse`
  - `MessageFeedbackRequest`, `MessageFeedbackResponse`
  - `ImageUploadResponse` (URL / file id / mime / size)
- Add controller routes in `ChatController` for all P2 endpoints.

## B. Domain + Repository

- Add JPA entities and repositories:
  - `ChatThreadAttachment`, `ChatMessageFeedback`
- Add indexes and uniqueness constraints.

## C. Service layer

- `AttachmentService`
  - validate thread ownership (`threadId + userId`)
  - validate extension and file size
  - store file and persist metadata
  - list and delete APIs
- `FeedbackService`
  - validate message ownership/access
  - upsert feedback
  - query feedback
- `ImageService`
  - validate mime/size
  - upload and return reference

## D. Config

Add configurable limits in `chat-service` config:

- `chat.attachment.allowed-extensions`
- `chat.attachment.max-size-bytes`
- `chat.image.max-size-bytes`

## E. Verification

1. Compile
   - `mvn -pl chat-service -am -DskipTests compile`
2. Endpoint smoke (authenticated)
   - attachment upload/list/delete success + unauthorized cases
   - feedback write/read success + invalid rating rejection
   - image upload success + oversize rejection
3. Regression
   - Existing P1 endpoints (`/models*`, `/thread*`) remain unchanged.

## Acceptance Criteria

- All six P2 endpoints are available and pass happy-path + auth/error smoke tests.
- Thread attachment/file operations are user-isolated.
- Feedback is persisted and queryable per message.
- Image upload returns stable reference for frontend usage.
- No regression on existing session/agent/model endpoints.

## Rollback Plan

- Keep P2 schema changes isolated to new tables.
- Feature toggle (optional) for image upload and attachment APIs.
- If rollback is required:
  - disable P2 routes by config flag
  - keep tables (no data loss), stop writes

## Execution Gate

Status: **P2 implementation completed in `chat-service`; compile verification passed, runtime smoke pending execution.**
