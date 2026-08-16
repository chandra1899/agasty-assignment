package com.rag.util;

import com.rag.entity.*;

import java.time.LocalDateTime;
import java.util.UUID;

public class TestFixtures {

    public static final String TEST_TENANT_ID = "test-tenant-1";

    // Document fixtures
    public static Document createTestDocument() {
        return createTestDocument(UUID.randomUUID().toString(), "Test Document");
    }

    public static Document createTestDocument(String id, String title) {
        Document doc = new Document();
        doc.setId(id);
        doc.setTenantId(TEST_TENANT_ID);
        doc.setTitle(title);
        doc.setFilename(title + ".pdf");
        doc.setFileSizeBytes(10240L);
        doc.setStatus(Document.DocumentStatus.READY);
        doc.setContentHash("hash-" + id);
        doc.setCreatedAt(LocalDateTime.now());
        doc.setUpdatedAt(LocalDateTime.now());
        return doc;
    }

    // Document chunk fixtures
    public static DocumentChunk createTestChunk(String documentId, int index) {
        return createTestChunk(
                UUID.randomUUID().toString(),
                documentId,
                index,
                "This is test chunk content number " + index
        );
    }

    public static DocumentChunk createTestChunk(String id, String documentId, int index, String text) {
        DocumentChunk chunk = new DocumentChunk();
        chunk.setId(id);
        chunk.setDocumentId(documentId);
        chunk.setTenantId(TEST_TENANT_ID);
        chunk.setChunkIndex(index);
        chunk.setText(text);
        chunk.setPageNumber(1);
        chunk.setSectionTitle("Section");
        chunk.setTokenCount(10);
        chunk.setEmbedding("[0.1, 0.2, 0.3]"); // Mock embedding
        chunk.setCreatedAt(LocalDateTime.now());
        return chunk;
    }

    // Conversation fixtures
    public static Conversation createTestConversation() {
        return createTestConversation(UUID.randomUUID().toString(), "Test Conversation");
    }

    public static Conversation createTestConversation(String id, String title) {
        Conversation conversation = new Conversation();
        conversation.setId(id);
        conversation.setTenantId(TEST_TENANT_ID);
        conversation.setTitle(title);
        conversation.setCreatedAt(LocalDateTime.now());
        return conversation;
    }

    // Message fixtures
    public static Message createTestMessage(String conversationId, Message.MessageRole role, String content) {
        return createTestMessage(
                UUID.randomUUID().toString(),
                conversationId,
                role,
                content
        );
    }

    public static Message createTestMessage(String id, String conversationId, Message.MessageRole role, String content) {
        Message message = new Message();
        message.setId(id);
        message.setConversationId(conversationId);
        message.setTenantId(TEST_TENANT_ID);
        message.setRole(role);
        message.setContent(content);
        message.setTokenCount(10);
        message.setModel("test-model");
        message.setLatencyMs(100);
        message.setCreatedAt(LocalDateTime.now());
        return message;
    }

    // Message source fixtures
    public static MessageSource createTestMessageSource(String messageId, String chunkId) {
        return createTestMessageSource(
                UUID.randomUUID().toString(),
                messageId,
                chunkId
        );
    }

    public static MessageSource createTestMessageSource(String id, String messageId, String chunkId) {
        MessageSource source = new MessageSource();
        source.setId(id);
        source.setMessageId(messageId);
        source.setChunkId(chunkId);
        source.setSimilarityScore(java.math.BigDecimal.valueOf(0.85));
        source.setSnippet("Test snippet");
        source.setCreatedAt(LocalDateTime.now());
        return source;
    }

    // Test data builders
    public static class DocumentBuilder {
        private String id = UUID.randomUUID().toString();
        private String title = "Test Document";
        private String category = "TEST";
        private String filename = "test.pdf";
        private Long fileSizeBytes = 10240L;
        private Document.DocumentStatus status = Document.DocumentStatus.READY;

        public DocumentBuilder withTitle(String title) {
            this.title = title;
            return this;
        }

        public DocumentBuilder withStatus(Document.DocumentStatus status) {
            this.status = status;
            return this;
        }

        public DocumentBuilder withCategory(String category) {
            this.category = category;
            return this;
        }

        public Document build() {
            Document doc = new Document();
            doc.setId(id);
            doc.setTenantId(TEST_TENANT_ID);
            doc.setTitle(title);
            doc.setCategory(category);
            doc.setFilename(filename);
            doc.setFileSizeBytes(fileSizeBytes);
            doc.setStatus(status);
            doc.setCreatedAt(LocalDateTime.now());
            doc.setUpdatedAt(LocalDateTime.now());
            return doc;
        }
    }

    public static class MessageBuilder {
        private String id = UUID.randomUUID().toString();
        private String conversationId = UUID.randomUUID().toString();
        private Message.MessageRole role = Message.MessageRole.USER;
        private String content = "Test message";
        private Integer tokenCount = 10;

        public MessageBuilder withRole(Message.MessageRole role) {
            this.role = role;
            return this;
        }

        public MessageBuilder withContent(String content) {
            this.content = content;
            return this;
        }

        public MessageBuilder withConversationId(String conversationId) {
            this.conversationId = conversationId;
            return this;
        }

        public Message build() {
            Message message = new Message();
            message.setId(id);
            message.setConversationId(conversationId);
            message.setTenantId(TEST_TENANT_ID);
            message.setRole(role);
            message.setContent(content);
            message.setTokenCount(tokenCount);
            message.setCreatedAt(LocalDateTime.now());
            return message;
        }
    }
}
