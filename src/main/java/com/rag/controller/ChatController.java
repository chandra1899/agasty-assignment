package com.rag.controller;

import com.rag.dto.ChatRequest;
import com.rag.dto.ChatResponse;
import com.rag.service.ChatService;
import com.rag.service.ConversationService;
import com.rag.entity.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    public ResponseEntity<ChatResponse> chat(
            @RequestBody ChatRequest request,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        try {
            if (request.getQuestion() == null || request.getQuestion().isBlank()) {
                return ResponseEntity.badRequest().build();
            }

            logger.info("Chat request: conversationId={}, tenant={}", request.getConversationId(), tenantId);

            ChatResponse response = chatService.chat(
                    tenantId,
                    request.getQuestion(),
                    request.getConversationId(),
                    request.getCategory()
            );

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error processing chat request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/conversations/{conversationId}")
    public ResponseEntity<ConversationHistoryResponse> getConversationHistory(
            @PathVariable String conversationId,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        try {
            Optional<com.rag.entity.Conversation> conversation = conversationService.getConversation(conversationId, tenantId);

            if (conversation.isEmpty()) {
                logger.warn("Conversation not found: {} (tenant: {})", conversationId, tenantId);
                return ResponseEntity.notFound().build();
            }

            List<Message> messages = conversationService.getConversationHistory(conversationId, tenantId);

            ConversationHistoryResponse response = new ConversationHistoryResponse(
                    conversationId,
                    conversation.get().getTitle(),
                    messages.stream()
                            .map(msg -> new MessageResponse(msg.getRole().toString(), msg.getContent(), msg.getCreatedAt()))
                            .toList()
            );

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error retrieving conversation history", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @DeleteMapping("/conversations/{conversationId}")
    public ResponseEntity<Void> deleteConversation(
            @PathVariable String conversationId,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        try {
            Optional<com.rag.entity.Conversation> conversation = conversationService.getConversation(conversationId, tenantId);

            if (conversation.isEmpty()) {
                logger.warn("Conversation not found for deletion: {} (tenant: {})", conversationId, tenantId);
                return ResponseEntity.notFound().build();
            }

            logger.info("Deleting conversation: {} (tenant: {})", conversationId, tenantId);
            conversationService.deleteConversation(conversationId, tenantId);

            return ResponseEntity.noContent().build();

        } catch (Exception e) {
            logger.error("Error deleting conversation", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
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
        private java.time.LocalDateTime timestamp;

        public MessageResponse(String role, String content, java.time.LocalDateTime timestamp) {
            this.role = role;
            this.content = content;
            this.timestamp = timestamp;
        }

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public java.time.LocalDateTime getTimestamp() { return timestamp; }
        public void setTimestamp(java.time.LocalDateTime timestamp) { this.timestamp = timestamp; }
    }
}
