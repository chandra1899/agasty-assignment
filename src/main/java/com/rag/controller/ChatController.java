package com.rag.controller;

import com.rag.dto.ApiResponse;
import com.rag.dto.ChatRequest;
import com.rag.dto.ChatResponse;
import com.rag.exception.ResourceNotFoundException;
import com.rag.exception.ValidationException;
import com.rag.service.ChatService;
import com.rag.service.ConversationService;
import com.rag.entity.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private static final Logger logger = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;
    private final ConversationService conversationService;

    public ChatController(ChatService chatService, ConversationService conversationService) {
        this.chatService = chatService;
        this.conversationService = conversationService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ChatResponse>> chat(
            @RequestBody ChatRequest request,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        String correlationId = MDC.get("correlationId");

        // Validate request
        if (request.getQuestion() == null || request.getQuestion().isBlank()) {
            throw new ValidationException("Question cannot be empty");
        }

        if (request.getQuestion().length() > 10000) {
            throw new ValidationException("Question is too long (max 10000 characters)");
        }

        logger.info("Chat request: conversationId={}, tenant={} [{}]",
                   request.getConversationId(), tenantId, correlationId);

        try {
            ChatResponse response = chatService.chat(
                    tenantId,
                    request.getQuestion(),
                    request.getConversationId(),
                    request.getCategory()
            );

            logger.info("Chat response generated [{}]", correlationId);

            return ResponseEntity.ok(ApiResponse.success(response, correlationId));

        } catch (Exception e) {
            logger.error("Error processing chat request [{}]", correlationId, e);
            throw e;
        }
    }

    @GetMapping("/conversations/{conversationId}")
    public ResponseEntity<ApiResponse<ConversationHistoryResponse>> getConversationHistory(
            @PathVariable String conversationId,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        String correlationId = MDC.get("correlationId");

        if (conversationId == null || conversationId.isBlank()) {
            throw new ValidationException("Conversation ID cannot be empty");
        }

        logger.info("Fetching conversation history: {} (tenant: {}) [{}]",
                   conversationId, tenantId, correlationId);

        Optional<com.rag.entity.Conversation> conversation = conversationService.getConversation(conversationId, tenantId);

        if (conversation.isEmpty()) {
            logger.warn("Conversation not found: {} (tenant: {}) [{}]",
                       conversationId, tenantId, correlationId);
            throw new ResourceNotFoundException("Conversation", conversationId);
        }

        List<Message> messages = conversationService.getConversationHistory(conversationId, tenantId);

        ConversationHistoryResponse response = new ConversationHistoryResponse(
                conversationId,
                conversation.get().getTitle(),
                messages.stream()
                        .map(msg -> new MessageResponse(
                            msg.getRole().toString(),
                            msg.getContent(),
                            msg.getCreatedAt()
                        ))
                        .toList()
        );

        logger.debug("Conversation history fetched: {} messages [{}]", messages.size(), correlationId);

        return ResponseEntity.ok(ApiResponse.success(response, correlationId));
    }

    @DeleteMapping("/conversations/{conversationId}")
    public ResponseEntity<ApiResponse<Void>> deleteConversation(
            @PathVariable String conversationId,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        String correlationId = MDC.get("correlationId");

        if (conversationId == null || conversationId.isBlank()) {
            throw new ValidationException("Conversation ID cannot be empty");
        }

        logger.info("Deleting conversation: {} (tenant: {}) [{}]",
                   conversationId, tenantId, correlationId);

        Optional<com.rag.entity.Conversation> conversation = conversationService.getConversation(conversationId, tenantId);

        if (conversation.isEmpty()) {
            logger.warn("Conversation not found for deletion: {} (tenant: {}) [{}]",
                       conversationId, tenantId, correlationId);
            throw new ResourceNotFoundException("Conversation", conversationId);
        }

        conversationService.deleteConversation(conversationId, tenantId);

        logger.info("Conversation deleted successfully [{}]", correlationId);

        return ResponseEntity.noContent().build();
    }

    // Inner response classes
    public static class ConversationHistoryResponse {
        private String conversationId;
        private String title;
        private List<MessageResponse> messages;

        public ConversationHistoryResponse(String conversationId, String title, List<MessageResponse> messages) {
            this.conversationId = conversationId;
            this.title = title;
            this.messages = messages;
        }

        public String getConversationId() { return conversationId; }
        public void setConversationId(String conversationId) { this.conversationId = conversationId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public List<MessageResponse> getMessages() { return messages; }
        public void setMessages(List<MessageResponse> messages) { this.messages = messages; }
    }

    public static class MessageResponse {
        private String role;
        private String content;
        private LocalDateTime timestamp;

        public MessageResponse(String role, String content, LocalDateTime timestamp) {
            this.role = role;
            this.content = content;
            this.timestamp = timestamp;
        }

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public LocalDateTime getTimestamp() { return timestamp; }
        public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    }
}
