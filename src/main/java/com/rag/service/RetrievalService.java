package com.rag.service;

import com.rag.entity.Document;
import com.rag.entity.DocumentChunk;
import com.rag.repository.DocumentChunkRepository;
import com.rag.repository.DocumentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class RetrievalService {

    private final DocumentChunkRepository chunkRepository;
    private final DocumentRepository documentRepository;
    private final EmbeddingService embeddingService;

    @Value("${app.retrieval.top-k:5}")
    private int topK;

    @Value("${app.retrieval.similarity-threshold:0.6}")
    private double similarityThreshold;

    public static class RetrievalResult {
        public List<RetrievedChunk> chunks;
        public long latencyMs;

        public RetrievalResult(List<RetrievedChunk> chunks, long latencyMs) {
            this.chunks = chunks;
            this.latencyMs = latencyMs;
        }

        public List<RetrievedChunk> getChunks() { return chunks; }
        public void setChunks(List<RetrievedChunk> chunks) { this.chunks = chunks; }
        public long getLatencyMs() { return latencyMs; }
        public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }
    }

    public static class RetrievedChunk {
        public String chunkId;
        public String documentId;
        public String documentTitle;
        public Integer pageNumber;
        public String text;
        public Double similarityScore;

        public RetrievedChunk(String chunkId, String documentId, String documentTitle,
                              Integer pageNumber, String text, Double similarityScore) {
            this.chunkId = chunkId;
            this.documentId = documentId;
            this.documentTitle = documentTitle;
            this.pageNumber = pageNumber;
            this.text = text;
            this.similarityScore = similarityScore;
        }

        public String getChunkId() { return chunkId; }
        public void setChunkId(String chunkId) { this.chunkId = chunkId; }
        public String getDocumentId() { return documentId; }
        public void setDocumentId(String documentId) { this.documentId = documentId; }
        public String getDocumentTitle() { return documentTitle; }
        public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
        public Integer getPageNumber() { return pageNumber; }
        public void setPageNumber(Integer pageNumber) { this.pageNumber = pageNumber; }
        public String getText() { return text; }
        public void setText(String text) { this.text = text; }
        public Double getSimilarityScore() { return similarityScore; }
        public void setSimilarityScore(Double similarityScore) { this.similarityScore = similarityScore; }
    }

    public RetrievalService(DocumentChunkRepository chunkRepository,
                            DocumentRepository documentRepository,
                            EmbeddingService embeddingService) {
        this.chunkRepository = chunkRepository;
        this.documentRepository = documentRepository;
        this.embeddingService = embeddingService;
    }

    @Transactional(readOnly = true)
    public RetrievalResult retrieve(String tenantId, String query, String category) {
        long startTime = System.currentTimeMillis();

        // Generate embedding for query
        float[] queryEmbedding = embeddingService.generateEmbedding(query);
        String queryVector = vectorToString(queryEmbedding);

        // Search for similar chunks
        List<DocumentChunk> chunks = chunkRepository.findSimilarChunks(
                tenantId,
                queryVector,
                similarityThreshold,
                topK
        );

        // Enrich chunks with document metadata
        List<RetrievedChunk> retrievedChunks = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            Document doc = documentRepository.findById(chunk.getDocumentId()).orElse(null);
            if (doc != null) {
                double similarity = calculateSimilarity(queryEmbedding, chunk.getEmbedding());

                retrievedChunks.add(new RetrievedChunk(
                        chunk.getId(),
                        chunk.getDocumentId(),
                        doc.getTitle() != null ? doc.getTitle() : doc.getFilename(),
                        chunk.getPageNumber(),
                        chunk.getText(),
                        similarity
                ));
            }
        }

        long latencyMs = System.currentTimeMillis() - startTime;
        return new RetrievalResult(retrievedChunks, latencyMs);
    }

    @Transactional(readOnly = true)
    public RetrievalResult retrieveWithCategory(String tenantId, String query, String category) {
        RetrievalResult result = retrieve(tenantId, query, category);

        // TODO: Filter by category if provided
        // For now, just return all results

        return result;
    }

    private double calculateSimilarity(float[] embedding1, String embedding2String) {
        if (embedding2String == null) return 0.0;

        float[] embedding2 = parseVector(embedding2String);
        if (embedding2.length != embedding1.length) return 0.0;

        // Cosine similarity
        float dotProduct = 0;
        float norm1 = 0;
        float norm2 = 0;

        for (int i = 0; i < embedding1.length; i++) {
            dotProduct += embedding1[i] * embedding2[i];
            norm1 += embedding1[i] * embedding1[i];
            norm2 += embedding2[i] * embedding2[i];
        }

        if (norm1 == 0 || norm2 == 0) return 0.0;

        return (double) (dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2)));
    }

    private float[] parseVector(String vectorString) {
        // Parse "[1.0, 2.0, 3.0]" format
        String cleaned = vectorString.trim()
                .replaceAll("[\\[\\]]", "")
                .trim();

        String[] parts = cleaned.split(",");
        float[] vector = new float[parts.length];

        for (int i = 0; i < parts.length; i++) {
            vector[i] = Float.parseFloat(parts[i].trim());
        }

        return vector;
    }

    private String vectorToString(float[] vector) {
        // Convert to "[1.0, 2.0, 3.0]" format
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(vector[i]);
        }
        sb.append("]");
        return sb.toString();
    }
}
