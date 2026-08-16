package com.rag.service;

import com.rag.entity.Conversation;
import com.rag.entity.Message;
import com.rag.repository.ConversationRepository;
import com.rag.repository.MessageRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;

    @Value("${app.conversation.max-history-turns:6}")
    private int maxHistoryTurns;

    @Value("${app.conversation.token-budget:8000}")
    private int tokenBudget;

    public ConversationService(ConversationRepository conversationRepository,
                               MessageRepository messageRepository) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
    }

    @Transactional
    public String createConversation(String tenantId, String title) {
        Conversation conversation = new Conversation();
        conversation.setId(UUID.randomUUID().toString());
        conversation.setTenantId(tenantId);
        conversation.setTitle(title != null ? title : "Conversation");
        conversation.setCreatedAt(LocalDateTime.now());

        conversationRepository.save(conversation);
        return conversation.getId();
    }

    @Transactional
    public String addMessage(String conversationId, String tenantId, Message.MessageRole role,
                           String content, Integer tokenCount, String model, Integer latencyMs) {
        Message message = new Message();
        String messageId = UUID.randomUUID().toString();
        message.setId(messageId);
        message.setConversationId(conversationId);
        message.setTenantId(tenantId);
        message.setRole(role);
        message.setContent(content);
        message.setTokenCount(tokenCount);
        message.setModel(model);
        message.setLatencyMs(latencyMs);
        message.setCreatedAt(LocalDateTime.now());

        messageRepository.save(message);

        // Update conversation's last message time
        Optional<Conversation> conv = conversationRepository.findByIdAndTenantId(conversationId, tenantId);
        if (conv.isPresent()) {
            Conversation conversation = conv.get();
            conversation.setLastMessageAt(LocalDateTime.now());
            conversationRepository.save(conversation);
        }

        return messageId;
    }

    @Transactional(readOnly = true)
    public List<Message> getConversationHistory(String conversationId, String tenantId) {
        return messageRepository.findByConversationIdAndTenantId(conversationId, tenantId);
    }

    @Transactional(readOnly = true)
    public List<Message> getRecentHistory(String conversationId, String tenantId) {
        // Get last N turns, but respect token budget
        List<Message> allMessages = messageRepository.findByConversationIdAndTenantId(conversationId, tenantId);

        if (allMessages.isEmpty()) {
            return allMessages;
        }

        // Reverse to get most recent first
        Collections.reverse(allMessages);

        // Take up to maxHistoryTurns
        List<Message> recentMessages = new ArrayList<>();
        int totalTokens = 0;

        for (Message msg : allMessages) {
            int msgTokens = msg.getTokenCount() != null ? msg.getTokenCount() : 50; // Estimate if missing
            if (totalTokens + msgTokens > tokenBudget) {
                break;
            }

            recentMessages.add(msg);
            totalTokens += msgTokens;

            if (recentMessages.size() >= maxHistoryTurns) {
                break;
            }
        }

        // Reverse back to chronological order
        Collections.reverse(recentMessages);
        return recentMessages;
    }

    @Transactional(readOnly = true)
    public String buildContextPrompt(List<Message> history) {
        if (history.isEmpty()) {
            return "";
        }

        StringBuilder prompt = new StringBuilder("\n\nConversation history:\n");
        for (Message msg : history) {
            String role = msg.getRole() == Message.MessageRole.USER ? "User" : "Assistant";
            prompt.append(role).append(": ").append(msg.getContent()).append("\n");
        }

        return prompt.toString();
    }

    @Transactional(readOnly = true)
    public Optional<Conversation> getConversation(String conversationId, String tenantId) {
        return conversationRepository.findByIdAndTenantId(conversationId, tenantId);
    }

    @Transactional
    public void deleteConversation(String conversationId, String tenantId) {
        Optional<Conversation> conv = conversationRepository.findByIdAndTenantId(conversationId, tenantId);
        if (conv.isPresent()) {
            conversationRepository.delete(conv.get());
        }
    }
}
