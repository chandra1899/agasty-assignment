package com.rag.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmbeddingServiceTest {

    private EmbeddingService embeddingService;
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        // Initialize with mock provider (no API key)
        embeddingService = new EmbeddingService("mock", "", "", restTemplate);
    }

    @Test
    void testDeterministicEmbeddings() throws EmbeddingProvider.EmbeddingException {
        String text = "Test text for embedding";

        float[] embedding1 = embeddingService.generateEmbedding(text);
        float[] embedding2 = embeddingService.generateEmbedding(text);

        assertArrayEquals(embedding1, embedding2, "Same text should produce same embedding");
    }

    @Test
    void testDifferentTextsProduceDifferentEmbeddings() throws EmbeddingProvider.EmbeddingException {
        float[] embedding1 = embeddingService.generateEmbedding("Text A");
        float[] embedding2 = embeddingService.generateEmbedding("Text B");

        assertFalse(Arrays.equals(embedding1, embedding2), "Different texts should produce different embeddings");
    }

    @Test
    void testEmbeddingDimension() throws EmbeddingProvider.EmbeddingException {
        float[] embedding = embeddingService.generateEmbedding("Test");

        assertEquals(1536, embedding.length, "Embedding should have 1536 dimensions");
    }

    @Test
    void testEmbeddingNormalization() throws EmbeddingProvider.EmbeddingException {
        float[] embedding = embeddingService.generateEmbedding("Test");

        // Calculate magnitude
        float magnitude = 0;
        for (float v : embedding) {
            magnitude += v * v;
        }
        magnitude = (float) Math.sqrt(magnitude);

        // Should be approximately 1.0 (unit vector)
        assertEquals(1.0f, magnitude, 0.01f, "Embedding should be normalized to unit vector");
    }

    @Test
    void testBatchEmbeddings() throws EmbeddingProvider.EmbeddingException {
        List<String> texts = Arrays.asList("Text 1", "Text 2", "Text 3");

        List<float[]> embeddings = embeddingService.generateEmbeddingsBatch(texts);

        assertEquals(3, embeddings.size(), "Should generate embeddings for all texts");

        for (float[] embedding : embeddings) {
            assertEquals(1536, embedding.length, "Each embedding should have correct dimension");
        }
    }

    @Test
    void testBatchWithEmptyList() throws EmbeddingProvider.EmbeddingException {
        List<float[]> embeddings = embeddingService.generateEmbeddingsBatch(Arrays.asList());

        assertTrue(embeddings.isEmpty(), "Empty list should return empty embeddings");
    }

    @Test
    void testVectorSerialization() throws EmbeddingProvider.EmbeddingException {
        float[] embedding = embeddingService.generateEmbedding("Test");

        String vectorStr = embeddingService.vectorToString(embedding);

        assertTrue(vectorStr.startsWith("["), "Vector string should start with [");
        assertTrue(vectorStr.endsWith("]"), "Vector string should end with ]");
        assertTrue(vectorStr.contains(","), "Vector string should contain commas");
    }

    @Test
    void testVectorParsing() throws EmbeddingProvider.EmbeddingException {
        float[] original = embeddingService.generateEmbedding("Test");
        String vectorStr = embeddingService.vectorToString(original);

        float[] parsed = embeddingService.parseVector(vectorStr);

        assertEquals(original.length, parsed.length, "Parsed vector should have same length");
        assertArrayEquals(original, parsed, 0.0001f, "Parsed vector should equal original");
    }

    @Test
    void testTokenEstimation() {
        int tokens = embeddingService.estimateTokens("This is a test with some words.");

        assertTrue(tokens > 0, "Token count should be positive");
        assertTrue(tokens < 20, "Token count should be reasonable");
    }

    @Test
    void testGetDimension() {
        int dimension = embeddingService.getDimension();

        assertEquals(1536, dimension, "Dimension should be 1536");
    }

    @Test
    void testGetProviderName() {
        String provider = embeddingService.getProviderName();

        assertEquals("Mock", provider, "Provider should be Mock");
    }

    @Test
    void testMockProviderFreeCost() {
        double cost = embeddingService.getCostPer1kTokens();

        assertEquals(0.0, cost, "Mock provider should be free");
    }

    @Test
    void testEmptyTextHandling() {
        assertThrows(IllegalArgumentException.class, () -> {
            embeddingService.generateEmbedding("");
        }, "Empty text should throw exception");

        assertThrows(IllegalArgumentException.class, () -> {
            embeddingService.generateEmbedding(null);
        }, "Null text should throw exception");
    }

    @Test
    void testInvalidVectorStringParsing() {
        assertThrows(IllegalArgumentException.class, () -> {
            embeddingService.parseVector("[not,valid,numbers]");
        }, "Invalid vector string should throw exception");
    }
}
