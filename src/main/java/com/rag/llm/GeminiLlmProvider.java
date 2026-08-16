package com.rag.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

@Component
public class GeminiLlmProvider implements LlmProvider {

    private static final Logger logger = LoggerFactory.getLogger(GeminiLlmProvider.class);
    private static final String GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models";
    private static final double COST_PER_1K_INPUT = 0.0005;
    private static final double COST_PER_1K_OUTPUT = 0.0015;

    @Value("${app.llm.gemini-api-key:}")
    private String apiKey;

    @Value("${app.llm.gemini-model:gemini-1.5-pro}")
    private String model;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public GeminiLlmProvider(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public LlmResponse generateResponse(String prompt, LlmRequest request) {
        if (!isConfigured()) {
            throw new LlmException(
                "Google Gemini API key not configured. Set GOOGLE_API_KEY environment variable.",
                "LLM_NOT_CONFIGURED",
                503
            );
        }

        long startTime = System.currentTimeMillis();

        try {
            String userMessage = buildUserMessage(request);

            GenerateContentRequest geminiRequest = new GenerateContentRequest(userMessage, request.maxTokens);

            String requestBody = objectMapper.writeValueAsString(geminiRequest);
            logger.debug("Sending request to Gemini API: {}", model);

            String url = GEMINI_API_BASE + "/" + model + ":generateContent?key=" + apiKey;

            GenerateContentResponse response = restTemplate.postForObject(
                url,
                new org.springframework.http.HttpEntity<>(
                    requestBody,
                    createHeaders()
                ),
                GenerateContentResponse.class
            );

            if (response == null || response.candidates.isEmpty() || response.candidates.get(0).content.parts.isEmpty()) {
                throw new LlmException(
                    "Empty response from Gemini API",
                    "LLM_EMPTY_RESPONSE",
                    500
                );
            }

            long latencyMs = System.currentTimeMillis() - startTime;
            String content = response.candidates.get(0).content.parts.get(0).text;

            int inputTokens = response.usageMetadata != null ? response.usageMetadata.prompt_token_count : estimateTokens(userMessage);
            int outputTokens = response.usageMetadata != null ? response.usageMetadata.candidates_token_count : estimateTokens(content);

            logger.info("Gemini response received. Model: {}, Tokens: input={}, output={}, Latency: {}ms",
                model, inputTokens, outputTokens, latencyMs);

            return new LlmResponse(content, inputTokens, outputTokens, latencyMs, model);

        } catch (Exception e) {
            long latencyMs = System.currentTimeMillis() - startTime;
            logger.error("Gemini API call failed after {}ms", latencyMs, e);

            if (e instanceof LlmException) {
                throw (LlmException) e;
            }

            throw new LlmException(
                "Failed to call Gemini API: " + e.getMessage(),
                e,
                "LLM_API_ERROR",
                503
            );
        }
    }

    @Override
    public String getProviderName() {
        return "Google Gemini (" + model + ")";
    }

    @Override
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isEmpty() && !apiKey.contains("your-key");
    }

    private String buildUserMessage(LlmRequest request) {
        StringBuilder message = new StringBuilder();

        message.append(request.systemPrompt).append("\n\n");

        if (request.conversationHistory != null && !request.conversationHistory.isEmpty()) {
            message.append("Conversation history:\n").append(request.conversationHistory).append("\n\n");
        }

        message.append("User question: ").append(request.question);

        return message.toString();
    }

    private org.springframework.http.HttpHeaders createHeaders() {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("Content-Type", "application/json");
        return headers;
    }

    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return Math.max(1, text.length() / 4);
    }

    // Inner classes for JSON serialization
    static class GenerateContentRequest {
        public List<Content> contents;
        public GenerationConfig generationConfig;

        GenerateContentRequest(String text, int maxTokens) {
            this.contents = new ArrayList<>();
            this.contents.add(new Content(text));
            this.generationConfig = new GenerationConfig(maxTokens);
        }

        static class Content {
            public List<Part> parts;

            Content(String text) {
                this.parts = new ArrayList<>();
                this.parts.add(new Part(text));
            }

            static class Part {
                public String text;

                Part(String text) {
                    this.text = text;
                }
            }
        }

        static class GenerationConfig {
            public int max_output_tokens;
            public double temperature;

            GenerationConfig(int maxTokens) {
                this.max_output_tokens = maxTokens;
                this.temperature = 0.7;
            }
        }
    }

    static class GenerateContentResponse {
        public List<Candidate> candidates;
        @JsonProperty("usageMetadata")
        public UsageMetadata usageMetadata;

        static class Candidate {
            public Content content;

            static class Content {
                public List<Part> parts;

                static class Part {
                    public String text;
                }
            }
        }

        static class UsageMetadata {
            public int prompt_token_count;
            public int candidates_token_count;
        }
    }
}
