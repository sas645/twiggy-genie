package com.twiggy.catalog;

/** How far away a restaurant is and how long the food is on the road. The numbers are in docs/DOMAIN_RULES.md, "ETA". */
public final class Eta {

    /** The straight line between two places in kilometres (haversine formula). */
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        throw new UnsupportedOperationException("Eta.distanceKm is not written yet");
    }

    /** Minutes on the road for that distance, rounded up. */
    public static int travelMinutes(double distanceKm) {
        throw new UnsupportedOperationException("Eta.travelMinutes is not written yet");
    }

    private Eta() {}
}
