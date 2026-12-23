package com.twiggy.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.twiggy.Golden;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

class DietTest {

    static Stream<JsonNode> cases() {
        return Golden.cases("diet_normalization");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void understandsTheWordsPeopleUse(JsonNode c) {
        assertEquals(c.get("diet").asString(), Diet.read(c.get("input").asString()).name());
    }

    @Test
    void refusesADietItDoesNotKnow() {
        Refusal refusal = assertThrows(Refusal.class, () -> Diet.read("keto"));
        assertEquals(RefusalCode.INVALID_DIET, refusal.code());
    }
}
