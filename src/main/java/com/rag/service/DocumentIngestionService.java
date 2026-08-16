package com.rag.service;

import com.rag.entity.Document;
import com.rag.entity.DocumentChunk;
import com.rag.repository.DocumentChunkRepository;
import com.rag.repository.DocumentRepository;
import org.apache.commons.codec.digest.DigestUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class DocumentIngestionService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentIngestionService.class);

    private final DocumentService documentService;
    private final TextExtractionService textExtractionService;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;

    public DocumentIngestionService(DocumentService documentService,
                                    ChunkingService chunkingService,
                                    EmbeddingService embeddingService,
                                    DocumentRepository documentRepository,
                                    DocumentChunkRepository chunkRepository) {
        this.documentService = documentService;
        this.textExtractionService = new TextExtractionService();
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
    }

    @Transactional
    public String initiateIngestion(String tenantId, MultipartFile file, String title, String category) throws IOException {
        // Validate file
        validateFile(file);

        // Calculate content hash
        String contentHash = calculateContentHash(file);

        // Check for duplicates
        if (documentService.isDuplicate(tenantId, contentHash)) {
            logger.warn("Duplicate document detected: {} in tenant {}", file.getOriginalFilename(), tenantId);
            throw new IllegalArgumentException("Document with same content already exists");
        }

        // Create document record
        Document document = documentService.createDocument(
                tenantId,
                file.getOriginalFilename(),
                title,
                category,
                file.getSize(),
                contentHash
        );

        logger.info("Created document record: {} for tenant {}", document.getId(), tenantId);

        // Start async ingestion
        processDocumentAsync(document.getId(), tenantId, file);

        return document.getId();
    }

    @Async("taskExecutor")
    public void processDocumentAsync(String documentId, String tenantId, MultipartFile file) {
        try {
            logger.info("Starting ingestion for document: {} (tenant: {})", documentId, tenantId);

            // Step 1: Extract text
            TextExtractionService.ExtractedText extractedText = textExtractionService.extractText(file);
            logger.debug("Extracted text from document: {} ({} chars)", documentId, extractedText.fullText.length());

            // Step 2: Chunk text
            List<ChunkingService.Chunk> chunks = chunkingService.chunkText(
                    extractedText.fullText,
                    extractedText.pages
            );
            logger.debug("Created {} chunks from document: {}", chunks.size(), documentId);

            // Step 3: Generate embeddings
            List<String> chunkTexts = chunks.stream().map(c -> c.text).toList();
            List<float[]> embeddings = embeddingService.generateEmbeddingsBatch(chunkTexts);
            logger.debug("Generated {} embeddings for document: {}", embeddings.size(), documentId);

            // Step 4: Save chunks with embeddings in single transaction
            saveChunksWithEmbeddings(documentId, tenantId, chunks, embeddings);
            logger.debug("Saved chunks with embeddings for document: {}", documentId);

            // Step 5: Mark document as ready
            documentService.markAsReady(documentId);
            logger.info("Successfully ingested document: {}", documentId);

        } catch (Exception e) {
            logger.error("Failed to ingest document: {}", documentId, e);
            documentService.markAsFailed(documentId, e.getMessage());
        }
    }

    @Transactional
    public void saveChunksWithEmbeddings(String documentId, String tenantId,
                                         List<ChunkingService.Chunk> chunks,
                                         List<float[]> embeddings) {
        List<DocumentChunk> documentChunks = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {
            ChunkingService.Chunk chunk = chunks.get(i);
            float[] embedding = embeddings.get(i);

            DocumentChunk documentChunk = new DocumentChunk();
            documentChunk.setId(UUID.randomUUID().toString());
            documentChunk.setDocumentId(documentId);
            documentChunk.setTenantId(tenantId);
            documentChunk.setChunkIndex(chunk.index);
            documentChunk.setText(chunk.text);
            documentChunk.setPageNumber(chunk.pageNumber);
            documentChunk.setSectionTitle(chunk.sectionTitle);
            documentChunk.setTokenCount(chunk.tokenCount);
            documentChunk.setEmbedding(vectorToString(embedding));
            documentChunk.setCreatedAt(LocalDateTime.now());

            documentChunks.add(documentChunk);
        }

        // Save all chunks in single batch transaction
        chunkRepository.saveAll(documentChunks);
    }

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        String filename = file.getOriginalFilename();
        if (filename == null || !isValidExtension(filename)) {
            throw new IllegalArgumentException("Unsupported file format");
        }

        // Check max file size (20 MB)
        if (file.getSize() > 20 * 1024 * 1024) {
            throw new IllegalArgumentException("File size exceeds 20 MB limit");
        }
    }

    private boolean isValidExtension(String filename) {
        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        return extension.matches("^(pdf|docx|txt|markdown|md)$");
    }

    private String calculateContentHash(MultipartFile file) throws IOException {
        return DigestUtils.sha256Hex(file.getInputStream());
    }

    private String vectorToString(float[] vector) {
        // PostgreSQL pgvector format: [1.0, 2.0, 3.0, ...]
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(vector[i]);
        }
        sb.append("]");
        return sb.toString();
    }
}
