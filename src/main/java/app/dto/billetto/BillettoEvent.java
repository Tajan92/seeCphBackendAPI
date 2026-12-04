package app.dto.billetto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BillettoEvent(
        String id,
        String title,
        String description,
        String startdate,
        String enddate,
        String url,
        @JsonProperty("image_link") String imageLink,
        BillettoLocation location,
        @JsonProperty("minimum_price") BillettoPrice minimumPrice,
        String category
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BillettoLocation(
            @JsonProperty("location_name") String locationName,
            String address,
            String city,
            @JsonProperty("postal_code") String postalCode,
            @JsonProperty("country_code") String countryCode,
            BillettoCoordinates coordinates
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BillettoCoordinates(
            Double latitude,
            Double longitude
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BillettoPrice(
            @JsonProperty("amount_in_cents") Integer amountInCents,
            String currency
    ) {}
}
