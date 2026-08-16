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
public class AnthropicLlmProvider implements LlmProvider {

    private static final Logger logger = LoggerFactory.getLogger(AnthropicLlmProvider.class);
    private static final String ANTHROPIC_API_URL = "https://api.anthropic.com/v1/messages";
    private static final String API_VERSION = "2024-06-01";
    private static final double COST_PER_1K_INPUT = 0.003;
    private static final double COST_PER_1K_OUTPUT = 0.015;

    @Value("${spring.ai.anthropic.api-key:}")
    private String apiKey;

    @Value("${spring.ai.anthropic.chat.model:claude-3-5-sonnet-20241022}")
    private String model;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public AnthropicLlmProvider(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public LlmResponse generateResponse(String prompt, LlmRequest request) {
        if (!isConfigured()) {
            throw new LlmException(
                "Anthropic API key not configured. Set ANTHROPIC_API_KEY environment variable.",
                "LLM_NOT_CONFIGURED",
                503
            );
        }

        long startTime = System.currentTimeMillis();

        try {
            String userMessage = buildUserMessage(request);

            MessageRequest anthropicRequest = new MessageRequest(
                model,
                userMessage,
                request.systemPrompt,
                request.maxTokens
            );

            String requestBody = objectMapper.writeValueAsString(anthropicRequest);
            logger.debug("Sending request to Anthropic API: {}", model);

            MessageResponse response = restTemplate.postForObject(
                ANTHROPIC_API_URL,
                new org.springframework.http.HttpEntity<>(
                    requestBody,
                    createHeaders()
                ),
                MessageResponse.class
            );

            if (response == null || response.content.isEmpty()) {
                throw new LlmException(
                    "Empty response from Anthropic API",
                    "LLM_EMPTY_RESPONSE",
                    500
                );
            }

            long latencyMs = System.currentTimeMillis() - startTime;
            String content = response.content.get(0).text;
            int inputTokens = response.usage.input_tokens;
            int outputTokens = response.usage.output_tokens;

            logger.info("Anthropic response received. Model: {}, Tokens: input={}, output={}, Latency: {}ms",
                model, inputTokens, outputTokens, latencyMs);

            return new LlmResponse(content, inputTokens, outputTokens, latencyMs, model);

        } catch (Exception e) {
            long latencyMs = System.currentTimeMillis() - startTime;
            logger.error("Anthropic API call failed after {}ms", latencyMs, e);

            if (e instanceof LlmException) {
                throw (LlmException) e;
            }

            throw new LlmException(
                "Failed to call Anthropic API: " + e.getMessage(),
                e,
                "LLM_API_ERROR",
                503
            );
        }
    }

    @Override
    public String getProviderName() {
        return "Anthropic (" + model + ")";
    }

    @Override
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isEmpty() && !apiKey.contains("your-key");
    }

    private String buildUserMessage(LlmRequest request) {
        StringBuilder message = new StringBuilder();

        if (request.conversationHistory != null && !request.conversationHistory.isEmpty()) {
            message.append("Conversation history:\n").append(request.conversationHistory).append("\n\n");
        }

        message.append("Question: ").append(request.question);

        return message.toString();
    }

    private org.springframework.http.HttpHeaders createHeaders() {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("x-api-key", apiKey);
        headers.set("anthropic-version", API_VERSION);
        headers.set("Content-Type", "application/json");
        return headers;
    }

    // Inner classes for JSON serialization
    static class MessageRequest {
        public String model;
        public String system;
        public int max_tokens;
        public List<MessageContent> messages;

        MessageRequest(String model, String userMessage, String system, int maxTokens) {
            this.model = model;
            this.system = system;
            this.max_tokens = maxTokens;
            this.messages = new ArrayList<>();
            this.messages.add(new MessageContent("user", userMessage));
        }

        static class MessageContent {
            public String role;
            public String content;

            MessageContent(String role, String content) {
                this.role = role;
                this.content = content;
            }
        }
    }

    static class MessageResponse {
        public String id;
        @JsonProperty("type")
        public String type;
        public String role;
        public List<ContentBlock> content;
        public Usage usage;

        static class ContentBlock {
            public String type;
            public String text;
        }

        static class Usage {
            public int input_tokens;
            public int output_tokens;
        }
    }
}
