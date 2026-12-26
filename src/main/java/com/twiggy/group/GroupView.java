package com.twiggy.group;

import com.twiggy.catalog.VegType;
import java.time.Instant;
import java.util.List;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * A group order as everyone with the link sees it: who wants what, and the menu to choose from. The host's address, budget
 * and food rules aren't in it.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
record GroupView(String code, Status status, String host, boolean youAreHost, String restaurantName, Instant closesAt,
                 List<Line> items, int total, List<Choice> menu) {

    enum Status { OPEN, ORDERED, CLOSED }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Line(String dishId, String name, int quantity, int lineTotal, List<Part> parts) {}

    record Part(String person, int quantity, boolean you) {}

    /** A dish of the menu. blockedReasons are the reader's own rules; for the host's rules there is only a yes or no. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Choice(String dishId, String name, int price, VegType vegType, double rating, int yours,
                  List<String> blockedReasons, boolean fitsHost) {}
}
