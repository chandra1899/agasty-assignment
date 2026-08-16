package com.rag.dto;

import com.rag.entity.Document;

import java.time.LocalDateTime;

public class DocumentResponse {
    private String id;
    private String title;
    private String category;
    private String filename;
    private Long fileSizeBytes;
    private String status;
    private Integer chunkCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public DocumentResponse() {}

    public DocumentResponse(String id, String title, String category, String filename,
                           Long fileSizeBytes, String status, Integer chunkCount,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.filename = filename;
        this.fileSizeBytes = fileSizeBytes;
        this.status = status;
        this.chunkCount = chunkCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static DocumentResponse from(Document document, Integer chunkCount) {
        return new DocumentResponse(
                document.getId(),
                document.getTitle(),
                document.getCategory(),
                document.getFilename(),
                document.getFileSizeBytes(),
                document.getStatus().toString(),
                chunkCount,
                document.getCreatedAt(),
                document.getUpdatedAt()
        );
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }

    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getChunkCount() { return chunkCount; }
    public void setChunkCount(Integer chunkCount) { this.chunkCount = chunkCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
