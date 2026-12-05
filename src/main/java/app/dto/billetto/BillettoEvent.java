package app.dto.billetto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One event in Billetto's "data" list. Verified against a real response.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BillettoEvent(
        String id,
        String state,                                       // "published"
        String title,
        String description,                                 // can be just "-"
        String url,
        @JsonProperty("image_link") String imageLink,
        @JsonProperty("minimum_price") BillettoPrice minimumPrice,
        BillettoCategorization categorization,
        BillettoLocation location,
        String startdate,
        String enddate
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BillettoPrice(
            @JsonProperty("amount_in_cents") Integer amountInCents,
            String currency
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BillettoCategorization(
            String category,
            String subcategory,
            String type
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BillettoLocation(
            @JsonProperty("location_name") String locationName,
            @JsonProperty("address_line") String addressLine,
            @JsonProperty("address_line_2") String addressLine2,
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
}
