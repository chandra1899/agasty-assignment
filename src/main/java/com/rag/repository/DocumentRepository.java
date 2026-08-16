package com.rag.repository;

import com.rag.entity.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, String> {

    Page<Document> findByTenantId(String tenantId, Pageable pageable);

    Optional<Document> findByIdAndTenantId(String id, String tenantId);

    boolean existsByTenantIdAndContentHash(String tenantId, String contentHash);

    Optional<Document> findByTenantIdAndContentHash(String tenantId, String contentHash);

    Page<Document> findByTenantIdAndStatus(String tenantId, Document.DocumentStatus status, Pageable pageable);
}
