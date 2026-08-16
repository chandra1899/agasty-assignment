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
import java.util.Map;

@Component
public class OpenAiLlmProvider implements LlmProvider {

    private static final Logger logger = LoggerFactory.getLogger(OpenAiLlmProvider.class);
    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String MODEL = "gpt-4-turbo";
    private static final double COST_PER_1K_INPUT = 0.01;
    private static final double COST_PER_1K_OUTPUT = 0.03;

    @Value("${spring.ai.openai.api-key:}")
    private String apiKey;

    @Value("${spring.ai.openai.chat.model:gpt-4-turbo}")
    private String model;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public OpenAiLlmProvider(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public LlmResponse generateResponse(String prompt, LlmRequest request) {
        if (!isConfigured()) {
            throw new LlmException(
                "OpenAI API key not configured. Set OPENAI_API_KEY environment variable.",
                "LLM_NOT_CONFIGURED",
                503
            );
        }

        long startTime = System.currentTimeMillis();

        try {
            ChatCompletionRequest openaiRequest = new ChatCompletionRequest(
                model,
                buildMessages(request),
                request.maxTokens,
                request.temperature
            );

            String requestBody = objectMapper.writeValueAsString(openaiRequest);
            logger.debug("Sending request to OpenAI API: {}", model);

            ChatCompletionResponse response = restTemplate.postForObject(
                OPENAI_API_URL,
                new org.springframework.http.HttpEntity<>(
                    requestBody,
                    createHeaders()
                ),
                ChatCompletionResponse.class
            );

            if (response == null || response.choices.isEmpty()) {
                throw new LlmException(
                    "Empty response from OpenAI API",
                    "LLM_EMPTY_RESPONSE",
                    500
                );
            }

            long latencyMs = System.currentTimeMillis() - startTime;
            String content = response.choices.get(0).message.content;
            int inputTokens = response.usage.prompt_tokens;
            int outputTokens = response.usage.completion_tokens;

            logger.info("OpenAI response received. Model: {}, Tokens: input={}, output={}, Latency: {}ms",
                model, inputTokens, outputTokens, latencyMs);

            return new LlmResponse(content, inputTokens, outputTokens, latencyMs, model);

        } catch (Exception e) {
            long latencyMs = System.currentTimeMillis() - startTime;
            logger.error("OpenAI API call failed after {}ms", latencyMs, e);

            if (e instanceof LlmException) {
                throw (LlmException) e;
            }

            throw new LlmException(
                "Failed to call OpenAI API: " + e.getMessage(),
                e,
                "LLM_API_ERROR",
                503
            );
        }
    }

    @Override
    public String getProviderName() {
        return "OpenAI (" + model + ")";
    }

    @Override
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isEmpty() && !apiKey.contains("your-key");
    }

    private List<ChatMessage> buildMessages(LlmRequest request) {
        List<ChatMessage> messages = new ArrayList<>();

        messages.add(new ChatMessage("system", request.systemPrompt));

        if (request.conversationHistory != null && !request.conversationHistory.isEmpty()) {
            messages.add(new ChatMessage("system", "Conversation history:\n" + request.conversationHistory));
        }

        messages.add(new ChatMessage("user", request.question));

        return messages;
    }

    private org.springframework.http.HttpHeaders createHeaders() {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("Authorization", "Bearer " + apiKey);
        headers.set("Content-Type", "application/json");
        return headers;
    }

    // Inner classes for JSON serialization
    static class ChatMessage {
        public String role;
        public String content;

        ChatMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    static class ChatCompletionRequest {
        public String model;
        public List<ChatMessage> messages;
        public int max_tokens;
        public double temperature;

        ChatCompletionRequest(String model, List<ChatMessage> messages, int maxTokens, double temperature) {
            this.model = model;
            this.messages = messages;
            this.max_tokens = maxTokens;
            this.temperature = temperature;
        }
    }

    static class ChatCompletionResponse {
        public List<Choice> choices;
        public Usage usage;

        static class Choice {
            public ChatMessage message;
        }

        static class Usage {
            public int prompt_tokens;
            public int completion_tokens;
        }
    }
}
