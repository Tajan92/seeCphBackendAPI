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
                if (!isInCopenhagenArea(billettoEvent)) continue;
                events.add(convert(billettoEvent));
            } catch (Exception e) {
                log.warn("Billetto event {}: {} not added - {}", billettoEvent.id(), billettoEvent.title(), e.getMessage());
            }
        }
        return events;
    }

    private Event convert(BillettoEvent b) {
        ZonedDateTime start = parseToCopenhagenTime(b.startdate());
        BillettoEvent.BillettoCoordinates coords = b.location() != null ? b.location().coordinates() : null;

        return Event.builder()
                .apiEventId(b.id())
                .sourceEventId(b.id())
                .sourceProvider(SourceProvider.API_BILLETTO)
                .title(b.title())
                .description(b.description())
                .price(priceInKroner(b))
                .free(isFree(b))
                .startDate(start != null ? start.toLocalDate() : null)
                .startTime(start != null ? start.toLocalTime() : null)
                .location(buildAddress(b.location()))
                .latitude(coords != null && coords.latitude() != null ? coords.latitude().toString() : null)
                .longitude(coords != null && coords.longitude() != null ? coords.longitude().toString() : null)
                .category(findCategory(b.category()))
                .imageUrl(b.imageLink() != null ? b.imageLink() : AppConstants.DEFAULT_IMAGE_URL)
                .url(b.url())
                .build();
    }

    // Billetto sends UTC ("...Z"). The app stores Danish local date and time, like Ticketmaster's localDate/localTime.
    private ZonedDateTime parseToCopenhagenTime(String startdate) {
        if (startdate == null || startdate.isBlank()) return null;
        return OffsetDateTime.parse(startdate).atZoneSameInstant(COPENHAGEN);
    }

    // Not saved here: AddressService.createOrFindAddress does that in the save step
    private Address buildAddress(BillettoEvent.BillettoLocation location) {
        if (location == null || location.address() == null) return null;
        return Address.builder()
                .address(location.address())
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

    private EventCategory findCategory(String category) {
        if (category == null) return EventCategory.OTHERS;
        EventCategory found = EventCategory.findByLabelOrName(category);
        return found != null ? found : EventCategory.OTHERS;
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