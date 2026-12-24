package com.twiggy.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.Golden;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

class DeliverySimulatorTest {

    static Stream<JsonNode> cases() {
        return Golden.cases("simulator");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void statusMatchesGolden(JsonNode c) {
        OrderStatus status = DeliverySimulator.status(c.get("prep_minutes").asInt(), c.get("travel_minutes").asInt(),
                c.get("speed").asInt(), c.get("real_elapsed_seconds").asDouble());

        assertThat(status).hasToString(c.get("status").asString());
    }

    @ParameterizedTest
    @CsvSource({"0, 36", "90, 36", "91, 36", "96, 35", "150, 26", "305, 1", "306, 0", "9999, 0"})
    void theMinutesCountDownOnceTheKitchenStarts(double seconds, int minutes) {
        assertThat(DeliverySimulator.minutesLeft(36, 10, seconds)).isEqualTo(minutes);
    }
}
