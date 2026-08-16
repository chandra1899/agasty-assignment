package com.rag.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class ChatRequest {
    @JsonProperty("conversationId")
    private String conversationId;

    @JsonProperty("question")
    private String question;

    @JsonProperty("category")
    private String category;

    public ChatRequest() {}

    public ChatRequest(String conversationId, String question, String category) {
        this.conversationId = conversationId;
        this.question = question;
        this.category = category;
    }

    // Getters and Setters
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
}
