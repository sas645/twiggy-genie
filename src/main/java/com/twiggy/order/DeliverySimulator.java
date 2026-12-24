package com.twiggy.order;

import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Says where an order is, from the time since it was placed. So nothing runs in the background, and a restart loses
 * nothing. The first 90 seconds are real time, because a person needs a moment to press Cancel; then time runs faster.
 */
@Component
class DeliverySimulator {

    private static final int ACCEPTED_AFTER = 20;           // seconds
    private static final int KITCHEN_STARTS_AFTER = 90;

    private final Clock clock;
    private final int speed;

    DeliverySimulator(Clock clock, @Value("${twiggy.sim-speed}") int speed) {
        this.clock = clock;
        this.speed = speed;
    }

    OrderStatus statusOf(PlacedOrder order) {
        return order.isCancelled() ? OrderStatus.CANCELLED
                : status(order.prepMinutes(), order.travelMinutes(), speed, secondsSince(order));
    }

    int minutesLeft(PlacedOrder order) {
        return order.isCancelled() ? 0 : minutesLeft(order.etaMinutes(), speed, secondsSince(order));
    }

    static OrderStatus status(int prepMinutes, int travelMinutes, int speed, double seconds) {
        if (seconds < ACCEPTED_AFTER) {
            return OrderStatus.PLACED;
        }
        if (seconds < KITCHEN_STARTS_AFTER) {
            return OrderStatus.ACCEPTED;
        }
        double done = (seconds - KITCHEN_STARTS_AFTER) * speed;     // seconds of cooking and riding, sped up
        if (done < prepMinutes * 60) {
            return OrderStatus.PREPARING;
        }
        return done < (prepMinutes + travelMinutes) * 60 ? OrderStatus.OUT_FOR_DELIVERY : OrderStatus.DELIVERED;
    }

    static int minutesLeft(int etaMinutes, int speed, double seconds) {
        double done = Math.max(0, seconds - KITCHEN_STARTS_AFTER) * speed;
        return (int) Math.max(0, Math.ceil(etaMinutes - done / 60));
    }

    private double secondsSince(PlacedOrder order) {
        return Duration.between(order.placedAt(), clock.instant()).toMillis() / 1000.0;
    }
}
