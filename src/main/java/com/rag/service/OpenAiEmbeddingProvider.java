package com.rag.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OpenAiEmbeddingProvider implements EmbeddingProvider {

    private static final Logger logger = LoggerFactory.getLogger(OpenAiEmbeddingProvider.class);

    private static final String API_URL = "https://api.openai.com/v1/embeddings";
    private static final String MODEL = "text-embedding-3-small";
    private static final int DIMENSION = 1536;
    private static final double COST_PER_1K_TOKENS = 0.02;
    private static final int BATCH_SIZE = 10;

    private final String apiKey;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public OpenAiEmbeddingProvider(String apiKey, RestTemplate restTemplate) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("OpenAI API key must not be empty");
        }
        this.apiKey = apiKey;
        this.restTemplate = restTemplate;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public float[] embed(String text) throws EmbeddingException {
        List<float[]> embeddings = embedBatch(List.of(text));
        if (embeddings.isEmpty()) {
            throw new EmbeddingException("No embedding returned from API");
        }
        return embeddings.get(0);
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) throws EmbeddingException {
        if (texts == null || texts.isEmpty()) {
            return new ArrayList<>();
        }

        List<float[]> allEmbeddings = new ArrayList<>();

        // Process in batches to respect API limits
        for (int i = 0; i < texts.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, texts.size());
            List<String> batch = texts.subList(i, end);

            try {
                List<float[]> batchEmbeddings = callOpenAiApi(batch);
                allEmbeddings.addAll(batchEmbeddings);

                // Small delay between batches
                if (end < texts.size()) {
                    Thread.sleep(100);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new EmbeddingException("Embedding generation interrupted", e);
            }
        }

        logger.info("Generated {} embeddings in {} batches", texts.size(), (texts.size() + BATCH_SIZE - 1) / BATCH_SIZE);
        return allEmbeddings;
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
        return "OpenAI";
    }

    private List<float[]> callOpenAiApi(List<String> texts) throws EmbeddingException {
        try {
            // Build request
            Map<String, Object> request = new HashMap<>();
            request.put("input", texts);
            request.put("model", MODEL);

            // Set headers
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            String requestBody = objectMapper.writeValueAsString(request);
            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);

            logger.debug("Calling OpenAI API for {} texts", texts.size());

            // Call API
            String response = restTemplate.postForObject(API_URL, entity, String.class);

            if (response == null) {
                throw new EmbeddingException("Empty response from OpenAI API");
            }

            // Parse response
            return parseEmbeddingsResponse(response);

        } catch (EmbeddingException e) {
            throw e;
        } catch (Exception e) {
            logger.error("OpenAI API call failed", e);
            throw new EmbeddingException("Failed to call OpenAI API: " + e.getMessage(), e);
        }
    }

    private List<float[]> parseEmbeddingsResponse(String response) throws EmbeddingException {
        try {
            JsonNode root = objectMapper.readTree(response);

            if (root.has("error")) {
                String errorMessage = root.get("error").get("message").asText();
                throw new EmbeddingException("OpenAI API error: " + errorMessage);
            }

            List<float[]> embeddings = new ArrayList<>();
            JsonNode data = root.get("data");

            if (data == null || !data.isArray()) {
                throw new EmbeddingException("Invalid response format: missing 'data' array");
            }

            for (JsonNode item : data) {
                JsonNode embeddingNode = item.get("embedding");
                if (embeddingNode == null || !embeddingNode.isArray()) {
                    throw new EmbeddingException("Invalid embedding in response");
                }

                float[] embedding = new float[embeddingNode.size()];
                for (int i = 0; i < embeddingNode.size(); i++) {
                    embedding[i] = embeddingNode.get(i).floatValue();
                }

                embeddings.add(embedding);
            }

            return embeddings;

        } catch (EmbeddingException e) {
            throw e;
        } catch (Exception e) {
            throw new EmbeddingException("Failed to parse OpenAI response: " + e.getMessage(), e);
        }
    }
}
