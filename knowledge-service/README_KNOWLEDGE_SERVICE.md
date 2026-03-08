# Knowledge Service - Implementation Complete ✅

## Overview
Knowledge Service provides comprehensive knowledge base and document management with MinIO storage integration, file processing orchestration, and content-based deduplication. Service is fully functional with REST + gRPC APIs.

## Architecture

### Entities
- **KnowledgeBase**: Core KB entity
  - Fields: dbId (UUID), name, description, kbType (lightrag/default), userId, fileCount, timestamps
  - Unique constraint: name per user

- **DocumentFile**: File metadata entity
  - Fields: fileId (UUID), dbId, fileName, filePath (MinIO), fileSize, contentType, contentHash (SHA-256), status (pending/processing/completed/failed), parserType, errorMessage, timestamps
  - Content-based deduplication via SHA-256 hash

### Repositories
- **KnowledgeBaseRepository**: JPA repository with user-specific queries
  - findByUserId, findByUserIdAndKbType (with pagination)
  - existsByNameAndUserId: Name uniqueness check
  - findByDbIdAndUserId: Ownership validation

- **DocumentFileRepository**: File metadata management
  - findByDbId, findByDbIdAndStatus (with pagination)
  - findByContentHash: Deduplication check
  - updateFileStatus: Atomic status updates

### Services
- **KnowledgeBaseService**: KB lifecycle management
  - createKnowledgeBase: Create KB with name validation
  - getKnowledgeBase, listKnowledgeBases: Retrieval with pagination
  - updateKnowledgeBase: Update name/description
  - deleteKnowledgeBase: Delete KB (TODO: cascade delete files)
  - incrementFileCount, decrementFileCount: File count tracking

- **MinioService**: Object storage abstraction
  - uploadFile: Upload to MinIO with path structure `{dbId}/{yyyy-MM-dd}/{fileId}_{fileName}`
  - uploadMultipartFile: Spring MultipartFile wrapper
  - downloadFile, deleteFile: File operations
  - calculateHash: SHA-256 hash for deduplication
  - ensureBucketExists: Auto-create bucket

- **DocumentFileService**: File processing orchestration
  - uploadFile: Validate → Hash → Upload → Save metadata → Increment count
  - listFiles: Paginated list with status filtering
  - getFile, deleteFile: File operations with KB validation
  - processDocument: Create processing task (TODO: Task Service integration)
  - updateFileStatus: Status tracking
  - File validation: Max 100MB, allowed types (PDF, DOCX, DOC, TXT, MD)

### Controllers
- **KnowledgeBaseController** (REST - 5 endpoints):
  - POST /api/knowledge/create - Create KB
  - GET /api/knowledge/list - List KBs (with pagination, kbType filter)
  - GET /api/knowledge/{dbId} - Get KB details
  - PUT /api/knowledge/{dbId} - Update KB
  - DELETE /api/knowledge/{dbId} - Delete KB

- **DocumentFileController** (REST - 5 endpoints):
  - POST /api/knowledge/files/upload - Upload file (multipart/form-data)
  - GET /api/knowledge/files - List files (with pagination, status filter)
  - GET /api/knowledge/files/{fileId} - Get file info
  - DELETE /api/knowledge/files/{fileId} - Delete file
  - POST /api/knowledge/files/process - Process document (create task)

- **KnowledgeGrpcService** (gRPC - 7 RPCs):
  - CreateKnowledgeBase: Create new KB
  - ListKnowledgeBases: Paginated list with filters
  - GetKnowledgeBase: Retrieve KB details
  - UpdateKnowledgeBase: Update KB metadata
  - DeleteKnowledgeBase: Delete KB
  - ListFiles: Paginated file list
  - DeleteFile: Remove file
  - ProcessDocument: Trigger document processing

### Configuration
- **MinioConfig**: MinIO client configuration with bucket auto-creation
- **GlobalExceptionHandler**: Comprehensive error handling including MaxUploadSizeExceededException
- **application.yml**: PostgreSQL (knowledge_schema) + MinIO + file upload limits + Nacos config

### Embedding Configuration (Vector Retrieval)
- Java service supports OpenAI-compatible embedding API and can reuse Python-side env vars.
- Priority order:
  - `KNOWLEDGE_EMBEDDING_*` (service-specific)
  - fallback to `OPENAI_API_KEY` / `OPENAI_API_BASE`
  - fallback to `SILICONFLOW_API_KEY`
- If `api-url` points to a base path such as `https://api.siliconflow.cn/v1` or `https://api.openai.com/v1`, service auto-appends `/embeddings`.
- Enable with `KNOWLEDGE_EMBEDDING_ENABLED=true`.

## Key Features

### 1. Knowledge Base Management
- User-isolated KB creation
- KB type support (lightrag, default)
- Name uniqueness per user
- File count tracking

### 2. File Upload & Storage
- MinIO object storage integration
- Organized path structure: `{dbId}/{date}/{fileId}_{filename}`
- Content-based deduplication (SHA-256)
- Max file size: 100MB
- Supported formats: PDF, DOCX, DOC, TXT, MD

### 3. File Processing
- Status tracking: pending → processing → completed/failed
- Multiple parser types: default, paddlex, mineru
- Integration point for Task Service
- Error message storage

### 4. Multi-criteria Filtering
- Filter by KB type, status
- Pagination support
- User-scoped queries

### 5. Error Handling
- File size limit enforcement
- Content type validation
- Deduplication checks
- Comprehensive exception handling

## API Examples

### REST API
```bash
# Create knowledge base
curl -X POST http://localhost:8084/api/knowledge/create \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Technical Docs",
    "description": "Technical documentation KB",
    "kbType": "lightrag",
    "userId": 1
  }'

# Upload file
curl -X POST "http://localhost:8084/api/knowledge/files/upload?dbId=xxx-xxx" \
  -F "file=@document.pdf"

# List files
curl "http://localhost:8084/api/knowledge/files?dbId=xxx-xxx&status=completed&page=1&pageSize=10"

# Process document
curl -X POST "http://localhost:8084/api/knowledge/files/process?dbId=xxx-xxx" \
  -H "Content-Type: application/json" \
  -d '{
    "fileId": "file-xxx",
    "parserType": "paddlex",
    "options": {"ocr": "true"}
  }'
```

### gRPC API
```java
// Create knowledge base
CreateKBRequest request = CreateKBRequest.newBuilder()
    .setName("Technical Docs")
    .setDescription("Technical documentation KB")
    .setKbType("lightrag")
    .setUserId(1)
    .build();
KBResponse response = knowledgeServiceStub.createKnowledgeBase(request);

// List files
ListFilesRequest listRequest = ListFilesRequest.newBuilder()
    .setDbId(dbId)
    .setPagination(PaginationRequest.newBuilder().setPage(1).setPageSize(10).build())
    .setStatus("completed")
    .build();
FilesResponse filesResponse = knowledgeServiceStub.listFiles(listRequest);
```

## MinIO Integration

### Bucket Structure
- **Bucket Name**: `yuxi-knowledge`
- **Path Pattern**: `{dbId}/{yyyy-MM-dd}/{fileId}_{originalFilename}`
- **Example**: `abc123/2026-02-02/file-xyz_document.pdf`

### Operations
- Auto-create bucket on first use
- Content-type preservation
- SHA-256 hash for deduplication
- Secure access via configured credentials

## Database Schema
```sql
-- knowledge_schema.knowledge_bases
CREATE TABLE knowledge_bases (
    db_id VARCHAR(50) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    kb_type VARCHAR(50) NOT NULL,
    user_id INTEGER NOT NULL,
    file_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    UNIQUE(name, user_id)
);

-- knowledge_schema.document_files
CREATE TABLE document_files (
    file_id VARCHAR(50) PRIMARY KEY,
    db_id VARCHAR(50) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(500) NOT NULL,
    file_size BIGINT NOT NULL,
    content_type VARCHAR(100),
    content_hash VARCHAR(64),
    status VARCHAR(20) NOT NULL,
    parser_type VARCHAR(50),
    error_message TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP
);

-- Indexes
CREATE INDEX idx_kb_user_id ON knowledge_bases(user_id);
CREATE INDEX idx_files_db_id ON document_files(db_id);
CREATE INDEX idx_files_status ON document_files(status);
CREATE INDEX idx_files_hash ON document_files(content_hash);
```

## Service Endpoints
- **HTTP Port**: 8084
- **gRPC Port**: 9004
- **Nacos**: Registered as `knowledge-service`

## Dependencies
- Spring Boot Starter Web
- Spring Boot Starter Data JPA
- Spring Boot Starter Validation
- Spring Cloud Alibaba Nacos Discovery/Config
- gRPC Spring Boot Starter
- PostgreSQL Driver
- MinIO SDK (8.5.7)
- Lombok

## Error Codes
- `KNOWLEDGE_BASE_NOT_FOUND (2001)`: Knowledge base not found
- `FILE_NOT_FOUND (2002)`: File not found
- `FILE_UPLOAD_FAILED (2003)`: File upload failed
- `FILE_PROCESSING_FAILED (2004)`: File processing failed
- `CONFLICT (409)`: Duplicate name or content hash
- `INVALID_PARAMS (422)`: Invalid parameters (size, type)
- `SYSTEM_ERROR (500)`: System error

## Future Enhancements
1. **Task Service Integration**: Replace mock task creation with actual gRPC calls
2. **Cascade Delete**: Delete all files when deleting KB
3. **File Streaming Upload**: Support large file uploads via gRPC streaming
4. **Milvus Integration**: Vector storage for embeddings
5. **Query API**: Implement QueryKnowledgeBase with RAG
6. **Build Index**: Implement BuildIndex for knowledge base indexing
7. **Virus Scanning**: Add virus scanning before upload
8. **Thumbnail Generation**: Generate previews for documents

## Testing
```bash
# Build
cd java/knowledge-service
mvn clean package

# Run
java -jar target/knowledge-service-1.0.0-SNAPSHOT.jar

# Health check
curl http://localhost:8084/actuator/health
```

## Integration Points
- **MinIO**: File storage at localhost:9000
- **PostgreSQL**: Metadata storage (knowledge_schema)
- **Task Service**: Document processing orchestration (TODO)
- **Nacos**: Service registration and configuration

## Status
✅ **COMPLETED** - Full REST + gRPC implementation with MinIO storage and file management
