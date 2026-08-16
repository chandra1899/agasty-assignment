# REST API Documentation

## Overview

The RAG system provides REST endpoints for document management, chat, and conversation management. All responses include a correlation ID for tracing and debugging.

## Response Format

All endpoints follow a standard response format:

### Success Response (2xx)
```json
{
  "success": true,
  "code": "SUCCESS",
  "data": { /* response data */ },
  "correlationId": "uuid",
  "timestamp": "2024-08-16T10:30:00"
}
```

### Error Response (4xx, 5xx)
```json
{
  "success": false,
  "code": "ERROR_CODE",
  "message": "Error description",
  "correlationId": "uuid",
  "timestamp": "2024-08-16T10:30:00"
}
```

## Common Headers

All endpoints require:
```
X-Tenant-Id: your-tenant-id
```

Optional:
```
X-Correlation-Id: correlation-id  (if not provided, auto-generated)
```

Response includes:
```
X-Correlation-Id: correlation-id
```

## Error Codes

| Code | HTTP | Description |
|------|------|-------------|
| SUCCESS | 200 | Request successful |
| VALIDATION_ERROR | 400 | Invalid input |
| RESOURCE_NOT_FOUND | 404 | Resource not found |
| FILE_TOO_LARGE | 413 | File exceeds size limit |
| INTERNAL_ERROR | 500 | Server error |
| ENDPOINT_NOT_FOUND | 404 | Endpoint not found |

---

## Document Endpoints

### Upload Document

**POST** `/api/v1/documents`

Upload a document for ingestion. Processing happens asynchronously.

**Request:**
```
Content-Type: multipart/form-data

Fields:
  - file (required): PDF, DOCX, TXT, or Markdown file (max 20MB)
  - title (optional): Document title
  - category (optional): Document category (e.g., FEES, HR, EXAM)
```

**Response:** `202 ACCEPTED`
```json
{
  "success": true,
  "code": "SUCCESS",
  "data": {
    "id": "doc-uuid",
    "status": "PROCESSING",
    "message": "Document uploaded successfully. Ingestion in progress."
  },
  "correlationId": "correlation-id"
}
```

**Errors:**
- `400 VALIDATION_ERROR` - Empty file, invalid format, missing title
- `413 FILE_TOO_LARGE` - File exceeds 20MB
- `409 CONFLICT` - Duplicate document (same content hash)

**Example:**
```bash
curl -X POST http://localhost:8080/api/v1/documents \
  -H "X-Tenant-Id: tenant-1" \
  -F "file=@policy.pdf" \
  -F "title=HR Policy" \
  -F "category=HR"
```

---

### List Documents

**GET** `/api/v1/documents?page=0&size=10`

List documents with pagination.

**Query Parameters:**
- `page` (default: 0) - Page number
- `size` (default: 10) - Results per page (max: 100)

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "id": "doc-uuid",
        "title": "HR Policy",
        "category": "HR",
        "filename": "policy.pdf",
        "fileSizeBytes": 102400,
        "status": "READY",
        "chunkCount": 12,
        "createdAt": "2024-08-16T10:00:00",
        "updatedAt": "2024-08-16T10:02:00"
      }
    ],
    "totalElements": 42,
    "totalPages": 5,
    "number": 0,
    "size": 10
  }
}
```

**Example:**
```bash
curl -X GET "http://localhost:8080/api/v1/documents?page=0&size=10" \
  -H "X-Tenant-Id: tenant-1"
```

---

### Get Document

**GET** `/api/v1/documents/{id}`

Get detailed information about a specific document.

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "id": "doc-uuid",
    "title": "HR Policy",
    "category": "HR",
    "filename": "policy.pdf",
    "fileSizeBytes": 102400,
    "status": "READY",
    "chunkCount": 12,
    "createdAt": "2024-08-16T10:00:00",
    "updatedAt": "2024-08-16T10:02:00"
  }
}
```

**Errors:**
- `404 RESOURCE_NOT_FOUND` - Document not found

**Example:**
```bash
curl -X GET "http://localhost:8080/api/v1/documents/doc-uuid" \
  -H "X-Tenant-Id: tenant-1"
```

---

### Delete Document

**DELETE** `/api/v1/documents/{id}`

Delete a document and all its associated chunks. Answers citing this document will stop being generated.

**Response:** `204 NO CONTENT`

**Errors:**
- `404 RESOURCE_NOT_FOUND` - Document not found

**Example:**
```bash
curl -X DELETE "http://localhost:8080/api/v1/documents/doc-uuid" \
  -H "X-Tenant-Id: tenant-1"
```

---

## Chat Endpoints

### Ask Question

**POST** `/api/v1/chat`

Ask a question and get an answer grounded in document content.

**Request:**
```json
{
  "question": "What is the leave policy?",
  "conversationId": "conv-uuid",  // optional
  "category": "HR"                // optional
}
```

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "conversationId": "conv-uuid",
    "answer": "Based on the HR policy document (page 2), the leave policy allows...",
    "sources": [
      {
        "documentTitle": "HR Policy",
        "pageNumber": 2,
        "snippet": "Leave entitlements are...",
        "similarityScore": 0.89
      }
    ],
    "retrievalLatencyMs": 45,
    "modelLatencyMs": 1200,
    "inputTokens": 450,
    "outputTokens": 120,
    "estimatedCost": 0.0089
  }
}
```

**Errors:**
- `400 VALIDATION_ERROR` - Empty question, question too long
- `500 INTERNAL_ERROR` - LLM or retrieval failure

**Example:**
```bash
curl -X POST http://localhost:8080/api/v1/chat \
  -H "X-Tenant-Id: tenant-1" \
  -H "Content-Type: application/json" \
  -d '{
    "question": "What is the leave policy?",
    "category": "HR"
  }'
```

---

### Get Conversation History

**GET** `/api/v1/chat/conversations/{conversationId}`

Get the full conversation history.

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "conversationId": "conv-uuid",
    "title": "Conversation",
    "messages": [
      {
        "role": "USER",
        "content": "What is the leave policy?",
        "timestamp": "2024-08-16T10:30:00"
      },
      {
        "role": "ASSISTANT",
        "content": "Based on the HR policy...",
        "timestamp": "2024-08-16T10:30:02"
      }
    ]
  }
}
```

**Errors:**
- `404 RESOURCE_NOT_FOUND` - Conversation not found

**Example:**
```bash
curl -X GET "http://localhost:8080/api/v1/chat/conversations/conv-uuid" \
  -H "X-Tenant-Id: tenant-1"
```

---

### Delete Conversation

**DELETE** `/api/v1/chat/conversations/{conversationId}`

Delete a conversation and all associated messages.

**Response:** `204 NO CONTENT`

**Errors:**
- `404 RESOURCE_NOT_FOUND` - Conversation not found

**Example:**
```bash
curl -X DELETE "http://localhost:8080/api/v1/chat/conversations/conv-uuid" \
  -H "X-Tenant-Id: tenant-1"
```

---

## Health Endpoint

### Health Check

**GET** `/api/v1/health`

Simple health check endpoint.

**Response:** `200 OK`
```json
{
  "success": true,
  "data": {
    "status": "UP",
    "service": "Document Q&A Assistant",
    "version": "1.0.0"
  }
}
```

**Example:**
```bash
curl http://localhost:8080/api/v1/health
```

---

## Correlation Tracking

Every request automatically gets a correlation ID for tracing:

**Automatic Generation:**
```bash
# Request without X-Correlation-Id
curl http://localhost:8080/api/v1/health

# Response includes auto-generated ID
X-Correlation-Id: 550e8400-e29b-41d4-a716-446655440000
```

**Manual Specification:**
```bash
# Pass your own correlation ID
curl -H "X-Correlation-Id: my-trace-id" \
     http://localhost:8080/api/v1/health

# Response returns the same ID
X-Correlation-Id: my-trace-id
```

Correlation IDs appear in all logs for request tracing:
```
2024-08-16 10:30:00 [550e8400-e29b-41d4-a716-446655440000] - Chat request received
```

---

## Rate Limiting & Throttling

Currently not implemented. Future enhancements will include:
- Per-tenant rate limits
- Per-API-key throttling
- Burst allowances for legitimate spikes

---

## Best Practices

### 1. Use Correlation IDs for Debugging
```bash
# Pass X-Correlation-Id for easier troubleshooting
curl -H "X-Correlation-Id: debug-session-1" \
     http://localhost:8080/api/v1/documents
```

### 2. Implement Exponential Backoff
```python
# If you get 5xx errors, retry with exponential backoff
for attempt in range(max_retries):
    try:
        response = requests.post(url, json=data)
        if response.status_code < 500:
            break
    except:
        wait_time = 2 ** attempt
        time.sleep(wait_time)
```

### 3. Handle Async Ingestion
```bash
# Upload returns 202 ACCEPTED, polling for status
DOC_ID=$(curl -X POST ... | jq -r '.data.id')
sleep 2
curl http://localhost:8080/api/v1/documents/$DOC_ID | jq '.data.status'
```

### 4. Store Conversation IDs
```bash
# Save conversation ID for follow-ups
CONV_ID=$(curl -X POST .../chat | jq -r '.data.conversationId')
# Use same ID for multi-turn conversations
curl -X POST .../chat -d "conversationId: $CONV_ID"
```

---

## Pagination

All list endpoints support pagination:

```bash
# Get first 10 results
curl http://localhost:8080/api/v1/documents?page=0&size=10

# Get next page
curl http://localhost:8080/api/v1/documents?page=1&size=10

# Max page size: 100
curl http://localhost:8080/api/v1/documents?page=0&size=100
```

Response includes pagination metadata:
```json
{
  "totalElements": 42,
  "totalPages": 5,
  "number": 0,
  "size": 10
}
```
