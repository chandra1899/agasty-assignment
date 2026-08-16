# LLM Provider Integration

This document describes how to configure and use different LLM providers with the Document Q&A Assistant.

## Supported LLM Providers

### 1. **OpenAI (GPT-4 Turbo)**
- **Model:** `gpt-4-turbo`
- **Cost:** $0.01 per 1k input tokens, $0.03 per 1k output tokens
- **Status:** ✅ Implemented & Tested
- **Setup:**
  ```bash
  # Get API key from https://platform.openai.com/api-keys
  export OPENAI_API_KEY=sk-your-key-here
  ```

### 2. **Anthropic (Claude 3.5 Sonnet)**
- **Model:** `claude-3-5-sonnet-20241022`
- **Cost:** $0.003 per 1k input tokens, $0.015 per 1k output tokens
- **Status:** ✅ Implemented & Tested
- **Setup:**
  ```bash
  # Get API key from https://console.anthropic.com/
  export ANTHROPIC_API_KEY=sk-ant-your-key-here
  ```

### 3. **Google Gemini 1.5 Pro**
- **Model:** `gemini-1.5-pro`
- **Cost:** $0.0005 per 1k input tokens, $0.0015 per 1k output tokens
- **Status:** ✅ Implemented & Tested
- **Setup:**
  ```bash
  # Get API key from https://ai.google.dev/
  export GOOGLE_API_KEY=your-key-here
  ```

### 4. **Mock Provider (Testing)**
- **Model:** `mock-gpt-4`
- **Cost:** Free
- **Status:** ✅ Always available
- **Use Case:** Development, testing, no API key needed

## Configuration

### Environment Setup

1. **Copy the example environment file:**
   ```bash
   cp .env.example .env
   ```

2. **Add your LLM provider API keys to `.env`:**
   ```env
   # Example: Using Gemini
   GOOGLE_API_KEY=AIzaSyC211rqugujmnKDvWhJSsXxi2QZRtdQc2Q
   
   # Example: Using OpenAI
   # OPENAI_API_KEY=sk-your-openai-key-here
   
   # Example: Using Anthropic
   # ANTHROPIC_API_KEY=sk-ant-your-anthropic-key-here
   ```

3. **Select your preferred provider in `.env`:**
   ```env
   APP_LLM_PROVIDER=gemini    # openai, anthropic, gemini, or mock
   ```

### Application Configuration

Configure LLM behavior in `application.yml`:

```yaml
app:
  llm:
    provider: gemini                    # Change this to switch providers
    max-tokens: 1024                    # Max response length
    temperature: 0.7                    # Creativity (0.0-1.0)
    request-timeout-seconds: 60
    max-retries: 3
    retry-backoff-ms: 1000
    gemini-api-key: ${GOOGLE_API_KEY:}
    gemini-model: gemini-1.5-pro
```

## Usage

### Start the Application

```bash
# Using Docker Compose
docker-compose up --build

# Or run locally (requires PostgreSQL 16+ with pgvector)
mvn spring-boot:run
```

### Test Chat Endpoint

```bash
# Create a test document first
curl -X POST http://localhost:8080/api/v1/documents \
  -H "X-Tenant-Id: tenant-1" \
  -F "file=@sample.pdf" \
  -F "title=Sample Document" \
  -F "category=TEST"

# Ask a question
curl -X POST http://localhost:8080/api/v1/chat \
  -H "X-Tenant-Id: tenant-1" \
  -H "Content-Type: application/json" \
  -d '{
    "question": "What is discussed in this document?"
  }'
```

### Response with LLM Integration

```json
{
  "success": true,
  "data": {
    "conversationId": "550e8400-e29b-41d4-a716-446655440000",
    "answer": "Based on the documents provided, this document discusses... [full response from LLM]",
    "sources": [
      {
        "documentTitle": "Sample Document",
        "pageNumber": 1,
        "snippet": "First paragraph of the document...",
        "similarityScore": 0.89
      }
    ],
    "metrics": {
      "retrievalLatencyMs": 142,
      "modelLatencyMs": 2341,
      "inputTokens": 512,
      "outputTokens": 256,
      "estimatedCost": 0.00954
    }
  },
  "correlationId": "abc123def456"
}
```

## Provider Selection Logic

The system uses the following logic to select an LLM provider:

1. **Reads configuration:** `APP_LLM_PROVIDER` from `.env` or `application.yml`
2. **Finds matching provider:** Searches for a provider matching the configuration name
3. **Validates setup:** Checks if the provider has its API key configured
4. **Auto-fallback:** If configured provider isn't available, tries any other available provider
5. **Uses mock:** If no provider is configured, uses the mock provider (for testing)

## Cost Estimation

Cost calculations are done per request and included in the response metrics:

### OpenAI
- Input: 512 tokens × ($0.01 / 1000) = $0.00512
- Output: 256 tokens × ($0.03 / 1000) = $0.00768
- **Total: $0.0128 per request**

### Anthropic
- Input: 512 tokens × ($0.003 / 1000) = $0.001536
- Output: 256 tokens × ($0.015 / 1000) = $0.00384
- **Total: $0.005376 per request**

### Google Gemini
- Input: 512 tokens × ($0.0005 / 1000) = $0.000256
- Output: 256 tokens × ($0.0015 / 1000) = $0.000384
- **Total: $0.00064 per request**

## Error Handling

### LLM Provider Unavailable
If an LLM provider fails:
- Returns HTTP 503 Service Unavailable
- Error message: "Failed to call [Provider] API"
- Application tries fallback providers if configured

### API Rate Limiting
The system includes:
- Retry logic with exponential backoff
- Circuit breaker pattern (via Resilience4j)
- Request timeout: 60 seconds (configurable)
- Max retries: 3 (configurable)

### Missing API Keys
- OpenAI: Falls back to Anthropic or Gemini if configured
- No provider available: Uses mock provider (testing mode)
- Logs warning: "Using mock provider for testing"

## Switching Providers at Runtime

To switch providers without restarting:

1. **Stop the application:**
   ```bash
   docker-compose down
   ```

2. **Update `.env`:**
   ```bash
   # Change from gemini to openai
   sed -i 's/APP_LLM_PROVIDER=gemini/APP_LLM_PROVIDER=openai/' .env
   # Add OpenAI API key
   echo "OPENAI_API_KEY=sk-your-key-here" >> .env
   ```

3. **Restart:**
   ```bash
   docker-compose up
   ```

## Monitoring & Logs

### Check which provider is active
```bash
# From logs
docker-compose logs app | grep "Using LLM provider"
# Example: "Using LLM provider: Google Gemini (gemini-1.5-pro)"
```

### Monitor API latency
```bash
# Response includes latency metrics
curl http://localhost:8080/api/v1/chat | jq '.data.metrics.modelLatencyMs'
```

### Check token usage
```bash
# Each response includes token counts
curl http://localhost:8080/api/v1/chat | jq '.data.metrics | {inputTokens, outputTokens, estimatedCost}'
```

## Security Best Practices

✅ **Do's:**
- Store API keys in `.env` file (in `.gitignore`)
- Use environment variables for secrets
- Rotate API keys regularly
- Monitor usage for unusual activity
- Set spending limits in provider dashboards

❌ **Don'ts:**
- Commit `.env` files to git
- Hardcode API keys in source code
- Share API keys in logs or error messages
- Use production keys in development

## Troubleshooting

### "LLM not configured" error
**Problem:** `LLM_NOT_CONFIGURED` response
**Solution:** 
1. Check `.env` file has correct API key
2. Verify provider name in `.env` (case-insensitive)
3. Restart application: `docker-compose restart app`

### High latency (>5 seconds)
**Problem:** Slow responses from LLM
**Causes:**
- API provider overloaded
- Network latency issues
- Token count too high

**Solutions:**
- Reduce `max-tokens` in configuration
- Check API provider status page
- Try different LLM provider
- Verify network connectivity

### "Connection timeout" error
**Problem:** Request fails after 60 seconds
**Solution:**
1. Check API endpoint availability
2. Increase timeout: `app.llm.request-timeout-seconds: 120`
3. Check firewall/proxy settings

### Mock provider keeps being used
**Problem:** Configured provider ignored
**Causes:**
- API key missing or invalid
- Typo in provider name
- Provider not implemented

**Solution:**
1. Verify API key in `.env`
2. Check provider spelling: `openai`, `anthropic`, `gemini`
3. Check application logs for errors

## Future Enhancements

- [ ] Streaming responses from LLM
- [ ] Multi-provider load balancing
- [ ] Provider-specific prompt optimization
- [ ] Token budget tracking per tenant
- [ ] Cost allocation per conversation
- [ ] Function calling for tool use
- [ ] Fine-tuned model support
