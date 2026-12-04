package app.utils;

import app.dto.billetto.BillettoDTO;
import app.dto.ticketMaster.TicketMasterDTO;
import app.entities.Event;
import app.exceptions.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.http.HttpStatus;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
public class APIReader {
    // ----- Gemini -----
    private static final String GEMINI_MODEL = "gemini-3.5-flash-lite";
    private static final String GEMINI_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/" + GEMINI_MODEL + ":generateContent";

    // ----- Ticketmaster -----
    private static final String TM_URL = "https://app.ticketmaster.com/discovery/v2/events.json?countryCode=DK&latlong=55.6761,12.5683&radius=15&unit=km&sort=date,asc&size=%d&page=%d&apikey=%s";
    private static final int TM_PAGE_SIZE = 200;
    private static final int TM_MAX_PAGES = 1000 / TM_PAGE_SIZE;

    // ----- Billetto -----
    private static final String BILLETTO_URL = "https://billetto.dk/api/v3/public/events?limit=%d";
    private static final int BILLETTO_PAGE_SIZE = 100;
    private static final int BILLETTO_MAX_PAGES = 10;
    private static final long BILLETTO_MIN_COOL_OFF_MS = 60_000;   // Billetto: at least 1 minute after a 429

    // ----- API keys (environment variables, never hardcoded) -----
    private final String geminiApiKey = System.getenv("GEMINI_API_KEY");
    private final String ticketMasterApiKey = System.getenv("TICKETMASTER_API_KEY");
    private final String billettoApiKeypair = System.getenv("BILLETTO_API_KEYPAIR");   // "<key id>:<secret>"

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    // ===================== TICKETMASTER =====================

    public List<TicketMasterDTO> getApiAsTmDTO() {
        if (ticketMasterApiKey == null || ticketMasterApiKey.isBlank()) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR.getCode(), "TICKETMASTER_API_KEY is not configured");
        }

        List<TicketMasterDTO> ticketMasterDTOs = new ArrayList<>();
        try {
            JsonNode firstPage = fetchTmPage(0);
            ticketMasterDTOs.add(objectMapper.treeToValue(firstPage, TicketMasterDTO.class));

            int totalPages = Math.min(firstPage.path("page").path("totalPages").asInt(1), TM_MAX_PAGES);
            for (int i = 1; i < totalPages; i++) {
                Thread.sleep(250);
                ticketMasterDTOs.add(objectMapper.treeToValue(fetchTmPage(i), TicketMasterDTO.class));
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY.getCode(), "Failed to fetch Ticket Master API", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR.getCode(), "Ticketmaster thread was interrupted", e);
        }
        return ticketMasterDTOs;
    }

    private JsonNode fetchTmPage(int page) throws IOException, InterruptedException {
        String url = String.format(TM_URL, TM_PAGE_SIZE, page, ticketMasterApiKey);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != HttpStatus.OK.getCode()) {
            throw new IOException("Ticketmaster returned status " + response.statusCode() + " for page " + page);
        }
        return objectMapper.readTree(response.body());
    }

    // ===================== BILLETTO =====================

    public List<BillettoDTO> getApiAsBillettoDTO() {
        // Missing key: skip Billetto instead of failing, so the Ticketmaster sync still runs
        if (billettoApiKeypair == null || billettoApiKeypair.isBlank()) {
            log.warn("BILLETTO_API_KEYPAIR is not configured, skipping Billetto");
            return List.of();
        }

        List<BillettoDTO> pages = new ArrayList<>();
        String url = String.format(BILLETTO_URL, BILLETTO_PAGE_SIZE);
        boolean hasRetried = false;

        try {
            int fetched = 0;
            while (fetched < BILLETTO_MAX_PAGES && url != null) {
                if (fetched > 0) Thread.sleep(250);

                HttpResponse<String> response = sendBillettoRequest(url);

                // 429: wait as Billetto asks, retry the same page once, then give up for this sync
                if (response.statusCode() == HttpStatus.TOO_MANY_REQUESTS.getCode()) {
                    if (hasRetried) {
                        log.warn("Billetto is still throttling, stopping this sync with {} pages", pages.size());
                        break;
                    }
                    long waitMs = Math.max(headerAsLong(response, "X-Ratelimit-Retry-After"), BILLETTO_MIN_COOL_OFF_MS);
                    log.warn("Billetto rate limit reached, waiting {} ms", waitMs);
                    Thread.sleep(waitMs);
                    hasRetried = true;
                    continue;
                }

                if (response.statusCode() != HttpStatus.OK.getCode()) {
                    throw new IOException("Billetto returned status " + response.statusCode());
                }

                BillettoDTO page = objectMapper.readValue(response.body(), BillettoDTO.class);
                pages.add(page);
                fetched++;
                // TO VERIFY: Billetto's pagination field names (see BillettoDTO)
                url = Boolean.TRUE.equals(page.hasMore()) ? page.next() : null;

                // Stop BEFORE the allowance runs out: going below 0 gives an extended cool-off
                long cost = headerAsLong(response, "X-Ratelimit-Cost");
                long remaining = headerAsLong(response, "X-Ratelimit-Remaining");
                log.info("Billetto page {}: cost {}, remaining {}", fetched, cost, remaining);
                if (cost > 0 && remaining >= 0 && remaining < cost * 2) {
                    log.warn("Billetto allowance is low ({} left), stopping early", remaining);
                    break;
                }
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY.getCode(), "Failed to fetch Billetto API", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR.getCode(), "Billetto thread was interrupted", e);
        }
        return pages;
    }

    private HttpResponse<String> sendBillettoRequest(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Api-Keypair", billettoApiKeypair)
                .header("Accept", "application/json")
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    // Reads a numeric header; -1 if it is missing or not a number
    private long headerAsLong(HttpResponse<String> response, String name) {
        return response.headers().firstValue(name)
                .map(value -> {
                    try {
                        return Long.parseLong(value.trim());
                    } catch (NumberFormatException e) {
                        return -1L;
                    }
                })
                .orElse(-1L);
    }

    // ===================== GEMINI =====================

    public String geminiDescriptionCreator(Event event) {
        if (geminiApiKey == null || geminiApiKey.isBlank()) {
            return DefaultDescription.generateDefaultDescription(event);
        }
        try {
            String address = event.getLocation() != null ? event.getLocation().getAddress() : "";
            String prompt = "Write a very short, single-sentence description in English for the event: "
                    + event.getTitle() + " at " + address + " (Link: " + event.getUrl() + ")";

            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of("maxOutputTokens", 60));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GEMINI_ENDPOINT))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", geminiApiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != HttpStatus.OK.getCode()) {
                log.warn("Gemini returned status {} for event '{}'", response.statusCode(), event.getTitle());
                return DefaultDescription.generateDefaultDescription(event);
            }

            String aiText = objectMapper.readTree(response.body())
                    .path("candidates").path(0).path("content").path("parts").path(0).path("text")
                    .asText();

            if (aiText.isBlank()) {
                return DefaultDescription.generateDefaultDescription(event);
            }
            return aiText.trim() + " (Description created with AI)";

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return DefaultDescription.generateDefaultDescription(event);
        } catch (Exception e) {
            log.warn("Gemini description failed for event '{}': {}", event.getTitle(), e.getMessage());
            return DefaultDescription.generateDefaultDescription(event);
        }
    }
}