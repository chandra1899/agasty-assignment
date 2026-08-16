package com.rag.repository;

import com.rag.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, String> {

    List<Message> findByConversationIdAndTenantId(String conversationId, String tenantId);

    Page<Message> findByConversationIdAndTenantId(String conversationId, String tenantId, Pageable pageable);

    @Query("""
            SELECT m FROM Message m
            WHERE m.conversationId = :conversationId
            AND m.tenantId = :tenantId
            ORDER BY m.createdAt DESC
            LIMIT :limit
            """)
    List<Message> findLastMessages(
            @Param("conversationId") String conversationId,
            @Param("tenantId") String tenantId,
            @Param("limit") Integer limit
    );
}
