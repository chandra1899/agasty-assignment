package com.rag.llm;

public interface LlmProvider {

    LlmResponse generateResponse(String prompt, LlmRequest request);

    String getProviderName();

    boolean isConfigured();

    class LlmRequest {
        public final String question;
        public final String systemPrompt;
        public final String conversationHistory;
        public final int maxTokens;
        public final double temperature;

        public LlmRequest(String question, String systemPrompt, String conversationHistory, int maxTokens, double temperature) {
            this.question = question;
            this.systemPrompt = systemPrompt;
            this.conversationHistory = conversationHistory;
            this.maxTokens = maxTokens;
            this.temperature = temperature;
        }
    }

    class LlmResponse {
        public final String content;
        public final int inputTokens;
        public final int outputTokens;
        public final long latencyMs;
        public final String model;

        public LlmResponse(String content, int inputTokens, int outputTokens, long latencyMs, String model) {
            this.content = content;
            this.inputTokens = inputTokens;
            this.outputTokens = outputTokens;
            this.latencyMs = latencyMs;
            this.model = model;
        }
    }

    class LlmException extends RuntimeException {
        public final String code;
        public final int httpStatus;

        public LlmException(String message, String code, int httpStatus) {
            super(message);
            this.code = code;
            this.httpStatus = httpStatus;
        }

        public LlmException(String message, Throwable cause, String code, int httpStatus) {
            super(message, cause);
            this.code = code;
            this.httpStatus = httpStatus;
        }
    }
}
