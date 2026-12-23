package com.twiggy.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.twiggy.Golden;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

/** "Peanuts", "moongphali" and "groundnut" all mean peanut. "Sesame" is kept as a word we can't check. */
class AllergenNormalizerTest {

    static Stream<JsonNode> cases() {
        return Golden.cases("allergen_normalization");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void matchesGolden(JsonNode c) {
        AllergenNormalizer.Result result = AllergenNormalizer.normalize(Golden.strings(c.get("input")));

        assertEquals(Golden.strings(c.get("known")), result.known().stream().map(Enum::name).toList());
        assertEquals(Golden.strings(c.get("unverified")), List.copyOf(result.unverified()));
    }
}
