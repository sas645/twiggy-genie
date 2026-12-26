package com.twiggy.genie;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface ConversationRepository extends JpaRepository<Conversation, Long> {

    /** Only the owner finds a chat. For everyone else it doesn't exist. */
    Optional<Conversation> findByIdAndUserId(Long id, Long userId);

    /** There is one cart for all chats. Once this chat changed it, "undo" in an older chat would bring back an outdated one. */
    @Modifying
    @Transactional
    @Query("update Conversation c set c.cartBefore = null where c.userId = :userId and c.id <> :chatId")
    void forgetUndoInOtherChats(Long userId, Long chatId);
}
