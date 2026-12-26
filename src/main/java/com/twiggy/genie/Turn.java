package com.twiggy.genie;

import com.twiggy.account.Language;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.twiggy.genie.ChatRequest.Action;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Everything that belongs to the message we are answering. */
record Turn(Long userId, Language language, Conversation chat, GenieTools tools, ChatEvents events, Reply reply, List<NextStep> next) {

    /** A button under the answer. It either says something for the person or does something without the AI. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record NextStep(String label, @Nullable String message, @Nullable Action action) {}

    /** The shop's own words, for example a refusal: always the same exact sentence, in every app. */
    void say(String words) { reply.goOn(words); }

    /** One of Genie's own sentences, in the language this person chose. */
    void say(String english, String hinglish, Object... values) { say(in(english, hinglish, values)); }

    String in(String english, String hinglish, Object... values) { return language.pick(english, hinglish).formatted(values); }

    void offer(String label, Action action) { next.add(new NextStep(label, null, action)); }

    void offer(String english, String hinglish, Action action) { offer(in(english, hinglish), action); }

    /** A button that says its own words for the person. */
    void suggest(String words) { next.add(new NextStep(words, words, null)); }

    /** Nobody should have to guess what to do now. */
    void showNextSteps() {
        if (!next.isEmpty()) {
            events.send("next", next);
        }
    }
}
