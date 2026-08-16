package com.rag.service;

import com.rag.dto.DocumentResponse;
import com.rag.entity.Document;
import com.rag.repository.DocumentChunkRepository;
import com.rag.repository.DocumentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;

    public DocumentService(DocumentRepository documentRepository,
                           DocumentChunkRepository chunkRepository) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
    }

    @Transactional
    public Document createDocument(String tenantId, String filename, String title,
                                   String category, Long fileSizeBytes, String contentHash) {
        Document document = new Document();
        document.setId(UUID.randomUUID().toString());
        document.setTenantId(tenantId);
        document.setFilename(filename);
        document.setTitle(title);
        document.setCategory(category);
        document.setFileSizeBytes(fileSizeBytes);
        document.setContentHash(contentHash);
        document.setStatus(Document.DocumentStatus.PROCESSING);
        document.setCreatedAt(LocalDateTime.now());
        document.setUpdatedAt(LocalDateTime.now());

        return documentRepository.save(document);
    }

    @Transactional
    public void markAsReady(String documentId) {
        Optional<Document> doc = documentRepository.findById(documentId);
        if (doc.isPresent()) {
            Document document = doc.get();
            document.setStatus(Document.DocumentStatus.READY);
            document.setUpdatedAt(LocalDateTime.now());
            documentRepository.save(document);
        }
    }

    @Transactional
    public void markAsFailed(String documentId, String errorMessage) {
        Optional<Document> doc = documentRepository.findById(documentId);
        if (doc.isPresent()) {
            Document document = doc.get();
            document.setStatus(Document.DocumentStatus.FAILED);
            document.setErrorMessage(errorMessage);
            document.setUpdatedAt(LocalDateTime.now());
            documentRepository.save(document);
        }
    }

    @Transactional(readOnly = true)
    public Optional<Document> getDocument(String documentId, String tenantId) {
        return documentRepository.findByIdAndTenantId(documentId, tenantId);
    }

    @Transactional(readOnly = true)
    public Page<DocumentResponse> listDocuments(String tenantId, Pageable pageable) {
        return documentRepository.findByTenantId(tenantId, pageable)
                .map(doc -> {
                    int chunkCount = chunkRepository.findByDocumentIdAndTenantId(doc.getId(), tenantId).size();
                    return DocumentResponse.from(doc, chunkCount);
                });
    }

    @Transactional
    public void deleteDocument(String documentId, String tenantId) {
        Optional<Document> doc = documentRepository.findByIdAndTenantId(documentId, tenantId);
        if (doc.isPresent()) {
            documentRepository.delete(doc.get());
        }
    }

    @Transactional(readOnly = true)
    public boolean isDuplicate(String tenantId, String contentHash) {
        return documentRepository.existsByTenantIdAndContentHash(tenantId, contentHash);
    }

    @Transactional(readOnly = true)
    public int getChunkCount(String documentId, String tenantId) {
        return chunkRepository.findByDocumentIdAndTenantId(documentId, tenantId).size();
    }
}
