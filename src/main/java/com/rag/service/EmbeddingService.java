package com.rag.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

@Service
public class EmbeddingService {

    private static final Logger logger = LoggerFactory.getLogger(EmbeddingService.class);

    private final EmbeddingProvider provider;

    @Value("${app.embedding.batch-size:10}")
    private int batchSize;

    public EmbeddingService(@Value("${app.embedding.provider:gemini}") String providerName,
                           @Value("${spring.ai.openai.api-key:}") String openAiApiKey,
                           @Value("${app.llm.gemini-api-key:}") String geminiApiKey,
                           RestTemplate restTemplate) {
        this.provider = initializeProvider(providerName, openAiApiKey, geminiApiKey, restTemplate);
        logger.info("Initialized embedding provider: {}", this.provider.getProviderName());
    }

    private EmbeddingProvider initializeProvider(String providerName, String openAiApiKey, String geminiApiKey, RestTemplate restTemplate) {
        logger.info("Initializing embedding provider: {}", providerName);

        switch (providerName.toLowerCase()) {
            case "openai" -> {
                if (openAiApiKey == null || openAiApiKey.isBlank()) {
                    throw new IllegalStateException("OPENAI_API_KEY environment variable not set. Configure it before using OpenAI embeddings.");
                }
                logger.info("✓ OpenAI embedding provider configured");
                return new OpenAiEmbeddingProvider(openAiApiKey, restTemplate);
            }
            case "gemini" -> {
                if (geminiApiKey == null || geminiApiKey.isBlank()) {
                    throw new IllegalStateException("GOOGLE_API_KEY (Gemini API key) environment variable not set. Configure it in application.yml or environment.");
                }
                logger.info("✓ Gemini embedding provider configured with API key");
                return new GeminiEmbeddingProvider(restTemplate, geminiApiKey);
            }
            case "mock", "test" -> {
                logger.warn("⚠ Using MOCK embedding provider - for testing only!");
                return new MockEmbeddingProvider();
            }
            default -> {
                throw new IllegalStateException("Unknown embedding provider: '" + providerName + "'. Supported: openai, gemini, mock");
            }
        }
    }

    /**
     * Generate embedding for a single text
     */
    public float[] generateEmbedding(String text) throws EmbeddingProvider.EmbeddingException {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Text cannot be null or empty");
        }
        return provider.embed(text);
    }

    /**
     * Generate embeddings for multiple texts in batches
     */
    public List<float[]> generateEmbeddingsBatch(List<String> texts) throws EmbeddingProvider.EmbeddingException {
        if (texts == null || texts.isEmpty()) {
            return new ArrayList<>();
        }

        logger.debug("Generating embeddings for {} texts", texts.size());

        List<float[]> allEmbeddings = new ArrayList<>();

        // Process in batches
        for (int i = 0; i < texts.size(); i += batchSize) {
            int end = Math.min(i + batchSize, texts.size());
            List<String> batch = texts.subList(i, end);

            try {
                List<float[]> batchEmbeddings = provider.embedBatch(batch);
                allEmbeddings.addAll(batchEmbeddings);

                // Small delay between batches to respect rate limits
                if (end < texts.size()) {
                    Thread.sleep(50);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new EmbeddingProvider.EmbeddingException("Embedding generation interrupted", e);
            }
        }

        logger.debug("Generated {} embeddings", allEmbeddings.size());
        return allEmbeddings;
    }

    /**
     * Get embedding dimension
     */
    public int getDimension() {
        return provider.getDimension();
    }

    /**
     * Get cost per 1K tokens
     */
    public double getCostPer1kTokens() {
        return provider.getCostPer1kTokens();
    }

    /**
     * Get provider name
     */
    public String getProviderName() {
        return provider.getProviderName();
    }

    /**
     * Estimate tokens for text
     */
    public int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 1;
        }
        // Rough estimate: ~4 characters per token
        return Math.max(1, text.length() / 4);
    }

    /**
     * Convert float array to pgvector format
     */
    public String vectorToString(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(vector[i]);
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Convert pgvector string to float array
     */
    public float[] parseVector(String vectorString) {
        if (vectorString == null || vectorString.isBlank()) {
            return new float[0];
        }

        String cleaned = vectorString.trim()
                .replaceAll("[\\[\\]]", "")
                .trim();

        if (cleaned.isEmpty()) {
            return new float[0];
        }

        String[] parts = cleaned.split(",");
        float[] vector = new float[parts.length];

        for (int i = 0; i < parts.length; i++) {
            try {
                vector[i] = Float.parseFloat(parts[i].trim());
            } catch (NumberFormatException e) {
                logger.error("Failed to parse vector component at index {}: {}", i, parts[i]);
                throw new IllegalArgumentException("Invalid vector format", e);
            }
        }

        return vector;
    }
}
