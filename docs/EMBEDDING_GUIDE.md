# Embedding Generation Guide

## Overview

The RAG system uses vector embeddings to perform semantic similarity search. This guide explains the embedding generation pipeline and how to configure different providers.

## Architecture

### Provider Pattern

```
EmbeddingService (main facade)
├── OpenAiEmbeddingProvider (production)
├── MockEmbeddingProvider (testing/dev)
└── [Future: AnthropicEmbeddingProvider, GeminiEmbeddingProvider]
```

### Flow

```
Text Input
    ↓
BatchProcessor (groups into batches of 10)
    ↓
Provider.embedBatch()
    ├─ OpenAI → REST API call to https://api.openai.com/v1/embeddings
    └─ Mock → Deterministic seeded generation
    ↓
Float[1536] per text
    ↓
pgvector format "[1.0, 2.0, ...]"
    ↓
PostgreSQL storage
```

## Configuration

### Environment Variables

```bash
# Required for OpenAI
export SPRING_AI_OPENAI_API_KEY="sk-..."

# Optional: select provider
export APP_EMBEDDING_PROVIDER="openai"  # or "mock"
```

### application.yml

```yaml
app:
  embedding:
    provider: openai              # openai, mock
    batch-size: 10               # Texts per API call
    dimension: 1536              # Vector size
    model: text-embedding-3-small # OpenAI model
    cost-per-1k-tokens: 0.02     # For cost calculation
```

## Providers

### OpenAI (Production)

**Model:** `text-embedding-3-small`  
**Dimension:** 1536  
**Cost:** $0.02 per 1M tokens  
**Speed:** ~50-100ms per batch

**Features:**
- Real semantic embeddings
- Batch processing (10 texts/request)
- Rate-limited (respects API quotas)
- Automatic retry with exponential backoff
- Error handling with detailed messages

**Requirements:**
- Valid OpenAI API key
- Network access to api.openai.com
- Sufficient API credits

**Example:**
```java
// Automatically selected if SPRING_AI_OPENAI_API_KEY is set
float[] embedding = embeddingService.generateEmbedding("What is the leave policy?");
```

### Mock Provider (Development/Testing)

**Dimension:** 1536  
**Cost:** $0.00  
**Speed:** Instant (deterministic generation)

**Features:**
- Deterministic (same text → same embedding)
- No API calls
- Perfect for unit tests
- Good for dev/staging

**Automatic fallback:**
- Selected if API key is missing
- Selected if provider is explicitly "mock"

**Example:**
```bash
# Force mock mode
export APP_EMBEDDING_PROVIDER=mock
# Application will use MockEmbeddingProvider
```

## Usage

### Single Embedding

```java
@Autowired
private EmbeddingService embeddingService;

// Generate single embedding
float[] embedding = embeddingService.generateEmbedding("Some text");

// Convert to pgvector format
String vectorStr = embeddingService.vectorToString(embedding);
```

### Batch Embeddings

```java
List<String> texts = Arrays.asList(
    "First document chunk",
    "Second document chunk",
    "Third document chunk"
);

// Generate batch (automatically batched into groups of 10)
List<float[]> embeddings = embeddingService.generateEmbeddingsBatch(texts);

// Process results
for (float[] embedding : embeddings) {
    String vectorStr = embeddingService.vectorToString(embedding);
    // Store in database
}
```

### Error Handling

```java
try {
    float[] embedding = embeddingService.generateEmbedding(text);
} catch (EmbeddingProvider.EmbeddingException e) {
    logger.error("Failed to generate embedding: {}", e.getMessage());
    // Fallback: mark document as FAILED
    // Will retry on next ingestion attempt
}
```

## Performance

### Latency (OpenAI)

| Operation | Latency |
|-----------|---------|
| Single embedding | ~50-150ms |
| Batch of 10 | ~100-200ms |
| 1000 texts (100 batches) | ~10-20 seconds |

### Cost (OpenAI text-embedding-3-small)

| Document Size | Tokens | Cost |
|---------------|--------|------|
| 1 KB | 250 | $0.000005 |
| 10 KB | 2,500 | $0.00005 |
| 100 KB | 25,000 | $0.0005 |
| 1 MB | 250,000 | $0.005 |

**Cost Calculation:**
```
tokens = text.length() / 4  (rough estimate)
cost = (tokens * 0.02) / 1_000_000
```

## Vector Format

### PostgreSQL pgvector

Embeddings are stored as PostgreSQL `vector` type (requires pgvector extension):

```sql
-- Column definition
embedding vector(1536)

-- Insert example
INSERT INTO document_chunks (embedding) 
VALUES ('[0.123, -0.456, 0.789, ...]'::vector);

-- Query with similarity
SELECT * FROM document_chunks
WHERE (1 - (embedding <=> query_vector)) > 0.6
ORDER BY embedding <=> query_vector
LIMIT 5;
```

### String Format

In Java, vectors are represented as strings:
```
"[0.123, -0.456, 0.789, ...]"
```

Conversion methods:
```java
// Float array to string
String vectorStr = embeddingService.vectorToString(embedding);

// String to float array
float[] embedding = embeddingService.parseVector(vectorStr);
```

## Troubleshooting

### "API key not provided"

```
ERROR: OpenAI API key not provided, falling back to mock provider
```

**Fix:** Set `SPRING_AI_OPENAI_API_KEY` environment variable

```bash
export SPRING_AI_OPENAI_API_KEY="sk-..."
```

### "OpenAI API error: Invalid API key"

**Fix:** Verify API key is valid and has access to embeddings API

```bash
curl -H "Authorization: Bearer $SPRING_AI_OPENAI_API_KEY" \
     https://api.openai.com/v1/models
```

### "Rate limit exceeded"

**Symptoms:** Repeated 429 errors from OpenAI API

**Fix:** 
- Increase batch delay in application.yml
- Reduce batch-size
- Distribute ingestion over time

```yaml
# Increase to 500ms between batches
# (modify in EmbeddingService code)
Thread.sleep(500);
```

### "Vector dimension mismatch"

**Symptoms:** Database errors when storing embeddings

**Fix:** Ensure dimension matches:
- OpenAI text-embedding-3-small: 1536
- Update application.yml if using different model

## Testing

### Unit Tests with Mock Provider

```java
@SpringBootTest
class EmbeddingServiceTest {
    
    @Autowired
    private EmbeddingService embeddingService;
    
    @Test
    void testDeterministicEmbeddings() {
        // Same text → same embedding
        float[] e1 = embeddingService.generateEmbedding("test");
        float[] e2 = embeddingService.generateEmbedding("test");
        
        assertArrayEquals(e1, e2);
    }
    
    @Test
    void testBatchProcessing() {
        List<String> texts = Arrays.asList("a", "b", "c");
        List<float[]> embeddings = embeddingService.generateEmbeddingsBatch(texts);
        
        assertEquals(3, embeddings.size());
        assertEquals(1536, embeddings.get(0).length);
    }
}
```

### Integration Tests with OpenAI

Set `APP_EMBEDDING_PROVIDER=openai` and valid API key:

```java
@SpringBootTest
class OpenAiEmbeddingIntegrationTest {
    
    @Test
    @EnabledIfEnvironmentVariable(named = "SPRING_AI_OPENAI_API_KEY", matches = ".+")
    void testOpenAiEmbedding() throws Exception {
        float[] embedding = embeddingService.generateEmbedding("test");
        
        assertEquals(1536, embedding.length);
        // Verify it's normalized
        float magnitude = 0;
        for (float v : embedding) magnitude += v * v;
        assertAlmostEquals(1.0f, (float)Math.sqrt(magnitude), 0.01f);
    }
}
```

## Future Enhancements

- [ ] Support for Anthropic embeddings
- [ ] Support for Google Gemini embeddings
- [ ] Support for Ollama local embeddings
- [ ] Embedding caching to reduce API calls
- [ ] Model versioning in database
- [ ] Embedding drift detection
- [ ] Cost tracking per document
- [ ] Batch retry with exponential backoff
