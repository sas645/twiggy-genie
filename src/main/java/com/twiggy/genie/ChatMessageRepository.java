package com.twiggy.genie;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findTop10ByConversationIdOrderByIdDesc(Long conversationId);

    List<ChatMessage> findByConversationIdOrderById(Long conversationId);

    /** The first and the last line of each of this person's chats. The chat that was used last comes first. */
    @Query("""
            select new com.twiggy.genie.ChatEnds(f, l) from ChatMessage f, ChatMessage l
            where f.conversationId = l.conversationId
            and f.conversationId in (select c.id from Conversation c where c.userId = :userId)
            and f.id = (select min(m.id) from ChatMessage m where m.conversationId = f.conversationId)
            and l.id = (select max(m.id) from ChatMessage m where m.conversationId = l.conversationId)
            order by l.id desc""")
    List<ChatEnds> newestChats(Long userId, Limit limit);

    /** The lines that placed an order, the oldest first. */
    @Query("""
            select m from ChatMessage m where m.orderId is not null
            and m.conversationId in (select c.id from Conversation c where c.userId = :userId) order by m.id""")
    List<ChatMessage> linesWithAnOrder(Long userId);

    /** Answers that needed the AI. */
    long countByModelIsNotNullAndCreatedAtAfter(Instant since);

    @Query("""
            select count(m) from ChatMessage m where m.model is not null and m.createdAt > :since
            and m.conversationId in (select c.id from Conversation c where c.userId = :userId)""")
    long countAiAnswers(Long userId, Instant since);
}
