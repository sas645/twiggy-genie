package com.twiggy.genie;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findTop10ByConversationIdOrderByIdDesc(Long conversationId);

    List<ChatMessage> findByConversationIdOrderById(Long conversationId);

    /** The first line of each of this person's chats, the newest chat first. */
    @Query("""
            select m from ChatMessage m where m.id in (
                select min(f.id) from ChatMessage f
                where f.conversationId in (select c.id from Conversation c where c.userId = :userId)
                group by f.conversationId)
            order by m.conversationId desc""")
    List<ChatMessage> firstLines(Long userId, Limit limit);

    /** Answers that needed the AI. */
    long countByModelIsNotNullAndCreatedAtAfter(Instant since);

    @Query("""
            select count(m) from ChatMessage m where m.model is not null and m.createdAt > :since
            and m.conversationId in (select c.id from Conversation c where c.userId = :userId)""")
    long countAiAnswers(Long userId, Instant since);
}
