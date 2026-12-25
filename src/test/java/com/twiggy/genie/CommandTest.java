package com.twiggy.genie;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CommandTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            go back                          | BACK
            never mind                       | BACK
            rehne do                         | BACK
            undo                             | UNDO
            Oops!                            | UNDO
            please undo that                 | UNDO
            empty my cart                    | EMPTY
            start over                       | EMPTY
            sab hata do                      | EMPTY
            my usual please                  | REORDER
            same as last time                | REORDER
            repeat my last order             | REORDER
            show me those again              | SHOW_AGAIN
            go back to the options           | SHOW_AGAIN
            where's my food?                 | TRACK
            mera order kahan hai             | TRACK
            cancel my order                  | CANCEL_ORDER
            cancel it                        | CANCEL_ORDER
            """)
    void aWholeMessageWithOneMeaning(String message, Command expected) {
        assertThat(Command.in(message)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"undo the spicy one but keep the rice", "cancel the dosa", "back to back orders", "same as last time but no onions",
            "where is the best biryani", "I want to start a diet", "yes", "no", "remove the dosa", "track record"})
    void anythingLongerIsForTheAi(String message) {
        assertThat(Command.in(message)).isEqualTo(Command.NONE);
    }
}
