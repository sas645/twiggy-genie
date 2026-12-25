package com.twiggy.genie;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findTop10ByConversationIdOrderByIdDesc(Long conversationId);

    /** Answers that needed the AI. */
    long countByModelIsNotNullAndCreatedAtAfter(Instant since);

    @Query("""
            select count(m) from ChatMessage m where m.model is not null and m.createdAt > :since
            and m.conversationId in (select c.id from Conversation c where c.userId = :userId)""")
    long countAiAnswers(Long userId, Instant since);
}
