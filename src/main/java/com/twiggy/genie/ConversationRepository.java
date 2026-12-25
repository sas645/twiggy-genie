package com.twiggy.genie;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface ConversationRepository extends JpaRepository<Conversation, Long> {

    /** Only the owner finds a chat. For everyone else it doesn't exist. */
    Optional<Conversation> findByIdAndUserId(Long id, Long userId);
}
