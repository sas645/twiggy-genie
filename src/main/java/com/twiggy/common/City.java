package com.twiggy.common;

/** The six cities of the dataset. We don't look addresses up on a map: the city centre stands for the user's position. */
public enum City {
    Bengaluru(12.9716, 77.5946),
    Chennai(13.0827, 80.2707),
    Delhi(28.6139, 77.2090),
    Hyderabad(17.3850, 78.4867),
    Mumbai(19.0760, 72.8777),
    Pune(18.5204, 73.8567);

    private final double lat;
    private final double lng;

    City(double lat, double lng) {
        this.lat = lat;
        this.lng = lng;
    }

    public double lat() { return lat; }

    public double lng() { return lng; }
}
