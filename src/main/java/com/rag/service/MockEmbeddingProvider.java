package com.rag.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MockEmbeddingProvider implements EmbeddingProvider {

    private static final Logger logger = LoggerFactory.getLogger(MockEmbeddingProvider.class);

    private static final int DIMENSION = 1536;
    private static final double COST_PER_1K_TOKENS = 0.0;
    private final Random random = new Random(42); // Deterministic for testing

    @Override
    public float[] embed(String text) {
        logger.debug("Mock embedding for text length: {}", text.length());
        return generateMockEmbedding(text);
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) {
        List<float[]> embeddings = new ArrayList<>();
        for (String text : texts) {
            embeddings.add(generateMockEmbedding(text));
        }
        logger.debug("Mock embeddings generated for {} texts", texts.size());
        return embeddings;
    }

    @Override
    public int getDimension() {
        return DIMENSION;
    }

    @Override
    public double getCostPer1kTokens() {
        return COST_PER_1K_TOKENS;
    }

    @Override
    public String getProviderName() {
        return "Mock";
    }

    private float[] generateMockEmbedding(String text) {
        // Generate deterministic embedding based on text hash
        long seed = text.hashCode();
        Random textRandom = new Random(seed);

        float[] embedding = new float[DIMENSION];

        // Generate values in range [-1, 1]
        for (int i = 0; i < DIMENSION; i++) {
            embedding[i] = (textRandom.nextFloat() - 0.5f) * 2;
        }

        // Normalize to unit vector
        float magnitude = 0;
        for (float v : embedding) {
            magnitude += v * v;
        }
        magnitude = (float) Math.sqrt(magnitude);

        if (magnitude > 0) {
            for (int i = 0; i < DIMENSION; i++) {
                embedding[i] /= magnitude;
            }
        }

        return embedding;
    }
}
