package com.twiggy.catalog;

/** How far away a restaurant is and how long the food is on the road. The numbers are in docs/DOMAIN_RULES.md, "ETA". */
public final class Eta {

    private static final double EARTH_RADIUS_KM = 6371;
    private static final double ROADS_ARE_LONGER = 1.3;     // than the straight line
    private static final double KM_PER_HOUR = 25;

    /** The straight line between two places in kilometres (haversine formula). */
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double halfLat = Math.toRadians(lat2 - lat1) / 2;
        double halfLng = Math.toRadians(lng2 - lng1) / 2;
        double a = Math.pow(Math.sin(halfLat), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(halfLng), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }

    /** Minutes on the road for that distance, rounded up. */
    public static int travelMinutes(double distanceKm) {
        double hours = distanceKm * ROADS_ARE_LONGER / KM_PER_HOUR;
        return (int) Math.ceil(hours * 60);
    }

    private Eta() {}
}
