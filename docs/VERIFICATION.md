# RAG Assignment Implementation Verification

## Requirement Checklist

### Functional Requirements (FR)

- [ ] **FR-1: Document Upload**
  - POST /api/v1/documents accepts multipart file
  - Supported types: PDF, DOCX, TXT, Markdown
  - Max 20MB enforcement
  - Returns 202 ACCEPTED with document ID
  - Status: PROCESSING
  - Optional fields: title, category

- [ ] **FR-2: Ingestion Pipeline**
  - Extract text with page/section positions preserved
  - Chunk text (user choice documented in README)
  - Generate embeddings in batches
  - Write chunks + embeddings in single transaction
  - Update document status to READY or FAILED
  - Re-uploading same file (SHA-256) prevention

- [ ] **FR-3: Document Management**
  - GET /api/v1/documents (paginated list)
  - GET /api/v1/documents/{id} (detail)
  - DELETE /api/v1/documents/{id} (cascades to chunks)
  - Answers stop citing deleted documents

- [ ] **FR-4: Ask Question (Non-Streaming)**
  - POST /api/v1/chat with conversationId, question, category
  - Retrieve top-K chunks by cosine similarity
  - Apply similarity threshold
  - Build prompt from context
  - Return answer with sources array
  - Include: doc title, page, similarity score, snippet

- [ ] **FR-5: Streaming**
  - POST /api/v1/chat/stream returns Server-Sent Events
  - Sources emitted as distinct terminal event
  - Client disconnect cancels upstream call

- [ ] **FR-6: Grounding & Refusal**
  - System prompt instructs model to answer only from context
  - No chunk above threshold → return "not found" WITHOUT LLM call
  - All factual claims traceable to source

- [ ] **FR-7: Conversation Memory**
  - Store conversation turns in Postgres
  - Include last N turns in prompt (default 6)
  - GET /api/v1/conversations/{id} returns full history
  - Cap history by token budget, not just turn count

- [ ] **FR-8: Multi-Tenancy**
  - Every request carries X-Tenant-Id header
  - Documents, chunks, conversations scoped by tenant
  - Tenant A cannot retrieve Tenant B's chunks

- [ ] **FR-9: Observability**
  - Structured logs with request/correlation ID
  - Per-request metrics: retrieval latency, model latency, token counts, cost
  - GET /actuator/health reports DB and model provider status

### Non-Functional Requirements (NFR)

- [ ] **NFR-1: Performance**
  - Retrieval (embed query + vector search) < 500ms for 200 documents
  
- [ ] **NFR-2: Streaming Latency**
  - First streamed token to client < 3 seconds

- [ ] **NFR-3: Async Ingestion**
  - 50-page PDF ingestion doesn't block HTTP threads
  - Virtual threads or bounded queue used

- [ ] **NFR-4: Provider Resilience**
  - Model provider failures return 503 with clean message
  - Retry with exponential backoff and circuit breaker

- [ ] **NFR-5: Security**
  - No secrets, PII, or full document text in logs

- [ ] **NFR-6: Vector Index**
  - HNSW or IVFFlat index exists on embedding column
  - Sequential scan on vector table is a fail

### Testing Requirements

- [ ] Unit tests on chunking logic (boundary cases)
- [ ] Integration tests with Testcontainers + real pgvector
- [ ] Model provider mocked/stubbed in tests
- [ ] Tests pass with no API key set
- [ ] At least one tenant isolation test
- [ ] At least one refusal path test
- [ ] Minimum 60% line coverage on service classes

### README Requirements

- [ ] How to run in under 5 minutes from clean clone
- [ ] Architecture diagram or clear description of ingestion and query paths
- [ ] Chunking strategy and justification
- [ ] Embedding model, dimensions, and cost per 1000 pages
- [ ] Similarity threshold and how it was determined
- [ ] Known limitations and what you'd do with 2 more weeks
- [ ] One thing that surprised you

### Automatic Fails

- [ ] No committed API keys or credentials
- [ ] No tenant isolation breaches
- [ ] No ddl-auto (must use Flyway migrations)
- [ ] No full document text pasted into prompt

### Tech Stack (Non-negotiable)

- [ ] Java 21 (LTS)
- [ ] Spring Boot 4.x
- [ ] Spring AI 2.x (or equivalent embedding integration)
- [ ] PostgreSQL 16+ with pgvector
- [ ] Flyway migrations (no ddl-auto)
- [ ] Docker Compose for local dev
- [ ] Any LLM provider (swappable via config, not code)

### Stretch Goals (Bonus, max +10)

- [ ] Hybrid search (vector + Postgres full-text)
- [ ] Re-ranking before prompt assembly
- [ ] Query rewriting (expand follow-up into standalone query)
- [ ] Retrieval exposed as MCP tool
- [ ] Evaluation harness with golden QA set

---

## Verification Process

### 1. Code & Configuration Check
```bash
# Verify no hardcoded API keys
grep -r "sk-\|Bearer\|apikey" src/ --include="*.java" --include="*.yml"

# Verify Flyway migrations exist
ls -la src/main/resources/db/migration/

# Verify pgvector index defined in migrations
grep -A 5 "ivfflat\|hnsw" src/main/resources/db/migration/

# Verify Spring AI configuration
grep -A 10 "spring.ai" src/main/resources/application.yml
```

### 2. Compilation & Tests
```bash
# Clean build
mvn clean package -DskipTests

# Run all tests
mvn clean test

# Check coverage
mvn jacoco:report

# View coverage report
open target/site/jacoco/index.html
```

### 3. Local Deployment
```bash
# Start services
docker-compose up --build

# Wait for startup
sleep 10

# Health check
curl http://localhost:8080/api/v1/health
```

### 4. API Testing

#### Document Upload
```bash
curl -X POST http://localhost:8080/api/v1/documents \
  -H "X-Tenant-Id: tenant-1" \
  -F "file=@test-doc.pdf" \
  -F "title=Test Document" \
  -F "category=FEES"
# Expected: 202 ACCEPTED with document ID
```

#### Document List
```bash
curl http://localhost:8080/api/v1/documents?page=0&size=10 \
  -H "X-Tenant-Id: tenant-1"
# Expected: 200 OK with paginated results
```

#### Ask Question
```bash
curl -X POST http://localhost:8080/api/v1/chat \
  -H "X-Tenant-Id: tenant-1" \
  -H "Content-Type: application/json" \
  -d '{
    "question": "What is the leave policy?",
    "category": "HR"
  }'
# Expected: 200 OK with answer and sources
```

#### Conversation History
```bash
curl http://localhost:8080/api/v1/chat/conversations/{conversationId} \
  -H "X-Tenant-Id: tenant-1"
# Expected: 200 OK with message history
```

### 5. Multi-Tenancy Test
```bash
# Upload to tenant-1
curl -X POST http://localhost:8080/api/v1/documents \
  -H "X-Tenant-Id: tenant-1" \
  -F "file=@doc1.pdf"

# List for tenant-2 (should be empty)
curl http://localhost:8080/api/v1/documents \
  -H "X-Tenant-Id: tenant-2"
# Expected: Empty list, not tenant-1's documents
```

### 6. Grounding Test
```bash
# Upload document with specific content
# Ask question about content not in document
# Expected: "I couldn't find relevant information..." (NO LLM CALL)

# Ask about content in document
# Expected: Answer with citations
```

### 7. Database Verification
```sql
-- Check migrations applied
SELECT * FROM flyway_schema_history;

-- Check vector index
\d document_chunks
-- Should show ivfflat or hnsw index

-- Check tenant scoping
SELECT DISTINCT tenant_id FROM documents;
```

### 8. Performance Check
```bash
# Time a retrieval request (should be < 500ms)
time curl -X POST http://localhost:8080/api/v1/chat \
  -H "X-Tenant-Id: tenant-1" \
  -H "Content-Type: application/json" \
  -d '{"question": "test"}'
```

### 9. Error Handling
```bash
# Empty file upload
curl -X POST http://localhost:8080/api/v1/documents \
  -H "X-Tenant-Id: tenant-1" \
  -F "file=@empty.txt"
# Expected: 400 VALIDATION_ERROR

# Missing tenant header
curl http://localhost:8080/api/v1/documents
# Expected: 400 error

# Non-existent document
curl http://localhost:8080/api/v1/documents/nonexistent \
  -H "X-Tenant-Id: tenant-1"
# Expected: 404 NOT_FOUND
```

### 10. Documentation Check
- [ ] README.md exists and is complete
- [ ] docs/API.md has endpoint documentation
- [ ] docs/EMBEDDING_GUIDE.md explains embedding configuration
- [ ] Architecture section explains pipelines
- [ ] Chunking strategy documented and justified
- [ ] Embedding model specs and cost documented
- [ ] Similarity threshold explained
- [ ] Known limitations listed
- [ ] One surprising discovery documented

---

## Scoring Breakdown (100 points)

- [ ] **It runs (10):** Clean clone → docker compose up → working demo
- [ ] **Ingestion (15):** Async, idempotent, batched, status transitions, page numbers
- [ ] **Retrieval (15):** Chunking, metadata filtering at DB, threshold, vector index
- [ ] **Grounding (15):** Citations, refuses hallucinations, no ungrounded content
- [ ] **Streaming (10):** Token-by-token SSE, clean termination, cancel on disconnect
- [ ] **Data model (10):** Migrations, constraints, cascade, tenant scoping
- [ ] **Testing (10):** Testcontainers, isolation, refusal, 60%+ coverage
- [ ] **Error handling (5):** No stack traces, retries, circuit breaker
- [ ] **Observability (5):** Correlation IDs, metrics, health check
- [ ] **README (5):** Extensible without questions

---

## Automatic Fails (Resets Score to 0)

- [ ] Committed API key or credentials found
- [ ] Tenant isolation breach reproducible
- [ ] ddl-auto in place of Flyway migrations
- [ ] Full document text pasted into prompt instead of retrieval

---

## Sign-Off

All requirements verified: **[ ]**
Date verified: **[ ]**
Verifier: **[ ]**
