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
}
