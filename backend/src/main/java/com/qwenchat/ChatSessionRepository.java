package com.qwenchat;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {
    List<ChatSession> findTop20ByUserOrderByUpdatedAtDesc(AppUser user);

    Optional<ChatSession> findByIdAndUser(Long id, AppUser user);
}
