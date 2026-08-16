package com.rag.service;

import com.rag.llm.LlmProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LlmService {

    private static final Logger logger = LoggerFactory.getLogger(LlmService.class);

    @Value("${app.llm.provider:gemini}")
    private String providerConfig;

    private final List<LlmProvider> providers;

    public LlmService(List<LlmProvider> providers) {
        this.providers = providers;
    }

    public LlmProvider.LlmResponse generateResponse(String prompt, LlmProvider.LlmRequest request) {
        LlmProvider provider = selectProvider();
        logger.info("Using LLM provider: {}", provider.getProviderName());
        return provider.generateResponse(prompt, request);
    }

    public String getProviderName() {
        return selectProvider().getProviderName();
    }

    private LlmProvider selectProvider() {
        String normalized = normalizeProviderName(providerConfig);

        // Find configured provider (required to be configured)
        for (LlmProvider provider : providers) {
            if (isMatchingProvider(provider, normalized)) {
                if (!provider.isConfigured()) {
                    throw new IllegalStateException("Configured LLM provider '" + providerConfig +
                            "' is not properly configured. Check API keys in environment variables.");
                }
                return provider;
            }
        }

        throw new IllegalStateException("LLM provider '" + providerConfig + "' not found. Available providers: gemini, openai, anthropic");
    }

    private boolean isMatchingProvider(LlmProvider provider, String normalized) {
        String providerName = normalizeProviderName(provider.getProviderName());
        return providerName.contains(normalized) || normalized.contains(providerName);
    }

    private String normalizeProviderName(String name) {
        if (name == null) return "";
        return name.toLowerCase()
            .replaceAll("[^a-z0-9]", "")
            .trim();
    }
}
