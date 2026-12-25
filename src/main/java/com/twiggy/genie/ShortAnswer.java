package com.twiggy.genie;

import java.util.regex.Pattern;

/** Reads a plain yes or no. Only the whole message counts: "yes, but make it two" is neither. */
enum ShortAnswer {
    YES, NO, OTHER;

    private static final Pattern YES_WORDS = Pattern.compile(
            "\\s*(yes|y|yeah|yep|yup|sure|ok|okay|yes please|confirm(ed)?|place it|place the order|go ahead|do it|order it"
                    + "|haan|ha|han|haan ji|theek hai|thik hai|kar do)[\\s.!]*", Pattern.CASE_INSENSITIVE);
    private static final Pattern NO_WORDS = Pattern.compile(
            "\\s*(no|nope|no thanks|cancel|wait|stop|nahi|ruko)[\\s.!]*", Pattern.CASE_INSENSITIVE);

    /** Messages that point at something the chat has never mentioned. */
    private static final Pattern POINTS_BACK = Pattern.compile(
            "\\s*(make (it|that) .{1,20}|(the )?same again|same as last time|another one|one more|double it|repeat (it|that))"
                    + "[\\s.!]*", Pattern.CASE_INSENSITIVE);

    /** The end of a text that already asks for the yes. */
    private static final Pattern ORDER_QUESTION = Pattern.compile(
            "(?s).*\\bplace (the|this|your) order\\?\\s*", Pattern.CASE_INSENSITIVE);

    static ShortAnswer in(String message) {
        return YES_WORDS.matcher(message).matches() ? YES : NO_WORDS.matcher(message).matches() ? NO : OTHER;
    }

    static boolean pointsBack(String message) { return POINTS_BACK.matcher(message).matches(); }

    static boolean asksForTheYes(CharSequence reply) { return ORDER_QUESTION.matcher(reply).matches(); }
}
