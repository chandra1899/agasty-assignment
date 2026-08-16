package com.rag.service;

import com.rag.dto.ChatResponse;
import com.rag.entity.Message;
import com.rag.entity.MessageSource;
import com.rag.llm.LlmProvider;
import com.rag.repository.MessageSourceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ChatService {

    private static final Logger logger = LoggerFactory.getLogger(ChatService.class);

    private final RetrievalService retrievalService;
    private final ConversationService conversationService;
    private final MessageSourceRepository messageSourceRepository;
    private final LlmService llmService;

    @Value("${app.retrieval.similarity-threshold:0.6}")
    private double similarityThreshold;

    @Value("${app.llm.provider:openai}")
    private String llmProviderConfig;

    @Value("${app.llm.max-tokens:1024}")
    private int maxTokens;

    @Value("${app.llm.temperature:0.7}")
    private double temperature;

    public ChatService(RetrievalService retrievalService,
                       ConversationService conversationService,
                       MessageSourceRepository messageSourceRepository,
                       LlmService llmService) {
        this.retrievalService = retrievalService;
        this.conversationService = conversationService;
        this.messageSourceRepository = messageSourceRepository;
        this.llmService = llmService;
    }

    @Transactional
    public ChatResponse chat(String tenantId, String question, String conversationId, String category) {
        long startTime = System.currentTimeMillis();
        logger.info("\n========== CHAT REQUEST START ==========");
        logger.info("Question: {}", question);
        logger.info("Tenant: {}, Conversation: {}, Category: {}", tenantId, conversationId, category);

        // Create conversation if needed
        if (conversationId == null) {
            conversationId = conversationService.createConversation(tenantId, null);
            logger.info("✓ Created new conversation: {}", conversationId);
        }

        // Step 1: Add user message to history
        conversationService.addMessage(conversationId, tenantId, Message.MessageRole.USER, question, estimateTokens(question), null, null);
        logger.debug("[STEP 1/3] User message saved to history");

        // Step 2: Retrieve relevant chunks
        logger.info("[STEP 2/3] Retrieving relevant chunks (threshold: {})", similarityThreshold);
        long retrievalStart = System.currentTimeMillis();
        RetrievalService.RetrievalResult retrievalResult = retrievalService.retrieve(tenantId, question, category);
        long retrievalLatency = System.currentTimeMillis() - retrievalStart;
        logger.info("✓ Retrieved {} chunks in {}ms", retrievalResult.chunks.size(), retrievalLatency);
        if (!retrievalResult.chunks.isEmpty()) {
            retrievalResult.chunks.forEach(chunk ->
                logger.info("  - Doc: {}, Page: {}, Similarity: {:.4f}", chunk.getDocumentTitle(), chunk.getPageNumber(), chunk.getSimilarityScore())
            );
        }

        // Step 3: Check if we have grounding
        if (retrievalResult.chunks.isEmpty()) {
            logger.warn("⚠ GROUNDING GATE: No chunks found above threshold - returning refusal without LLM call");
            String answer = "I couldn't find relevant information in the documents to answer this question.";
            conversationService.addMessage(conversationId, tenantId, Message.MessageRole.ASSISTANT, answer, estimateTokens(answer), "grounding-gate", (int) (System.currentTimeMillis() - startTime));
            return buildResponse(conversationId, answer, new ArrayList<>(), retrievalLatency, 0, 0, 0, 0.0);
        }

        // Step 3: Get conversation history
        logger.info("[STEP 3/3] Building prompt and calling Gemini LLM...");
        List<Message> history = conversationService.getRecentHistory(conversationId, tenantId);
        String contextPrompt = conversationService.buildContextPrompt(history);
        logger.info("  - Conversation history: {} messages", history.size());

        // Step 4: Build prompt with context
        String systemPrompt = buildSystemPrompt(retrievalResult.chunks);
        String userPrompt = buildUserPrompt(question, retrievalResult.chunks, contextPrompt);
        logger.info("  - System prompt: {} chars", systemPrompt.length());
        logger.info("  - User prompt: {} chars", userPrompt.length());

        // Step 5: Call LLM (Gemini)
        logger.info("→ Calling {} LLM with max_tokens={}, temperature={}", llmProviderConfig, maxTokens, temperature);
        long modelStart = System.currentTimeMillis();
        LlmProvider.LlmRequest llmRequest = new LlmProvider.LlmRequest(
                question,
                systemPrompt,
                contextPrompt,
                maxTokens,
                temperature
        );

        LlmProvider.LlmResponse llmResponse;
        try {
            llmResponse = llmService.generateResponse(systemPrompt, llmRequest);
            logger.info("✓ LLM response received");
        } catch (LlmProvider.LlmException e) {
            logger.error("❌ LLM CALL FAILED: {}", e.getMessage(), e);
            String errorAnswer = "I encountered an error while processing your question. Please try again later.";
            conversationService.addMessage(conversationId, tenantId, Message.MessageRole.ASSISTANT, errorAnswer, estimateTokens(errorAnswer), llmService.getProviderName(), (int)(System.currentTimeMillis() - modelStart));
            logger.info("========== CHAT REQUEST END (ERROR) ==========\n");
            return buildResponse(conversationId, errorAnswer, new ArrayList<>(), retrievalLatency, System.currentTimeMillis() - modelStart, 0, 0, 0.0);
        }

        long modelLatency = System.currentTimeMillis() - modelStart;
        String answer = llmResponse.content;
        int inputTokens = llmResponse.inputTokens;
        int outputTokens = llmResponse.outputTokens;
        double estimatedCost = calculateCost(inputTokens, outputTokens);

        logger.info("✓ Generated answer in {}ms | Tokens: {}→{} | Cost: ${}", modelLatency, inputTokens, outputTokens, String.format("%.6f", estimatedCost));

        // Build source citations
        ChatResponse.SourceCitation[] sources = new ChatResponse.SourceCitation[retrievalResult.chunks.size()];
        for (int i = 0; i < retrievalResult.chunks.size(); i++) {
            RetrievalService.RetrievedChunk chunk = retrievalResult.chunks.get(i);
            sources[i] = new ChatResponse.SourceCitation(
                    chunk.getDocumentTitle(),
                    chunk.getPageNumber(),
                    truncateText(chunk.getText(), 200),
                    chunk.getSimilarityScore()
            );
        }

        // Step 6: Add assistant message to history with sources
        String messageId = saveAssistantMessage(conversationId, tenantId, answer, inputTokens + outputTokens, modelLatency);
        saveMessageSources(messageId, retrievalResult.chunks);
        logger.info("✓ Assistant message saved with {} sources", sources.length);

        long totalTime = System.currentTimeMillis() - startTime;
        logger.info("========== CHAT REQUEST END (SUCCESS) ==========");
        logger.info("Total time: {}ms (retrieval: {}ms, llm: {}ms)", totalTime, retrievalLatency, modelLatency);
        logger.info("Answer: {}\n", answer.length() > 100 ? answer.substring(0, 100) + "..." : answer);

        return buildResponse(conversationId, answer, List.of(sources), retrievalLatency, modelLatency, inputTokens, outputTokens, estimatedCost);
    }

    private String buildSystemPrompt(List<RetrievalService.RetrievedChunk> chunks) {
        return """
                You are a helpful assistant that answers questions based on provided documents.

                IMPORTANT INSTRUCTIONS:
                1. Answer ONLY based on the provided document excerpts
                2. If the documents don't contain information to answer the question, say "I don't have this information"
                3. Always cite which document your answer comes from
                4. Do not make up or infer information not explicitly in the documents
                5. Be concise and accurate

                Document excerpts provided below:
                """ + String.join("\n\n", chunks.stream()
                .map(c -> String.format("Document: %s (Page %d)\n%s", c.getDocumentTitle(), c.getPageNumber(), c.getText()))
                .toList());
    }

    private String buildUserPrompt(String question, List<RetrievalService.RetrievedChunk> chunks, String contextPrompt) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Question: ").append(question).append("\n\n");

        if (!contextPrompt.isEmpty()) {
            prompt.append(contextPrompt).append("\n\n");
        }

        prompt.append("Based on the provided documents, please answer the question above.");

        return prompt.toString();
    }

    @Transactional
    private String saveAssistantMessage(String conversationId, String tenantId, String answer, int tokenCount, long latencyMs) {
        return conversationService.addMessage(conversationId, tenantId, Message.MessageRole.ASSISTANT, answer, tokenCount, llmService.getProviderName(), (int) latencyMs);
    }

    @Transactional
    private void saveMessageSources(String messageId, List<RetrievalService.RetrievedChunk> chunks) {
        for (RetrievalService.RetrievedChunk chunk : chunks) {
            MessageSource source = new MessageSource();
            source.setId(UUID.randomUUID().toString());
            source.setMessageId(messageId);
            source.setChunkId(chunk.getChunkId());
            source.setSimilarityScore(BigDecimal.valueOf(chunk.getSimilarityScore()));
            source.setSnippet(truncateText(chunk.getText(), 500));
            source.setCreatedAt(LocalDateTime.now());

            messageSourceRepository.save(source);
        }
    }

    private ChatResponse buildResponse(String conversationId, String answer, List<ChatResponse.SourceCitation> sources,
                                       long retrievalLatency, long modelLatency, int inputTokens, int outputTokens, double cost) {
        return new ChatResponse(
                conversationId,
                answer,
                sources,
                retrievalLatency,
                modelLatency,
                inputTokens,
                outputTokens,
                cost
        );
    }

    private int estimateTokens(String text) {
        // Rough estimate: ~4 characters per token
        return Math.max(1, text.length() / 4);
    }

    private double calculateCost(int inputTokens, int outputTokens) {
        // Different models have different costs for input vs output
        // For OpenAI: input = $0.01/1k, output = $0.03/1k
        // For Anthropic: input = $0.003/1k, output = $0.015/1k
        // For Gemini: input = $0.0005/1k, output = $0.0015/1k
        // Using average: 0.01 per 1k tokens for input, 0.03 per 1k for output
        double inputCost = (inputTokens * 0.01) / 1000.0;
        double outputCost = (outputTokens * 0.03) / 1000.0;
        return inputCost + outputCost;
    }

    private String truncateText(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }
}
