package com.rag.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Type;
import com.rag.config.VectorType;

import java.time.LocalDateTime;

@Entity
@Table(name = "document_chunks")
public class DocumentChunk {

    @Id
    private String id;

    @Column(nullable = false)
    private String documentId;

    @Column(nullable = false)
    private String tenantId;

    @Column(nullable = false)
    private Integer chunkIndex;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    private Integer pageNumber;

    private String sectionTitle;

    private Integer tokenCount;

    @Column(name = "embedding", columnDefinition = "vector")
    @Type(VectorType.class)
    private String embedding;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public DocumentChunk() {}

    public DocumentChunk(String id, String documentId, String tenantId, Integer chunkIndex,
                         String text, Integer pageNumber, String sectionTitle,
                         Integer tokenCount, String embedding, LocalDateTime createdAt) {
        this.id = id;
        this.documentId = documentId;
        this.tenantId = tenantId;
        this.chunkIndex = chunkIndex;
        this.text = text;
        this.pageNumber = pageNumber;
        this.sectionTitle = sectionTitle;
        this.tokenCount = tokenCount;
        this.embedding = embedding;
        this.createdAt = createdAt;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public Integer getChunkIndex() { return chunkIndex; }
    public void setChunkIndex(Integer chunkIndex) { this.chunkIndex = chunkIndex; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public Integer getPageNumber() { return pageNumber; }
    public void setPageNumber(Integer pageNumber) { this.pageNumber = pageNumber; }

    public String getSectionTitle() { return sectionTitle; }
    public void setSectionTitle(String sectionTitle) { this.sectionTitle = sectionTitle; }

    public Integer getTokenCount() { return tokenCount; }
    public void setTokenCount(Integer tokenCount) { this.tokenCount = tokenCount; }

    public String getEmbedding() { return embedding; }
    public void setEmbedding(String embedding) { this.embedding = embedding; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
