# Document Q&A Assistant (RAG)

A Retrieval-Augmented Generation (RAG) backend service for ingesting documents and answering natural language questions with proper citations.

## Quick Start

### Prerequisites
- Docker & Docker Compose
- Java 21+
- Maven 3.9+

### Run in Under 5 Minutes

1. **Clone and setup:**
   ```bash
   cd document-qa
   ```

2. **Copy environment file:**
   ```bash
   cp .env.example .env
   # Edit .env and add your OPENAI_API_KEY or ANTHROPIC_API_KEY
   ```

3. **Start services:**
   ```bash
   docker-compose up --build
   ```

4. **Verify:**
   ```bash
   curl http://localhost:8080/api/v1/health
   ```

The application will be ready at `http://localhost:8080` after ~30 seconds.

## Project Structure

```
document-qa/
├── src/
│   ├── main/
│   │   ├── java/com/rag/
│   │   │   ├── controller/        # REST endpoints
│   │   │   ├── service/           # Business logic
│   │   │   ├── repository/        # Data access
│   │   │   ├── entity/            # JPA entities
│   │   │   ├── config/            # Spring configuration
│   │   │   └── util/              # Utilities
│   │   └── resources/
│   │       ├── application.yml    # Configuration
│   │       └── db/migration/      # Flyway migrations
│   └── test/                      # Tests
├── pom.xml                        # Maven dependencies
├── Dockerfile                     # Docker build
├── docker-compose.yml             # Local dev environment
└── README.md                      # This file
```

## Tech Stack

- **Framework:** Spring Boot 4.x + Spring AI 2.x
- **Language:** Java 21
- **Database:** PostgreSQL 16+ with pgvector
- **Migrations:** Flyway
- **LLM:** OpenAI, Anthropic, Gemini, or Ollama (configurable)
- **Async:** Spring @Async with bounded thread pool
- **Testing:** JUnit 5, Testcontainers, Mockito

## Configuration

### Environment Variables

See `.env.example` for all available options. Key variables:

- `OPENAI_API_KEY` - OpenAI API key
- `ANTHROPIC_API_KEY` - Anthropic API key
- `APP_LLM_PROVIDER` - Which provider to use (openai, anthropic, etc.)
- `APP_CHUNK_SIZE` - Tokens per chunk (default: 512)
- `APP_SIMILARITY_THRESHOLD` - Similarity cutoff for retrieval (default: 0.6)

### application.yml

Main configuration in `src/main/resources/application.yml`. Covers:
- Database connection pooling
- JPA/Hibernate settings
- Spring AI provider config
- Async executor settings
- Logging levels
- Custom app settings (chunking, embedding, retrieval)

## API Endpoints

### Document Management

- `POST /api/v1/documents` - Upload a document
  - Returns: `202 ACCEPTED` with document ID and PROCESSING status
  - Async ingestion pipeline starts immediately
  
- `GET /api/v1/documents?page=0&size=10` - List documents (paginated)
  
- `GET /api/v1/documents/{id}` - Document details with chunk count
  
- `DELETE /api/v1/documents/{id}` - Delete document (cascades to chunks)

### Chat & Conversations

- `POST /api/v1/chat` - Ask a question (non-streaming)
  - Request: `{ "question": "...", "conversationId": "...", "category": "..." }`
  - Returns: Answer with sources, metrics (latency, tokens, cost)
  - Creates new conversation if conversationId omitted
  
- `GET /api/v1/chat/conversations/{conversationId}` - Get full conversation history
  - Returns: All messages with timestamps
  
- `DELETE /api/v1/chat/conversations/{conversationId}` - Delete conversation

### System

- `GET /actuator/health` - Health check
- `GET /api/v1/health` - Simple health endpoint

### Headers

All endpoints require:
- `X-Tenant-Id` - Tenant identifier for multi-tenancy isolation

## Architecture

### Ingestion Pipeline

1. **Upload** → Document stored with PROCESSING status
2. **Text Extraction** → Extract text with page numbers
3. **Chunking** → Split text into overlapping chunks
4. **Embedding** → Generate embeddings in batches
5. **Persistence** → Store chunks + embeddings in single transaction
6. **Status Update** → Mark as READY or FAILED

### Retrieval & Chat Pipeline

**Chat Request Flow:**

1. **Query Embedding** → Generate embedding for user question
2. **Vector Search** → Find top-K chunks by cosine similarity (DB-level filtering)
3. **Threshold Check** → Apply similarity threshold at DB level
4. **Grounding Gate** → If no chunk clears threshold, return refusal WITHOUT LLM call
5. **Conversation Context** → Load last N turns (capped by token budget)
6. **Prompt Assembly** → Build system + user prompt with grounded context
7. **LLM Call** → Call model with context-only instructions
8. **Source Persistence** → Save message + citations to database
9. **Response** → Return answer with:
   - Top sources (document, page, snippet, similarity score)
   - Metrics (retrieval latency, model latency, token counts, cost)
   - Conversation ID for follow-ups

**Key Design Decisions:**

- **No hallucination path** — No chunks above threshold = immediate refusal (no LLM call)
- **DB-level retrieval** — Similarity filtering at Postgres level, not Java
- **Single transaction** — Chat message + sources saved atomically
- **Token budgeting** — Conversation memory capped by token count, not turn count
- **Citation tracking** → Every claim traceable to a specific chunk/page

## Chunking Strategy

*(To be documented after implementation)*

- **Size:** 512 tokens (configurable)
- **Overlap:** 50 tokens (configurable)
- **Justification:** [Will explain choice and alternatives]

## Embedding Generation

### Provider System

The RAG system supports pluggable embedding providers:

- **OpenAI** (default) — Production embeddings
  - Model: `text-embedding-3-small`
  - Dimension: 1536
  - Cost: $0.02 per 1M tokens
  - Latency: ~100-200ms per batch of 10

- **Mock** (testing) — Deterministic & free
  - Dimension: 1536
  - Cost: $0.00
  - Speed: Instant
  - Use: Development, testing, CI/CD

### Configuration

```yaml
app:
  embedding:
    provider: openai              # or "mock"
    batch-size: 10               # Texts per API call
    model: text-embedding-3-small
    cost-per-1k-tokens: 0.02
```

### Automatic Fallback

If `OPENAI_API_KEY` is missing or invalid:
```
→ Automatically falls back to mock provider
→ Logs warning but continues operating
→ Perfect for local development without API key
```

### Cost Tracking

Estimated cost calculated per request:
```
tokens = text.length() / 4
cost = (tokens * cost_per_1k_tokens) / 1_000_000
```

See [Embedding Guide](docs/EMBEDDING_GUIDE.md) for detailed configuration and troubleshooting.

## Similarity Threshold

*(To be determined)*

- **Current Setting:** 0.6 cosine similarity
- **How Determined:** [Will document testing/tuning process]

## Testing

### Run All Tests
```bash
mvn test
```

### Run Specific Test Class
```bash
mvn test -Dtest=DocumentServiceTest
```

### Coverage Report
```bash
mvn test jacoco:report
# View: target/site/jacoco/index.html
```

### Test Categories

- **Unit Tests** - Chunking, utility functions
- **Integration Tests** - Testcontainers + real pgvector
- **E2E Tests** - Full pipeline with mocked LLM

## Known Limitations

*(To be filled after development)*

- [Limitation 1]
- [Limitation 2]
- [What we'd do with 2 more weeks]

## Surprising Discoveries

*(To be filled after development)*

## Development

### Local Development Without Docker

```bash
# Start PostgreSQL locally
# Update application.yml datasource URL to localhost:5432

# Build
mvn clean package

# Run
mvn spring-boot:run
```

### Enable Debug Logging

```bash
export LOG_LEVEL=DEBUG
mvn spring-boot:run
```

### Database Migrations

Flyway runs automatically on startup. To create a new migration:

```bash
# Create: src/main/resources/db/migration/V2__your_migration.sql
```

## Troubleshooting

### PostgreSQL Connection Refused
```bash
# Check if postgres container is running
docker ps | grep postgres

# Check logs
docker logs rag_postgres
```

### API Key Not Recognized
```bash
# Verify .env file
cat .env

# Recreate if needed
docker-compose down -v
docker-compose up --build
```

### Vector Index Errors
```bash
# Drop and recreate index
docker exec -it rag_postgres psql -U postgres -d rag_db \
  -c "DROP INDEX IF EXISTS idx_chunks_embedding_ivfflat;"
```

## Deployment

*(To be documented)*

## License

Internal use only.

## Contact

kusum.kumar@prosperr.io
