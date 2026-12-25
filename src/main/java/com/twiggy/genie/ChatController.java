package com.twiggy.genie;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalBody;
import com.twiggy.common.RefusalCode;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** The chat's address. It checks the request, then answers piece by piece while Genie works on another thread. */
@RestController
class ChatController {

    private static final Logger LOG = LoggerFactory.getLogger(ChatController.class);
    private static final int LONGEST_MESSAGE = 500;
    private static final long LONGEST_TURN = 150_000;       // milliseconds

    private final Genie genie;
    private final ConversationRepository conversations;
    private final Clock clock;
    private final Set<Long> answering = ConcurrentHashMap.newKeySet();

    /** Slow AI answers get five threads of their own, so they can't use up the web server's. Twenty more may wait. */
    private final ExecutorService threads = new ThreadPoolExecutor(5, 5, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(20));

    ChatController(Genie genie, ConversationRepository conversations, Clock clock) {
        this.genie = genie;
        this.conversations = conversations;
        this.clock = clock;
    }

    @PostMapping("/api/chat")
    ResponseEntity<SseEmitter> chat(Authentication user, @RequestBody ChatRequest request) {
        Long userId = (Long) user.getPrincipal();
        String token = (String) user.getCredentials();
        check(request);
        if (!answering.add(userId)) {       // one turn at a time, or two quick clicks could mix up the cart
            throw new Refusal(RefusalCode.GENIE_BUSY, "I'm still answering your last message.");
        }
        try {
            Conversation chat = request.conversationId() == null
                    ? conversations.save(new Conversation(userId, clock.instant()))
                    : conversations.findByIdAndUserId(request.conversationId(), userId).orElseThrow(() ->
                            new Refusal(RefusalCode.CONVERSATION_NOT_FOUND, "There is no such chat."));
            SseEmitter out = new SseEmitter(LONGEST_TURN);
            threads.execute(() -> run(userId, token, chat, request, new ChatEvents(out)));
            return ResponseEntity.ok()
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .header("X-Accel-Buffering", "no")      // asks proxies on the way to pass every piece on at once
                    .body(out);
        } catch (RejectedExecutionException full) {
            answering.remove(userId);
            throw new Refusal(RefusalCode.GENIE_BUSY, "Genie is busy. Try again in a minute.");
        } catch (RuntimeException problem) {
            answering.remove(userId);
            throw problem;
        }
    }

    private void run(Long userId, String token, Conversation chat, ChatRequest request, ChatEvents events) {
        long start = System.nanoTime();
        Gemini.Usage used = Gemini.Usage.NONE;
        try {
            events.send("start", Map.of("conversation_id", chat.id()));
            used = genie.answer(userId, token, chat, request, events);
        } catch (Refusal refusal) {
            events.send("error", RefusalBody.of(refusal).error());
        } catch (RuntimeException bug) {
            LOG.error("A chat turn failed", bug);
            events.send("error", RefusalBody.of(new Refusal(RefusalCode.INTERNAL_ERROR, "Something went wrong.")).error());
        } finally {
            answering.remove(userId);
        }
        Map<String, Object> done = new HashMap<>(Map.of("ms", (System.nanoTime() - start) / 1_000_000));
        done.put("model", used.model());
        done.put("tokens_in", used.tokensIn());
        done.put("tokens_out", used.tokensOut());
        events.send("done", done);
        events.end();
    }

    private static void check(ChatRequest request) {
        ChatRequest.Action action = request.action();
        boolean fine = action == null
                ? request.message() != null && !request.message().isBlank() && request.message().length() <= LONGEST_MESSAGE
                : action.type() != null && switch (action.type()) {
                    case add, start_fresh -> action.dishId() != null;
                    case set_quantity -> action.dishId() != null && action.quantity() != null;
                    case search -> action.filters() != null;
                    case put_on_plate -> action.items() != null && !action.items().isEmpty()
                            && action.items().stream().allMatch(item -> item.dishId() != null && item.quantity() != null);
                    case review, menu, reorder, empty, undo, track, cancel_order -> true;
                    case confirm -> action.confirmationId() != null;
                };
        if (!fine) {
            throw new Refusal(RefusalCode.INVALID_MESSAGE, "This message is empty, too long, or a button without its dish.");
        }
    }

    @PreDestroy
    void stop() { threads.shutdown(); }
}
