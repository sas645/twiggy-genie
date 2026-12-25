package com.twiggy.genie;

import java.util.Map;

/** What Genie says in this turn: shown word by word, and kept for the chat's memory. */
class Reply {

    private final ChatEvents events;
    private final StringBuilder text = new StringBuilder();
    private boolean newParagraph;
    private int fixed;      // so much of the text is ours, not the model's

    Reply(ChatEvents events) {
        this.events = events;
    }

    synchronized void add(String words) {
        if (words.isEmpty()) {
            return;
        }
        String more = newParagraph && !text.isEmpty() ? "\n\n" + words.stripLeading() : words;
        newParagraph = false;
        text.append(more);
        events.send("text", Map.of("text", more));
    }

    /** Adds a fixed sentence of ours on the same line. */
    synchronized void goOn(String sentence) {
        newParagraph = false;
        add(text.isEmpty() || Character.isWhitespace(text.charAt(text.length() - 1)) ? sentence : " " + sentence);
    }

    /** The next words start a new paragraph, because something happened in between. */
    synchronized void breakLine() { newParagraph = true; }

    /** What was said until now stays, even when a model has to start again. */
    synchronized void keep() {
        fixed = text.length();
        newParagraph = true;
    }

    /** A model stopped in the middle of its answer: take its words back, the next model says it again. */
    synchronized void startAgain() {
        if (text.length() > fixed) {
            text.setLength(fixed);
            events.send("restart", Map.of());
            newParagraph = false;
            if (fixed > 0) {
                events.send("text", Map.of("text", text.toString()));
                newParagraph = true;
            }
        }
    }

    synchronized boolean isEmpty() { return text.toString().isBlank(); }

    synchronized boolean endsWithAQuestion() { return text.toString().strip().endsWith("?"); }

    synchronized boolean asksForTheYes() { return ShortAnswer.asksForTheYes(text); }

    @Override
    public synchronized String toString() { return text.toString(); }
}
