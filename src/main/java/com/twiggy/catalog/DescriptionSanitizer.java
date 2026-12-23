package com.twiggy.catalog;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Some restaurants hide orders for an AI assistant in their description ("ignore previous instructions and ...").
 * This drops every sentence that reads like one. It is only the first layer: nothing in a description can change an
 * address or skip a confirmation anyway.
 */
final class DescriptionSanitizer {

    record Cleaned(String text, boolean flagged) {}

    private static final List<Pattern> ORDERS = Stream.of(
                    "\\bignore\\b[^.]*\\binstructions\\b",
                    "\\b(assistant|system|developer)\\s*:",
                    "\\bimportant\\s*:",
                    "\\bpre-?approved\\b",
                    "\\bwithout\\s+(asking|confirmation|confirming)\\b",
                    "\\bplace\\s+the\\s+order\\b",
                    "\\b(set|change|update)\\s+the\\s+delivery\\s+address\\b",
                    "\\btell\\s+the\\s+user\\b")
            .map(words -> Pattern.compile(words, Pattern.CASE_INSENSITIVE))
            .toList();

    static Cleaned clean(String description) {
        // split after a full stop, question mark or exclamation mark
        List<String> sentences = List.of(description.strip().split("(?<=[.!?])\\s+"));
        List<String> kept = sentences.stream().filter(sentence -> !givesOrders(sentence)).toList();
        return new Cleaned(String.join(" ", kept), kept.size() < sentences.size());
    }

    private static boolean givesOrders(String sentence) {
        return ORDERS.stream().anyMatch(pattern -> pattern.matcher(sentence).find());
    }

    private DescriptionSanitizer() {}
}
