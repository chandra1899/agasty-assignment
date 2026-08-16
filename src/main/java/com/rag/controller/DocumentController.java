package com.rag.controller;

import com.rag.dto.ApiResponse;
import com.rag.dto.DocumentResponse;
import com.rag.dto.DocumentUploadResponse;
import com.rag.exception.ResourceNotFoundException;
import com.rag.exception.ValidationException;
import com.rag.service.DocumentIngestionService;
import com.rag.service.DocumentService;
import com.rag.entity.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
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
    private static final int MAX_PAGE_SIZE = 100;

    private final DocumentIngestionService ingestionService;
    private final DocumentService documentService;

    public DocumentController(DocumentIngestionService ingestionService,
                              DocumentService documentService) {
        this.ingestionService = ingestionService;
        this.documentService = documentService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DocumentUploadResponse>> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "category", required = false) String category,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        String correlationId = MDC.get("correlationId");
        logger.info("Document upload initiated: {} (tenant: {}) [{}]",
                   file.getOriginalFilename(), tenantId, correlationId);

        try {
            // Validate file
            if (file.isEmpty()) {
                throw new ValidationException("File is empty");
            }

            if (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
                throw new ValidationException("File must have a name");
            }

            // Initiate async ingestion
            String documentId = ingestionService.initiateIngestion(tenantId, file, title, category);

            DocumentUploadResponse uploadResponse = new DocumentUploadResponse(
                    documentId,
                    "PROCESSING",
                    "Document uploaded successfully. Ingestion in progress."
            );

            logger.info("Document upload accepted: {} -> {} [{}]",
                       file.getOriginalFilename(), documentId, correlationId);

            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(ApiResponse.success(uploadResponse, correlationId));

        } catch (ValidationException e) {
            logger.warn("Validation error during upload [{}]: {}", correlationId, e.getMessage());
            throw e;
        } catch (IOException e) {
            logger.error("IO error during file processing [{}]", correlationId, e);
            throw new ValidationException("Failed to process file: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error during upload [{}]", correlationId, e);
            throw e;
        }
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<DocumentResponse>>> listDocuments(
            @RequestHeader(value = "X-Tenant-Id") String tenantId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {

        String correlationId = MDC.get("correlationId");

        // Validate pagination
        if (page < 0) {
            throw new ValidationException("Page number must be >= 0");
        }
        if (size <= 0 || size > MAX_PAGE_SIZE) {
            throw new ValidationException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }

        logger.info("Listing documents for tenant: {} (page: {}, size: {}) [{}]",
                   tenantId, page, size, correlationId);

        Pageable pageable = PageRequest.of(page, size);
        Page<DocumentResponse> documents = documentService.listDocuments(tenantId, pageable);

        logger.debug("Found {} documents [{}]", documents.getTotalElements(), correlationId);

        return ResponseEntity.ok(ApiResponse.success(documents, correlationId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DocumentResponse>> getDocument(
            @PathVariable String id,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        String correlationId = MDC.get("correlationId");

        if (id == null || id.isBlank()) {
            throw new ValidationException("Document ID cannot be empty");
        }

        logger.info("Fetching document: {} (tenant: {}) [{}]", id, tenantId, correlationId);

        Optional<Document> document = documentService.getDocument(id, tenantId);

        if (document.isEmpty()) {
            logger.warn("Document not found: {} (tenant: {}) [{}]", id, tenantId, correlationId);
            throw new ResourceNotFoundException("Document", id);
        }

        Document doc = document.get();
        int chunkCount = documentService.getChunkCount(id, tenantId);
        DocumentResponse response = DocumentResponse.from(doc, chunkCount);

        logger.debug("Document fetched successfully [{}]", correlationId);

        return ResponseEntity.ok(ApiResponse.success(response, correlationId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(
            @PathVariable String id,
            @RequestHeader(value = "X-Tenant-Id") String tenantId) {

        String correlationId = MDC.get("correlationId");

        if (id == null || id.isBlank()) {
            throw new ValidationException("Document ID cannot be empty");
        }

        logger.info("Deleting document: {} (tenant: {}) [{}]", id, tenantId, correlationId);

        Optional<Document> document = documentService.getDocument(id, tenantId);

        if (document.isEmpty()) {
            logger.warn("Document not found for deletion: {} (tenant: {}) [{}]", id, tenantId, correlationId);
            throw new ResourceNotFoundException("Document", id);
        }

        documentService.deleteDocument(id, tenantId);

        logger.info("Document deleted successfully [{}]", correlationId);

        return ResponseEntity.noContent().build();
    }
}
