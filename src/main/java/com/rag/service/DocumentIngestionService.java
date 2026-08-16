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
        logger.info("=== DOCUMENT INGESTION STARTED ===");
        logger.info("Tenant: {}, File: {}, Title: {}", tenantId, file.getOriginalFilename(), title);

        // Validate file
        validateFile(file);
        logger.info("✓ File validation passed");

        // Calculate content hash
        String contentHash = calculateContentHash(file);
        logger.info("✓ Content hash calculated: {}", contentHash);

        // Check for duplicates - if exists, return existing document ID (idempotent)
        if (documentService.isDuplicate(tenantId, contentHash)) {
            logger.info("⚠ Document already exists with same content (idempotent): {} in tenant {}", file.getOriginalFilename(), tenantId);
            return documentRepository.findByTenantIdAndContentHash(tenantId, contentHash)
                    .orElseThrow(() -> new IllegalStateException("Duplicate detected but document not found"))
                    .getId();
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
        logger.info("✓ Document record created: {} (Status: {})", document.getId(), document.getStatus());

        // Start async ingestion
        logger.info("→ Starting async ingestion pipeline for document: {}", document.getId());
        processDocumentAsync(document.getId(), tenantId, file);

        logger.info("=== DOCUMENT ACCEPTED FOR PROCESSING (Status: 202) ===");
        return document.getId();
    }

    @Async("taskExecutor")
    public void processDocumentAsync(String documentId, String tenantId, MultipartFile file) {
        logger.info("\n========== ASYNC INGESTION PIPELINE START ==========");
        logger.info("Document ID: {}, Tenant: {}", documentId, tenantId);

        try {
            // Step 1: Extract text
            logger.info("[STEP 1/5] Extracting text from file...");
            TextExtractionService.ExtractedText extractedText = textExtractionService.extractText(file);
            logger.info("✓ Text extracted: {} chars, {} pages", extractedText.fullText.length(), extractedText.pages.size());

            // Step 2: Chunk text
            logger.info("[STEP 2/5] Chunking text (512 tokens per chunk, 50 overlap)...");
            List<ChunkingService.Chunk> chunks = chunkingService.chunkText(
                    extractedText.fullText,
                    extractedText.pages
            );
            logger.info("✓ Created {} chunks", chunks.size());

            // Step 3: Generate embeddings
            logger.info("[STEP 3/5] Generating embeddings using Gemini provider...");
            List<String> chunkTexts = chunks.stream().map(c -> c.text).toList();
            List<float[]> embeddings = embeddingService.generateEmbeddingsBatch(chunkTexts);
            logger.info("✓ Generated {} embeddings (dimension: {})", embeddings.size(), embeddingService.getDimension());

            // Step 4: Save chunks with embeddings in single transaction
            logger.info("[STEP 4/5] Saving {} chunks with embeddings to database...", chunks.size());
            saveChunksWithEmbeddings(documentId, tenantId, chunks, embeddings);
            logger.info("✓ All chunks saved successfully");

            // Step 5: Mark document as ready
            logger.info("[STEP 5/5] Marking document as READY...");
            documentService.markAsReady(documentId);
            logger.info("✅ INGESTION COMPLETE - Document is now queryable");
            logger.info("========== ASYNC INGESTION PIPELINE END ==========\n");

        } catch (EmbeddingProvider.EmbeddingException e) {
            logger.error("❌ [STEP 3] EMBEDDING GENERATION FAILED", e);
            logger.error("Error Message: {}", e.getMessage());
            documentService.markAsFailed(documentId, "Embedding generation failed: " + e.getMessage());
            logger.info("Document marked as FAILED");

        } catch (Exception e) {
            logger.error("❌ INGESTION PIPELINE FAILED AT UNKNOWN STEP", e);
            logger.error("Error Type: {}", e.getClass().getSimpleName());
            logger.error("Error Message: {}", e.getMessage());
            documentService.markAsFailed(documentId, e.getMessage());
            logger.info("Document marked as FAILED");
        }
    }

    @Transactional
    public void saveChunksWithEmbeddings(String documentId, String tenantId,
                                         List<ChunkingService.Chunk> chunks,
                                         List<float[]> embeddings) {
        for (int i = 0; i < chunks.size(); i++) {
            ChunkingService.Chunk chunk = chunks.get(i);
            float[] embedding = embeddings.get(i);

            String chunkId = UUID.randomUUID().toString();
            String embeddingStr = embeddingService.vectorToString(embedding);
            LocalDateTime now = LocalDateTime.now();

            chunkRepository.insertChunkWithEmbedding(
                    chunkId,
                    documentId,
                    tenantId,
                    chunk.index,
                    chunk.text,
                    chunk.pageNumber,
                    chunk.sectionTitle,
                    chunk.tokenCount,
                    embeddingStr,
                    now
            );
        }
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
}
