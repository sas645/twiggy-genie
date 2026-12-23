package com.twiggy.common;

/** The six cities of the dataset. We don't look addresses up on a map: the city centre stands for the user's position. */
public enum City {
    Bengaluru(12.9716, 77.5946),
    Chennai(13.0827, 80.2707),
    Delhi(28.6139, 77.2090),
    Hyderabad(17.3850, 78.4867),
    Mumbai(19.0760, 72.8777),
    Pune(18.5204, 73.8567);

    /** Reads the names people use, old ones too. No city means Bengaluru. */
    public static City read(String word) {
        if (word == null || word.isBlank()) {
            return Bengaluru;
        }
        return switch (Words.simplify(word)) {
            case "bengaluru", "bangalore" -> Bengaluru;
            case "chennai", "madras" -> Chennai;
            case "delhi", "new delhi" -> Delhi;
            case "hyderabad" -> Hyderabad;
            case "mumbai", "bombay" -> Mumbai;
            case "pune" -> Pune;
            default -> throw new Refusal(RefusalCode.UNSUPPORTED_CITY, "Twiggy doesn't deliver in " + word + " yet.");
        };
    }

    private final double lat;
    private final double lng;

    City(double lat, double lng) {
        this.lat = lat;
        this.lng = lng;
    }

    public double lat() { return lat; }

    public double lng() { return lng; }
}
