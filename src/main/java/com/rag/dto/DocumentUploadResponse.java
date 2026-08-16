package com.rag.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class DocumentUploadResponse {
    @JsonProperty("id")
    private String id;

    @JsonProperty("status")
    private String status;

    @JsonProperty("message")
    private String message;

    public DocumentUploadResponse() {}

    public DocumentUploadResponse(String id, String status, String message) {
        this.id = id;
        this.status = status;
        this.message = message;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
