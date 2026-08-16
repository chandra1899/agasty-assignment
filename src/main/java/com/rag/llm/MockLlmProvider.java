package com.rag.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Random;

@Component
public class MockLlmProvider implements LlmProvider {

    private static final Logger logger = LoggerFactory.getLogger(MockLlmProvider.class);
    private static final String PROVIDER_NAME = "Mock (Testing)";

    private final Random random = new Random(42); // Deterministic seed for testing

    @Override
    public LlmResponse generateResponse(String prompt, LlmRequest request) {
        long startTime = System.currentTimeMillis();

        try {
            Thread.sleep(100 + random.nextInt(150)); // Simulate latency
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long latencyMs = System.currentTimeMillis() - startTime;

        String content = generateMockResponse(request.question);
        int inputTokens = estimateTokens(request.systemPrompt) + estimateTokens(request.question);
        int outputTokens = estimateTokens(content);

        logger.debug("Mock LLM response generated. Tokens: input={}, output={}, Latency: {}ms",
            inputTokens, outputTokens, latencyMs);

        return new LlmResponse(content, inputTokens, outputTokens, latencyMs, "mock-gpt-4");
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    @Override
    public boolean isConfigured() {
        return true; // Mock is always available
    }

    private String generateMockResponse(String question) {
        String[] responses = {
            "Based on the retrieved documents, the policy regarding your question is clearly outlined. " +
            "The key points are: 1) First, the document specifies that procedures must be followed as described. " +
            "2) Second, all participants are required to adhere to established guidelines. " +
            "3) Third, exceptions require formal approval from the designated authority. " +
            "The documentation provides additional examples and clarifications in the referenced sections.",

            "According to the documents provided, here is what you need to know: " +
            "The relevant section states that the matter is handled in accordance with established protocols. " +
            "Important considerations include timing, documentation requirements, and stakeholder notification. " +
            "For specific circumstances, please refer to the detailed guidance available in the referenced materials.",

            "The documents indicate that this topic is addressed as follows: " +
            "Primary responsibility lies with the designated department or individual. " +
            "The process involves multiple steps: preparation, execution, and validation. " +
            "Quality assurance measures are in place to ensure compliance with standards. " +
            "Additional information and examples are available in the supporting documentation.",

            "Based on the available information, the key aspects are: " +
            "First, there is a clear framework governing this activity. " +
            "Second, participants must complete necessary training and certifications. " +
            "Third, ongoing monitoring and reporting requirements apply. " +
            "The documents provide comprehensive details about implementation and best practices."
        };

        return responses[random.nextInt(responses.length)];
    }

    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return Math.max(1, text.length() / 4);
    }
}
