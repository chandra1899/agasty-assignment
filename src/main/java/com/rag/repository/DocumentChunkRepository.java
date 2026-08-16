package com.rag.repository;

import com.rag.entity.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, String> {

    List<DocumentChunk> findByDocumentId(String documentId);

    List<DocumentChunk> findByDocumentIdAndTenantId(String documentId, String tenantId);

    List<DocumentChunk> findByTenantId(String tenantId);

    @Query(value = """
            SELECT * FROM document_chunks
            WHERE tenant_id = :tenantId
            AND (1 - (embedding <=> :embedding::vector)) > :threshold
            ORDER BY embedding <=> :embedding::vector
            LIMIT :topK
            """, nativeQuery = true)
    List<DocumentChunk> findSimilarChunks(
            @Param("tenantId") String tenantId,
            @Param("embedding") String embedding,
            @Param("threshold") Double threshold,
            @Param("topK") Integer topK
    );
}
