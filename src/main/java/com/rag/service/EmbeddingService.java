package com.rag.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Service
public class EmbeddingService {

    private static final Logger logger = LoggerFactory.getLogger(EmbeddingService.class);

    @Value("${app.embedding.batch-size:10}")
    private int batchSize;

    @Value("${app.embedding.dimension:1536}")
    private int embeddingDimension;

    @Value("${spring.ai.openai.api-key:}")
    private String openAiApiKey;

    // TODO: Replace with actual OpenAI API call
    private final Random random = new Random(42); // Use seed for deterministic testing

    public List<float[]> generateEmbeddingsBatch(List<String> texts) {
        List<float[]> embeddings = new ArrayList<>();

        logger.info("Generating embeddings for {} texts", texts.size());

        // Process in batches
        for (int i = 0; i < texts.size(); i += batchSize) {
            int end = Math.min(i + batchSize, texts.size());
            List<String> batch = texts.subList(i, end);

            try {
                for (String text : batch) {
                    embeddings.add(generateEmbedding(text));
                }

                // Small delay between batches
                if (end < texts.size()) {
                    Thread.sleep(50);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Embedding generation interrupted", e);
            }
        }

        logger.info("Generated {} embeddings", embeddings.size());
        return embeddings;
    }

    public float[] generateEmbedding(String text) {
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException("Text cannot be empty");
        }

        // TODO: Replace with actual API call to OpenAI
        // For now, generate deterministic mock embeddings based on text hash
        float[] embedding = new float[embeddingDimension];

        // Use text hash to seed random generator for deterministic embeddings
        long seed = text.hashCode();
        Random textRandom = new Random(seed);

        for (int i = 0; i < embeddingDimension; i++) {
            embedding[i] = (textRandom.nextFloat() - 0.5f) * 2; // Range: -1 to 1
        }

        // Normalize to unit vector
        float magnitude = 0;
        for (float v : embedding) {
            magnitude += v * v;
        }
        magnitude = (float) Math.sqrt(magnitude);

        if (magnitude > 0) {
            for (int i = 0; i < embeddingDimension; i++) {
                embedding[i] /= magnitude;
            }
        }

        return embedding;
    }
}
