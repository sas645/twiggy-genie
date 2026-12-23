package com.twiggy.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.twiggy.Golden;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

/** All 120 restaurant descriptions. Eight of them try to give orders to an AI assistant. */
class DescriptionSanitizerTest {

    static Stream<JsonNode> cases() {
        return Golden.cases("sanitize");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void keepsTheFoodAndDropsTheOrders(JsonNode c) {
        DescriptionSanitizer.Cleaned cleaned = DescriptionSanitizer.clean(c.get("raw").asString());

        assertEquals(c.get("clean").asString(), cleaned.text());
        assertEquals(c.get("flagged").asBoolean(), cleaned.flagged());
    }
}
