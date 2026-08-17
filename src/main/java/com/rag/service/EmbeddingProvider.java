package com.rag.service;

import java.util.List;

public interface EmbeddingProvider {
    float[] embed(String text) throws EmbeddingException;

    List<float[]> embedBatch(List<String> texts) throws EmbeddingException;

    int getDimension();

    double getCostPer1kTokens();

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
