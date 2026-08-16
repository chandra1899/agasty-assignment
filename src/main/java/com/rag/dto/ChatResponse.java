package com.rag.dto;

import java.util.List;

public class ChatResponse {
    private String conversationId;
    private String answer;
    private List<SourceCitation> sources;
    private Long retrievalLatencyMs;
    private Long modelLatencyMs;
    private Integer inputTokens;
    private Integer outputTokens;
    private Double estimatedCost;

    public ChatResponse() {}

    public ChatResponse(String conversationId, String answer, List<SourceCitation> sources,
                       Long retrievalLatencyMs, Long modelLatencyMs, Integer inputTokens,
                       Integer outputTokens, Double estimatedCost) {
        this.conversationId = conversationId;
        this.answer = answer;
        this.sources = sources;
        this.retrievalLatencyMs = retrievalLatencyMs;
        this.modelLatencyMs = modelLatencyMs;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.estimatedCost = estimatedCost;
    }

    // Getters and Setters
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }

    public List<SourceCitation> getSources() { return sources; }
    public void setSources(List<SourceCitation> sources) { this.sources = sources; }

    public Long getRetrievalLatencyMs() { return retrievalLatencyMs; }
    public void setRetrievalLatencyMs(Long retrievalLatencyMs) { this.retrievalLatencyMs = retrievalLatencyMs; }

    public Long getModelLatencyMs() { return modelLatencyMs; }
    public void setModelLatencyMs(Long modelLatencyMs) { this.modelLatencyMs = modelLatencyMs; }

    public Integer getInputTokens() { return inputTokens; }
    public void setInputTokens(Integer inputTokens) { this.inputTokens = inputTokens; }

    public Integer getOutputTokens() { return outputTokens; }
    public void setOutputTokens(Integer outputTokens) { this.outputTokens = outputTokens; }

    public Double getEstimatedCost() { return estimatedCost; }
    public void setEstimatedCost(Double estimatedCost) { this.estimatedCost = estimatedCost; }

    public static class SourceCitation {
        private String documentTitle;
        private Integer pageNumber;
        private String snippet;
        private Double similarityScore;

        public SourceCitation() {}

        public SourceCitation(String documentTitle, Integer pageNumber, String snippet, Double similarityScore) {
            this.documentTitle = documentTitle;
            this.pageNumber = pageNumber;
            this.snippet = snippet;
            this.similarityScore = similarityScore;
        }

        // Getters and Setters
        public String getDocumentTitle() { return documentTitle; }
        public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }

        public Integer getPageNumber() { return pageNumber; }
        public void setPageNumber(Integer pageNumber) { this.pageNumber = pageNumber; }

        public String getSnippet() { return snippet; }
        public void setSnippet(String snippet) { this.snippet = snippet; }

        public Double getSimilarityScore() { return similarityScore; }
        public void setSimilarityScore(Double similarityScore) { this.similarityScore = similarityScore; }
    }
}
