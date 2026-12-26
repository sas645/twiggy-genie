package com.twiggy.genie;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A person's own earlier chats. Reading only: to go on with one, POST /api/chat gets its conversation_id. */
@RestController
@RequestMapping("/api/conversations")
class HistoryController {

    private static final Limit NEWEST = Limit.of(50);

    private final ConversationRepository conversations;
    private final ChatMessageRepository messages;
    private final PastChat pastChat;

    HistoryController(ConversationRepository conversations, ChatMessageRepository messages, PastChat pastChat) {
        this.conversations = conversations;
        this.messages = messages;
        this.pastChat = pastChat;
    }

    @GetMapping
    List<PastChat.Summary> all(Authentication user) {
        Long userId = (Long) user.getPrincipal();
        Map<Long, List<String>> orders = messages.linesWithAnOrder(userId).stream().collect(Collectors.groupingBy(
                ChatMessage::conversationId, Collectors.mapping(ChatMessage::orderId, Collectors.toList())));
        return messages.newestChats(userId, NEWEST).stream()
                .map(chat -> pastChat.summary(chat, orders.getOrDefault(chat.first().conversationId(), List.of()))).toList();
    }

    @GetMapping("/{id}")
    List<PastChat.Line> one(Authentication user, @PathVariable Long id) {
        Conversation chat = conversations.findByIdAndUserId(id, (Long) user.getPrincipal())
                .orElseThrow(() -> new Refusal(RefusalCode.CONVERSATION_NOT_FOUND, "There is no such chat."));
        return messages.findByConversationIdOrderById(chat.id()).stream().map(pastChat::line).toList();
    }
}
