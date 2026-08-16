package com.rag.service;

import com.rag.entity.Conversation;
import com.rag.entity.Message;
import com.rag.repository.ConversationRepository;
import com.rag.repository.MessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    private ConversationService conversationService;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MessageRepository messageRepository;

    @BeforeEach
    void setUp() {
        conversationService = new ConversationService(conversationRepository, messageRepository);
        ReflectionTestUtils.setField(conversationService, "maxHistoryTurns", 6);
        ReflectionTestUtils.setField(conversationService, "tokenBudget", 8000);
    }

    @Test
    void testCreateConversation() {
        String tenantId = "tenant-1";
        String title = "Test Conversation";

        String conversationId = conversationService.createConversation(tenantId, title);

        assertNotNull(conversationId);
        verify(conversationRepository, times(1)).save(any(Conversation.class));
    }

    @Test
    void testAddUserMessage() {
        String conversationId = "conv-1";
        String tenantId = "tenant-1";
        String content = "What is the leave policy?";

        conversationService.addMessage(conversationId, tenantId, Message.MessageRole.USER, content, 10, null, null);

        verify(messageRepository, times(1)).save(any(Message.class));
        verify(conversationRepository, times(1)).findByIdAndTenantId(conversationId, tenantId);
    }

    @Test
    void testAddAssistantMessage() {
        String conversationId = "conv-1";
        String tenantId = "tenant-1";
        String content = "The leave policy allows 20 days...";

        conversationService.addMessage(conversationId, tenantId, Message.MessageRole.ASSISTANT, content, 20, "openai", 1200);

        verify(messageRepository, times(1)).save(any(Message.class));
    }

    @Test
    void testGetConversationHistory() {
        String conversationId = "conv-1";
        String tenantId = "tenant-1";

        List<Message> mockMessages = new ArrayList<>();
        mockMessages.add(createMessage("msg-1", "USER", "Question 1"));
        mockMessages.add(createMessage("msg-2", "ASSISTANT", "Answer 1"));

        when(messageRepository.findByConversationIdAndTenantId(conversationId, tenantId))
                .thenReturn(mockMessages);

        List<Message> history = conversationService.getConversationHistory(conversationId, tenantId);

        assertEquals(2, history.size());
        verify(messageRepository, times(1)).findByConversationIdAndTenantId(conversationId, tenantId);
    }

    @Test
    void testGetRecentHistory() {
        String conversationId = "conv-1";
        String tenantId = "tenant-1";

        List<Message> allMessages = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            allMessages.add(createMessage("msg-" + i, i % 2 == 0 ? "USER" : "ASSISTANT", "Message " + i));
        }

        when(messageRepository.findByConversationIdAndTenantId(conversationId, tenantId))
                .thenReturn(allMessages);

        List<Message> recentHistory = conversationService.getRecentHistory(conversationId, tenantId);

        assertTrue(recentHistory.size() <= 10);
    }

    @Test
    void testBuildContextPrompt() {
        List<Message> messages = new ArrayList<>();
        messages.add(createMessage("1", "USER", "What is the policy?"));
        messages.add(createMessage("2", "ASSISTANT", "The policy states..."));

        String prompt = conversationService.buildContextPrompt(messages);

        assertTrue(prompt.contains("Conversation history"));
        assertTrue(prompt.contains("User: What is the policy?"));
        assertTrue(prompt.contains("Assistant: The policy states..."));
    }

    @Test
    void testGetConversation() {
        String conversationId = "conv-1";
        String tenantId = "tenant-1";

        Conversation mockConversation = new Conversation();
        mockConversation.setId(conversationId);
        mockConversation.setTenantId(tenantId);

        when(conversationRepository.findByIdAndTenantId(conversationId, tenantId))
                .thenReturn(Optional.of(mockConversation));

        Optional<Conversation> result = conversationService.getConversation(conversationId, tenantId);

        assertTrue(result.isPresent());
        assertEquals(conversationId, result.get().getId());
    }

    @Test
    void testDeleteConversation() {
        String conversationId = "conv-1";
        String tenantId = "tenant-1";

        Conversation mockConversation = new Conversation();
        mockConversation.setId(conversationId);

        when(conversationRepository.findByIdAndTenantId(conversationId, tenantId))
                .thenReturn(Optional.of(mockConversation));

        conversationService.deleteConversation(conversationId, tenantId);

        verify(conversationRepository, times(1)).delete(mockConversation);
    }

    @Test
    void testGetConversationNotFound() {
        String conversationId = "conv-1";
        String tenantId = "tenant-1";

        when(conversationRepository.findByIdAndTenantId(conversationId, tenantId))
                .thenReturn(Optional.empty());

        Optional<Conversation> result = conversationService.getConversation(conversationId, tenantId);

        assertFalse(result.isPresent());
    }

    // Helper method
    private Message createMessage(String id, String role, String content) {
        Message message = new Message();
        message.setId(id);
        message.setRole(Message.MessageRole.valueOf(role));
        message.setContent(content);
        message.setCreatedAt(LocalDateTime.now());
        message.setTokenCount(10);
        return message;
    }
}
