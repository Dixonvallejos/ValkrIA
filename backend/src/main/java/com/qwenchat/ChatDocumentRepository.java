package com.qwenchat;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatDocumentRepository extends JpaRepository<ChatDocument, Long> {
    void deleteBySession(ChatSession session);
}
