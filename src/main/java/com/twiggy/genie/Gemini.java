package com.twiggy.genie;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Asks the AI. The free models each have their own daily quota, so when one is used up the next one answers. */
@Component
class Gemini {

    /** Which model answered and how much it read and wrote. A fixed sentence of ours has no model. */
    record Usage(@Nullable String model, @Nullable Integer tokensIn, @Nullable Integer tokensOut) {
        static final Usage NONE = new Usage(null, null, null);
    }

    private static final Logger LOG = LoggerFactory.getLogger(Gemini.class);
    private static final Duration LONGEST_ANSWER = Duration.ofSeconds(90);

    private final ChatClient chat;
    private final List<String> models;

    Gemini(ChatClient.Builder builder, @Value("${twiggy.gemini-models}") List<String> models) {
        this.chat = builder.build();
        this.models = models;
    }

    /**
     * Sends the chat to the model and passes its words on as they arrive. Spring AI runs the loop: the model asks for a
     * tool, GenieTools calls it, the model reads the result and goes on, until it answers in words.
     */
    Usage answer(List<Message> before, String message, GenieTools tools, Reply reply) {
        for (String model : models) {
            try {
                return ask(model, before, message, tools, reply);
            } catch (RuntimeException problem) {
                LOG.warn("{} didn't answer: {}", model, rootOf(problem).toString());
                if (tools.isTired()) {
                    break;
                }
                reply.startAgain();
            }
        }
        throw new Refusal(RefusalCode.GENIE_BUSY, "Genie is busy. Try again in a minute.");
    }

    private Usage ask(String model, List<Message> before, String message, GenieTools tools, Reply reply) {
        String note = tools.steps().isEmpty() ? ""      // else a model stopped half way: its steps must not run twice
                : "\n\n[Note from the app: already done for this message, so don't do it again:\n"
                        + String.join("\n", tools.steps()) + "]";
        List<Message> all = new ArrayList<>(before);
        all.add(new UserMessage(message + note));

        ChatResponse last = chat.prompt()
                .messages(all)
                .options(GoogleGenAiChatOptions.builder().model(model))
                .toolCallbacks(tools.forTheModel())
                .stream()
                .chatResponse()
                .doOnNext(part -> reply.add(textOf(part)))
                .blockLast(LONGEST_ANSWER);

        var used = last == null ? null : last.getMetadata().getUsage();
        return used == null ? new Usage(model, 0, 0) : new Usage(model, used.getPromptTokens(), used.getCompletionTokens());
    }

    private static String textOf(ChatResponse part) {
        String text = part.getResult() == null ? null : part.getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    private static Throwable rootOf(Throwable problem) {
        while (problem.getCause() != null) {
            problem = problem.getCause();
        }
        return problem;
    }
}
