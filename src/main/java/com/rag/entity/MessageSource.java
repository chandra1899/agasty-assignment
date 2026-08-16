package com.rag.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "message_sources")
public class MessageSource {

    @Id
    private String id;

    @Column(nullable = false)
    private String messageId;

    @Column(nullable = false)
    private String chunkId;

    private BigDecimal similarityScore;

    @Column(columnDefinition = "TEXT")
    private String snippet;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MessageSource() {}

    public MessageSource(String id, String messageId, String chunkId, BigDecimal similarityScore,
                        String snippet, LocalDateTime createdAt) {
        this.id = id;
        this.messageId = messageId;
        this.chunkId = chunkId;
        this.similarityScore = similarityScore;
        this.snippet = snippet;
        this.createdAt = createdAt;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }

    public String getChunkId() { return chunkId; }
    public void setChunkId(String chunkId) { this.chunkId = chunkId; }

    public BigDecimal getSimilarityScore() { return similarityScore; }
    public void setSimilarityScore(BigDecimal similarityScore) { this.similarityScore = similarityScore; }

    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
