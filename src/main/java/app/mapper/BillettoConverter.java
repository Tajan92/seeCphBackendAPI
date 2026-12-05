package app.mapper;

import app.config.AppConstants;
import app.dto.billetto.BillettoDTO;
import app.dto.billetto.BillettoEvent;
import app.entities.Address;
import app.entities.Event;
import app.enums.EventCategory;
import app.enums.SourceProvider;
import lombok.extern.slf4j.Slf4j;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class BillettoConverter {
    private static final ZoneId COPENHAGEN = ZoneId.of("Europe/Copenhagen");

    // Same area as the Ticketmaster query: 15 km around central Copenhagen
    private static final double CENTER_LAT = 55.6761;
    private static final double CENTER_LNG = 12.5683;
    private static final double RADIUS_KM = 15.0;

    public List<Event> billettoDtoToEvents(BillettoDTO dto) {
        List<Event> events = new ArrayList<>();
        if (dto == null || dto.data() == null) return events;

        for (BillettoEvent billettoEvent : dto.data()) {
            try {
                if (!isUsable(billettoEvent)) continue;
                events.add(convert(billettoEvent));
            } catch (Exception e) {
                log.warn("Billetto event {}: {} not added - {}", billettoEvent.id(), billettoEvent.title(), e.getMessage());
            }
        }
        return events;
    }

    // Only published events with a date, inside the Copenhagen area
    private boolean isUsable(BillettoEvent b) {
        if (b.state() != null && !"published".equalsIgnoreCase(b.state())) return false;
        if (b.startdate() == null || b.startdate().isBlank()) return false;
        return isInCopenhagenArea(b);
    }

    private Event convert(BillettoEvent b) {
        ZonedDateTime start = OffsetDateTime.parse(b.startdate()).atZoneSameInstant(COPENHAGEN);
        BillettoEvent.BillettoCoordinates coords = b.location().coordinates();

        return Event.builder()
                .apiEventId(b.id())
                .sourceEventId(b.id())
                .sourceProvider(SourceProvider.API_BILLETTO)
                .title(b.title() != null ? b.title().trim() : null)
                .description(cleanDescription(b.description()))
                .price(priceInKroner(b))
                .free(isFree(b))
                .startDate(start.toLocalDate())
                .startTime(start.toLocalTime())
                .location(buildAddress(b.location()))
                .latitude(coords.latitude().toString())
                .longitude(coords.longitude().toString())
                .category(mapCategory(b.categorization()))
                .imageUrl(b.imageLink() != null ? b.imageLink() : AppConstants.DEFAULT_IMAGE_URL)
                .url(b.url())
                .build();
    }

    // Billetto uses "-" when the organiser wrote nothing. Null lets the sync add a Gemini/default description.
    private String cleanDescription(String description) {
        if (description == null) return null;
        String trimmed = description.trim();
        return trimmed.isEmpty() || trimmed.equals("-") ? null : trimmed;
    }

    // Not saved here: AddressService.createOrFindAddress does that in the save step
    private Address buildAddress(BillettoEvent.BillettoLocation location) {
        if (location == null || location.addressLine() == null || location.addressLine().isBlank()) return null;
        return Address.builder()
                .address(location.addressLine().trim())
                .city(location.city())
                .postalCode(location.postalCode())
                .build();
    }

    private Double priceInKroner(BillettoEvent b) {
        if (b.minimumPrice() == null || b.minimumPrice().amountInCents() == null) return null;
        return b.minimumPrice().amountInCents() / 100.0;
    }

    private boolean isFree(BillettoEvent b) {
        return b.minimumPrice() != null
                && b.minimumPrice().amountInCents() != null
                && b.minimumPrice().amountInCents() == 0;
    }

    // Billetto's own category keys -> our EventCategory. Unknown keys are logged so they can be added later.
    private EventCategory mapCategory(BillettoEvent.BillettoCategorization categorization) {
        if (categorization == null || categorization.category() == null) return EventCategory.OTHERS;

        String category = categorization.category().toLowerCase();
        EventCategory mapped = switch (category) {
            case "music" -> EventCategory.MUSIC;
            case "food_drink", "food_and_drink", "food" -> EventCategory.FOOD_DRINK;
            case "hobbies" -> EventCategory.SPECIAL_INTEREST_HOBBY;
            case "health", "health_wellness" -> EventCategory.HEALTH_WELLNESS;
            case "sports_fitness", "sport", "sports" -> EventCategory.FITNESS;
            case "performing_visual_arts", "performing_arts", "theatre" -> EventCategory.THEATRE;
            case "arts", "visual_arts" -> EventCategory.FINE_ART;
            case "film_media", "film" -> EventCategory.MULTIMEDIA;
            case "family_education", "family" -> EventCategory.FAMILY;
            case "community", "community_culture", "culture" -> EventCategory.COMMUNITY_CULTURAL;
            case "charity_causes" -> EventCategory.COMMUNITY_CIVIC;
            case "business", "science_technology", "science_tech" -> EventCategory.LECTURE_SEMINAR;
            case "comedy" -> EventCategory.COMEDY;
            case "fashion" -> EventCategory.FASHION;
            case "holiday", "seasonal_holiday" -> EventCategory.HOLIDAY;
            case "science" -> EventCategory.LECTURE_SEMINAR;
            case "seasonal" -> EventCategory.HOLIDAY;
            case "lifestyle" -> EventCategory.HEALTH_WELLNESS;
            case "religion" -> EventCategory.COMMUNITY_CULTURAL;
            case "travel" -> EventCategory.SPECIAL_INTEREST_HOBBY;
            case "government" -> EventCategory.COMMUNITY_CIVIC;
            default -> null;
        };
        if (mapped != null) return mapped;

        // Fall back to the existing label/name lookup, e.g. "dance"
        EventCategory byName = EventCategory.findByLabelOrName(category);
        if (byName != null) return byName;

        log.info("Unknown Billetto category '{}', saved as OTHERS", category);
        return EventCategory.OTHERS;
    }

    // Keeps only events within RADIUS_KM of central Copenhagen. Events without coordinates are skipped.
    private boolean isInCopenhagenArea(BillettoEvent b) {
        if (b.location() == null || b.location().coordinates() == null) return false;
        Double lat = b.location().coordinates().latitude();
        Double lng = b.location().coordinates().longitude();
        if (lat == null || lng == null) return false;
        return distanceKm(CENTER_LAT, CENTER_LNG, lat, lng) <= RADIUS_KM;
    }

    // Haversine: distance between two coordinates on the earth's surface
    private double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
