package com.twiggy.genie;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The link is public and the AI is free only up to a daily limit, so one visitor must not use it up for everyone. */
@Component
class AiQuota {

    private static final int PER_PERSON = 40;
    private static final Duration DAY = Duration.ofDays(1);

    private final ChatMessageRepository messages;
    private final Clock clock;
    private final int forEveryone;

    AiQuota(ChatMessageRepository messages, Clock clock, @Value("${twiggy.chat-daily-limit}") int forEveryone) {
        this.messages = messages;
        this.clock = clock;
        this.forEveryone = forEveryone;
    }

    void check(Long userId) {
        Instant yesterday = clock.instant().minus(DAY);
        if (messages.countAiAnswers(userId, yesterday) >= PER_PERSON) {
            throw new Refusal(RefusalCode.CHAT_LIMIT, "You've used your " + PER_PERSON + " Genie answers for today.");
        }
        if (messages.countByModelIsNotNullAndCreatedAtAfter(yesterday) >= forEveryone) {
            throw new Refusal(RefusalCode.CHAT_LIMIT, "Genie has used up today's free AI answers.");
        }
    }
}
