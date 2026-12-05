package app.dto.billetto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;


@JsonIgnoreProperties(ignoreUnknown = true)
public record BillettoDTO(
        String object,
        List<BillettoEvent> data,
        @JsonProperty("has_more") Boolean hasMore,
        Integer total,
        @JsonProperty("next_url") String nextUrl
) {}
