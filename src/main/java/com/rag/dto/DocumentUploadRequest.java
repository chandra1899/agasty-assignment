package com.rag.dto;

public class DocumentUploadRequest {
    private String title;
    private String category;

    public DocumentUploadRequest() {}

    public DocumentUploadRequest(String title, String category) {
        this.title = title;
        this.category = category;
    }

    // Getters and Setters
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
}
