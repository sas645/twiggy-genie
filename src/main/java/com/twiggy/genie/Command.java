package com.twiggy.genie;

import java.util.regex.Pattern;

/**
 * Whole messages with one clear meaning, in English and Hinglish. Code answers them: at once, always the same way, and also
 * when the free AI answers are used up. Everything longer or less clear goes to the AI.
 */
enum Command {
    BACK("(let'?s )?(go )?back|never ?mind( that| it)?|leave it|forget it|rehne do|chhodo"),
    UNDO("undo( that| it| this| the last (one|change|thing))?|take (that|it) back|put (it|that|them) back|revert( that| it)?"
            + "|oops|that was a mistake|wapas( karo| kar do)?"),
    EMPTY("(empty|clear)( my| the)? (cart|plate)|remove everything|take everything off|start (over|again|fresh)"
            + "|sab (hata do|hatao)"),
    REORDER("((the |my )?usual|same (again|as last time|as before|order( again)?)|re-?order( it| that| my last order)?"
            + "|order (it|that|the same)( thing)? again|repeat( my)?( last)? order|(wahi|same) (wala|order) (phir se|firse|dobara))"),
    SHOW_AGAIN("(show|give)( me)? (those|them|these|the (options|list|dishes)|the (previous|last|first|old) (ones|options|dishes))"
            + "( again)?|(go )?back to (the )?(options|list|dishes|results|search)|previous (options|results|dishes)"
            + "|(phir se|wapas) dikhao"),
    TRACK("(where('?s| is) (my|the) (food|order)( now)?|track( it| my order| the order)?|(order )?status|status of my order"
            + "|(mera )?(order|khana) kahan (hai|pahuncha))"),
    CANCEL_ORDER("(can you |i want to )?cancel( (it|(my|the|that|this)( last)? order))?|(mera )?order cancel (karo|kar do)"),
    NONE("(?!)");       // matches nothing

    private final Pattern words;

    Command(String words) {
        this.words = Pattern.compile("\\s*(please |ok(ay)?,? |no,? |wait,? |actually,? )*(" + words + ")( please)?[\\s.!?]*",
                Pattern.CASE_INSENSITIVE);
    }

    static Command in(String message) {
        String text = message.replace('’', '\'');
        for (Command command : values()) {
            if (command.words.matcher(text).matches()) {
                return command;
            }
        }
        return NONE;
    }
}
