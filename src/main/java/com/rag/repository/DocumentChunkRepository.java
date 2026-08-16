package com.rag.repository;

import com.rag.entity.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, String> {

    List<DocumentChunk> findByDocumentId(String documentId);

    List<DocumentChunk> findByDocumentIdAndTenantId(String documentId, String tenantId);

    List<DocumentChunk> findByTenantId(String tenantId);

    @Query(value = """
            SELECT * FROM document_chunks
            WHERE tenant_id = :tenantId
            AND (1 - (embedding <=> CAST(:embedding AS vector))) > :threshold
            ORDER BY embedding <=> CAST(:embedding AS vector)
            LIMIT :topK
            """, nativeQuery = true, countQuery = "SELECT COUNT(*) FROM document_chunks WHERE tenant_id = :tenantId")
    List<DocumentChunk> findSimilarChunks(
            @Param("tenantId") String tenantId,
            @Param("embedding") String embedding,
            @Param("threshold") Double threshold,
            @Param("topK") Integer topK
    );

    @Modifying
    @Query(value = """
            INSERT INTO document_chunks
            (id, document_id, tenant_id, chunk_index, text, page_number, section_title, token_count, embedding, created_at)
            VALUES (:id, :documentId, :tenantId, :chunkIndex, :text, :pageNumber, :sectionTitle, :tokenCount, CAST(:embedding AS vector), :createdAt)
            """, nativeQuery = true)
    void insertChunkWithEmbedding(
            @Param("id") String id,
            @Param("documentId") String documentId,
            @Param("tenantId") String tenantId,
            @Param("chunkIndex") Integer chunkIndex,
            @Param("text") String text,
            @Param("pageNumber") Integer pageNumber,
            @Param("sectionTitle") String sectionTitle,
            @Param("tokenCount") Integer tokenCount,
            @Param("embedding") String embedding,
            @Param("createdAt") LocalDateTime createdAt
    );
}
