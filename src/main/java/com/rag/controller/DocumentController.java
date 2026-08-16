package com.rag.controller;

import com.rag.dto.DocumentResponse;
import com.rag.dto.DocumentUploadResponse;
import com.rag.service.DocumentIngestionService;
import com.rag.service.DocumentService;
import com.rag.entity.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

    private static final Logger logger = LoggerFactory.getLogger(DocumentController.class);

    private final DocumentIngestionService ingestionService;
    private final DocumentService documentService;

    public DocumentController(DocumentIngestionService ingestionService,
                              DocumentService documentService) {
        this.ingestionService = ingestionService;
        this.documentService = documentService;
    }

    @PostMapping
    public ResponseEntity<DocumentUploadResponse> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "category", required = false) String category,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        try {
            logger.info("Document upload initiated: {} (tenant: {})", file.getOriginalFilename(), tenantId);

            String documentId = ingestionService.initiateIngestion(tenantId, file, title, category);

            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(new DocumentUploadResponse(
                            documentId,
                            "PROCESSING",
                            "Document uploaded successfully. Ingestion in progress."
                    ));

        } catch (IOException e) {
            logger.error("Failed to process file upload", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new DocumentUploadResponse(
                            null,
                            "ERROR",
                            "Failed to process file: " + e.getMessage()
                    ));
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid document upload: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new DocumentUploadResponse(
                            null,
                            "ERROR",
                            e.getMessage()
                    ));
        }
    }

    @GetMapping
    public ResponseEntity<Page<DocumentResponse>> listDocuments(
            @RequestHeader(value = "X-Tenant-Id") String tenantId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<DocumentResponse> documents = documentService.listDocuments(tenantId, pageable);

        return ResponseEntity.ok(documents);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DocumentResponse> getDocument(
            @PathVariable String id,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        Optional<Document> document = documentService.getDocument(id, tenantId);

        if (document.isEmpty()) {
            logger.warn("Document not found: {} (tenant: {})", id, tenantId);
            return ResponseEntity.notFound().build();
        }

        Document doc = document.get();
        int chunkCount = documentService.getChunkCount(id, tenantId);
        DocumentResponse response = DocumentResponse.from(doc, chunkCount);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable String id,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        Optional<Document> document = documentService.getDocument(id, tenantId);

        if (document.isEmpty()) {
            logger.warn("Document not found for deletion: {} (tenant: {})", id, tenantId);
            return ResponseEntity.notFound().build();
        }

        logger.info("Deleting document: {} (tenant: {})", id, tenantId);
        documentService.deleteDocument(id, tenantId);

        return ResponseEntity.noContent().build();
    }
}
