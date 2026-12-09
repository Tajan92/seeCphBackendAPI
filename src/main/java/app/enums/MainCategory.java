package app.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MainCategory {

    MUSIC("Music"),
    NIGHTLIFE("Nightlife"),
    ARTS_THEATRE("Arts & Theatre"),
    COMEDY("Comedy"),
    SPORTS("Sports"),
    FILM("Film"),
    FAMILY("Family"),
    FESTIVALS_FOOD("Festivals & Food"),
    WORKSHOPS_TALKS("Workshops & Talks"),
    OTHER("Other");

    private final String label;

    MainCategory(String label) {
        this.label = label;
    }

    @JsonValue
    public String getLabel() {
        return label;
    }

    public static MainCategory findByLabelOrName(String input) {
        if (input == null || input.isBlank()) return null;
        String value = input.trim();
        for (MainCategory main : values()) {
            if (main.label.equalsIgnoreCase(value) || main.name().equalsIgnoreCase(value.replace('-', '_'))) {
                return main;
            }
        }
        return null;
    }
}