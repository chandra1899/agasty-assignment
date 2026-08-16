package com.rag.repository;

import com.rag.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, String> {

    Optional<Conversation> findByIdAndTenantId(String id, String tenantId);

    Page<Conversation> findByTenantId(String tenantId, Pageable pageable);
}
