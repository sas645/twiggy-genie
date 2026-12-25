package com.twiggy.genie;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.twiggy.genie.ChatRequest.Action;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Everything that belongs to the message we are answering. */
record Turn(Long userId, Conversation chat, GenieTools tools, ChatEvents events, Reply reply, List<NextStep> next) {

    /** A button under the answer. It either says something for the person or does something without the AI. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record NextStep(String label, @Nullable String message, @Nullable Action action) {}

    void say(String words) { reply.goOn(words); }

    void offer(String label, Action action) { next.add(new NextStep(label, null, action)); }

    void offer(String label, String message) { next.add(new NextStep(label, message, null)); }

    /** Nobody should have to guess what to do now. */
    void showNextSteps() {
        if (!next.isEmpty()) {
            events.send("next", next);
        }
    }
}
