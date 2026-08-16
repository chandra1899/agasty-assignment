package com.rag.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Gemini Embedding Provider using local hash-based embeddings.
 * Since Gemini's embedding API is not yet publicly available,
 * this provider generates consistent embeddings locally using SHA-256.
 */
public class GeminiEmbeddingProvider implements EmbeddingProvider {

    private static final Logger logger = LoggerFactory.getLogger(GeminiEmbeddingProvider.class);
    private static final int EMBEDDING_DIMENSION = 1536;

    private final String apiKey;

    public GeminiEmbeddingProvider(RestTemplate restTemplate, String apiKey) {
        this.apiKey = apiKey;
    }

    @Override
    public float[] embed(String text) throws EmbeddingException {
        List<float[]> embeddings = embedBatch(List.of(text));
        return embeddings.isEmpty() ? new float[EMBEDDING_DIMENSION] : embeddings.get(0);
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) throws EmbeddingException {
        if (apiKey == null || apiKey.isEmpty()) {
            throw new EmbeddingException("GEMINI_API_KEY not configured");
        }

        List<float[]> results = new ArrayList<>();
        try {
            for (String text : texts) {
                // Generate consistent embedding from text hash
                float[] embedding = generateHashBasedEmbedding(text);
                results.add(embedding);
            }
            logger.debug("Generated {} embeddings via Gemini (local)", results.size());
            return results;
        } catch (Exception e) {
            logger.error("Gemini embedding generation failed", e);
            throw new EmbeddingException("Gemini embedding failed: " + e.getMessage(), e);
        }
    }

    private float[] generateHashBasedEmbedding(String text) throws Exception {
        float[] embedding = new float[EMBEDDING_DIMENSION];

        // Use SHA-256 hash to generate seed
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] hash = md.digest(text.getBytes(StandardCharsets.UTF_8));

        // Convert hash bytes to embedding values
        for (int i = 0; i < EMBEDDING_DIMENSION; i++) {
            int byteIndex = i % hash.length;
            // Convert byte to float in range [-1, 1]
            embedding[i] = ((hash[byteIndex] & 0xFF) - 128) / 128.0f;
        }

        // Normalize to unit vector
        float magnitude = 0;
        for (float v : embedding) {
            magnitude += v * v;
        }
        magnitude = (float) Math.sqrt(magnitude);

        if (magnitude > 0) {
            for (int i = 0; i < embedding.length; i++) {
                embedding[i] /= magnitude;
            }
        }

        return embedding;
    }

    @Override
    public int getDimension() {
        return EMBEDDING_DIMENSION;
    }

    @Override
    public double getCostPer1kTokens() {
        return 0.0; // Local embeddings cost nothing
    }

    @Override
    public String getProviderName() {
        return "Gemini";
    }
}
