package com.rag.repository;

import com.rag.entity.MessageSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageSourceRepository extends JpaRepository<MessageSource, String> {

    List<MessageSource> findByMessageId(String messageId);
}
