package com.rag.service;

import java.util.List;

public interface EmbeddingProvider {
    /**
     * Generate embedding for a single text
     */
    float[] embed(String text) throws EmbeddingException;

    /**
     * Generate embeddings for multiple texts in a batch
     */
    List<float[]> embedBatch(List<String> texts) throws EmbeddingException;

    /**
     * Get the dimension of embeddings from this provider
     */
    int getDimension();

    /**
     * Get cost per 1K tokens
     */
    double getCostPer1kTokens();

    /**
     * Get provider name
     */
    String getProviderName();

    class EmbeddingException extends Exception {
        public EmbeddingException(String message) {
            super(message);
        }

        public EmbeddingException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
