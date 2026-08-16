package com.rag.service;

import com.rag.dto.ChatResponse;
import com.rag.entity.Message;
import com.rag.entity.MessageSource;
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

    @Value("${app.retrieval.similarity-threshold:0.6}")
    private double similarityThreshold;

    @Value("${app.llm.provider:openai}")
    private String llmProvider;

    @Value("${app.embedding.cost-per-1k-tokens:0.02}")
    private double costPer1kTokens;

    public ChatService(RetrievalService retrievalService,
                       ConversationService conversationService,
                       MessageSourceRepository messageSourceRepository) {
        this.retrievalService = retrievalService;
        this.conversationService = conversationService;
        this.messageSourceRepository = messageSourceRepository;
    }

    @Transactional
    public ChatResponse chat(String tenantId, String question, String conversationId, String category) {
        long startTime = System.currentTimeMillis();
        logger.info("Chat request: conversationId={}, question={}, tenant={}", conversationId, question, tenantId);

        // Create conversation if needed
        if (conversationId == null) {
            conversationId = conversationService.createConversation(tenantId, null);
            logger.debug("Created new conversation: {}", conversationId);
        }

        // Step 1: Add user message to history
        conversationService.addMessage(conversationId, tenantId, Message.MessageRole.USER, question, estimateTokens(question), null, null);

        // Step 2: Retrieve relevant chunks
        long retrievalStart = System.currentTimeMillis();
        RetrievalService.RetrievalResult retrievalResult = retrievalService.retrieve(tenantId, question, category);
        long retrievalLatency = System.currentTimeMillis() - retrievalStart;
        logger.debug("Retrieved {} chunks in {}ms", retrievalResult.chunks.size(), retrievalLatency);

        // Step 3: Check if we have grounding
        if (retrievalResult.chunks.isEmpty()) {
            logger.info("No chunks found above threshold for question: {}", question);
            String answer = "I couldn't find relevant information in the documents to answer this question.";

            // Still add assistant response to history
            conversationService.addMessage(conversationId, tenantId, Message.MessageRole.ASSISTANT, answer, estimateTokens(answer), llmProvider, (int) (System.currentTimeMillis() - startTime));

            return buildResponse(conversationId, answer, new ArrayList<>(), retrievalLatency, 0, 0, 0, 0.0);
        }

        // Step 4: Get conversation history
        List<Message> history = conversationService.getRecentHistory(conversationId, tenantId);
        String contextPrompt = conversationService.buildContextPrompt(history);

        // Step 5: Build prompt with context
        String systemPrompt = buildSystemPrompt(retrievalResult.chunks);
        String fullPrompt = buildUserPrompt(question, retrievalResult.chunks, contextPrompt);

        logger.debug("System prompt length: {}, user prompt length: {}", systemPrompt.length(), fullPrompt.length());

        // Step 6: Call LLM (for now, generate mock response)
        long modelStart = System.currentTimeMillis();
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

        String answer = generateAnswer(systemPrompt, fullPrompt, sources);
        long modelLatency = System.currentTimeMillis() - modelStart;

        int inputTokens = estimateTokens(systemPrompt + fullPrompt);
        int outputTokens = estimateTokens(answer);
        double estimatedCost = calculateCost(inputTokens + outputTokens);

        logger.info("Generated answer in {}ms (input: {} tokens, output: {} tokens)", modelLatency, inputTokens, outputTokens);

        // Step 7: Add assistant message to history with sources
        String messageId = saveAssistantMessage(conversationId, tenantId, answer, inputTokens + outputTokens, modelLatency);
        saveMessageSources(messageId, retrievalResult.chunks);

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

    private String generateAnswer(String systemPrompt, String userPrompt, ChatResponse.SourceCitation[] sources) {
        // TODO: Replace with actual LLM call (OpenAI, Anthropic, etc.)
        // For now, generate a mock answer based on sources
        StringBuilder answer = new StringBuilder();

        if (sources.length > 0) {
            answer.append("Based on the documents, ");
            answer.append(String.format("according to %s (page %d), ", sources[0].getDocumentTitle(), sources[0].getPageNumber()));
            answer.append("this information is covered in the provided documents. ");

            if (sources.length > 1) {
                answer.append("Additional related information can be found in ");
                for (int i = 1; i < Math.min(sources.length, 3); i++) {
                    answer.append(sources[i].getDocumentTitle());
                    if (i < Math.min(sources.length - 1, 2)) answer.append(", ");
                }
                answer.append(".");
            }
        }

        return answer.toString();
    }

    @Transactional
    private String saveAssistantMessage(String conversationId, String tenantId, String answer, int tokenCount, long latencyMs) {
        String messageId = UUID.randomUUID().toString();
        conversationService.addMessage(conversationId, tenantId, Message.MessageRole.ASSISTANT, answer, tokenCount, llmProvider, (int) latencyMs);
        return messageId;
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

    private double calculateCost(int tokenCount) {
        // Cost per token = costPer1kTokens / 1000
        return (tokenCount * costPer1kTokens) / 1000.0;
    }

    private String truncateText(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }
}
