package app.restAssured;

import app.config.ApplicationConfig;
import app.config.HibernateTestConfig;
import app.dto.event.EventDTORequest;
import app.entities.Event;
import app.entities.users.User;
import app.enums.EventCategory;
import app.enums.MainCategory;
import app.utils.TestDataCreator;
import io.javalin.Javalin;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class EventControllerRestAssuredTest {
    private static Javalin app;
    private static EntityManagerFactory emf;
    private static ApplicationConfig applicationConfig;

    private Map<String, Event> eventMap;
    private Map<String, User> userMap;

    private String adminToken;
    private String organizerToken;
    private String attendeeToken;

    @BeforeAll
    void init() {
        emf = HibernateTestConfig.getEntityManagerFactory();
        applicationConfig = new ApplicationConfig(emf);
        app = applicationConfig.startServer(7070);
        RestAssured.baseURI = "http://localhost:7070/api/v1";
        resetData();
        adminToken = login(userMap.get("admin").getEmail(), "12345678");
        organizerToken = login(userMap.get("organizer2").getEmail(), "12345678");
        attendeeToken = login(userMap.get("attendee").getEmail(), "12345678");
    }

    @BeforeEach
    void setUp() {
        resetData();
    }

    @AfterEach
    void tearDown() {
        eventMap.clear();
        userMap.clear();
    }

    @AfterAll
    static void shutDown() {
        applicationConfig.stopServer(app);
    }

    // ===================== HELPERS =====================

    private void resetData() {
        TestDataCreator.clearDatabase(emf);
        eventMap = TestDataCreator.createEvents(emf);
        userMap = TestDataCreator.createUsers(emf);
    }

    private String login(String email, String password) {
        return given()
                .contentType(ContentType.JSON)
                .body(Map.of("email", email, "password", password))
                .when()
                .post("/login")
                .then()
                .statusCode(200)
                .extract()
                .path("token");
    }

    private EventDTORequest validEvent(String title) {
        return new EventDTORequest(title, "Description", 200, false, "Kongens Lyngby", "2800", "Hovedgaden 1",
                LocalTime.of(18, 0), LocalDate.of(2027, 6, 6), "https://www.newevent.dk", "https://www.image.dk",
                false, EventCategory.MUSIC);
    }

    private int createEvent(String token) {
        return given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(validEvent("My Event"))
                .when()
                .post("/events")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    // /events is paged now: totalElements counts all matching events, not just this page
    private void assertEventCount(int expected) {
        given()
                .when()
                .get("/events")
                .then()
                .statusCode(200)
                .body("totalElements", is(expected));
    }

    // ===================== READ =====================

    @Test
    void readAllEventsIsOpenForEveryone() {
        given()
                .when()
                .get("/events")
                .then()
                .statusCode(200)
                .body("content.size()", is(2))
                .body("page", is(1))
                .body("totalElements", is(2))
                .body("totalPages", is(1));
    }

    @Test
    void readEventsSecondPageHasTheOtherEvent() {
        Integer firstId = given().when().get("/events?pageSize=1&page=1")
                .then().statusCode(200)
                .body("content.size()", is(1))
                .body("totalPages", is(2))
                .extract().path("content[0].id");

        Integer secondId = given().when().get("/events?pageSize=1&page=2")
                .then().statusCode(200)
                .body("content.size()", is(1))
                .extract().path("content[0].id");

        assertThat(secondId, not(firstId));
    }

    @Test
    void readEventsPageAfterLastIsEmpty() {
        given()
                .when()
                .get("/events?pageSize=20&page=2")
                .then()
                .statusCode(200)
                .body("content.size()", is(0))
                .body("totalElements", is(2));
    }

    @Test
    void readEventsFilteredByCategory() {
        given()
                .when()
                .get("/events?category=Comedy")
                .then()
                .statusCode(200)
                .body("content.size()", is(1))
                .body("totalElements", is(1))
                .body("content[0].title", equalTo("Stand-up Comedy Night"));
    }

    @Test
    void readEventsWithUnknownCategoryGives400() {
        given()
                .when()
                .get("/events?category=NotACategory")
                .then()
                .statusCode(400);
    }

    @Test
    void readEventsWithWrongDateFormatGives400() {
        given()
                .when()
                .get("/events?startDate=15-11-2026")
                .then()
                .statusCode(400);
    }

    @Test
    void readEventsWithEndDateBeforeStartDateGives400() {
        given()
                .when()
                .get("/events?startDate=2026-12-10&endDate=2026-12-01")
                .then()
                .statusCode(400)
                .body("error", equalTo("endDate cannot be before startDate"));
    }

    @Test
    void readActiveCategories() {
        given()
                .when()
                .get("/events/active-categories")
                .then()
                .statusCode(200)
                .body("size()", is(2));
    }

    @Test
    void readEventById() {
        given()
                .when()
                .get("/events/1")
                .then()
                .statusCode(200)
                .body("id", equalTo(1))
                .body("title", equalTo("Lukas Graham"));
    }

    @Test
    void readEventByIdNotFoundGives404() {
        given()
                .when()
                .get("/events/10")
                .then()
                .statusCode(404);
    }

    @Test
    void readEventByIdNegativeIdGives400() {
        given()
                .when()
                .get("/events/-5")
                .then()
                .statusCode(400)
                .body("error", equalTo("Id must be positive"));
    }

    // ===================== CREATE =====================

    @Test
    void createEventAsOrganizer() {
        given()
                .header("Authorization", "Bearer " + organizerToken)
                .contentType(ContentType.JSON)
                .body(validEvent("New Event"))
                .when()
                .post("/events")
                .then()
                .log().ifValidationFails()
                .statusCode(201)
                .body("title", equalTo("New Event"))
                .body("id", notNullValue());

        assertEventCount(3);
    }

    @Test
    void createEventWithBlankDescriptionGives400() {
        EventDTORequest request = new EventDTORequest("New Event", "", 200, false, "Kongens Lyngby", "2800",
                "Hovedgaden 1", LocalTime.of(18, 0), LocalDate.of(2027, 6, 6), "https://www.newevent.dk",
                "https://www.image.dk", false, EventCategory.MUSIC);

        given()
                .header("Authorization", "Bearer " + organizerToken)
                .contentType(ContentType.JSON)
                .body(request)
                .when()
                .post("/events")
                .then()
                .statusCode(400)
                .body("error", containsString("Description must be filled out"));

        assertEventCount(2);
    }

    @Test
    void createEventWithoutTokenGives401() {
        given()
                .contentType(ContentType.JSON)
                .body(validEvent("No token"))
                .when()
                .post("/events")
                .then()
                .statusCode(401);

        assertEventCount(2);
    }

    @Test
    void createEventAsAttendeeGives403() {
        given()
                .header("Authorization", "Bearer " + attendeeToken)
                .contentType(ContentType.JSON)
                .body(validEvent("Attendee event"))
                .when()
                .post("/events")
                .then()
                .statusCode(403);

        assertEventCount(2);
    }

    // /events/mine is not paged, so it is still a plain list
    @Test
    void readMyEventsAsOrganizer() {
        int myEventId = createEvent(organizerToken);

        given()
                .header("Authorization", "Bearer " + organizerToken)
                .when()
                .get("/events/mine")
                .then()
                .statusCode(200)
                .body("content.size()", is(1))
                .body("content[0].id", equalTo(myEventId))
                .body("totalElements", is(1))
                .body("totalPages", is(1));
    }

    @Test
    void readMyEventsSecondPage() {
        createEvent(organizerToken);
        createEvent(organizerToken);

        given()
                .header("Authorization", "Bearer " + organizerToken)
                .when()
                .get("/events/mine?pageSize=1&page=2")
                .then()
                .statusCode(200)
                .body("content.size()", is(1))
                .body("totalElements", is(2))
                .body("totalPages", is(2));
    }

    @Test
    void readMyEventsAsAttendeeGives403() {
        given()
                .header("Authorization", "Bearer " + attendeeToken)
                .when()
                .get("/events/mine")
                .then()
                .statusCode(403);
    }

    // ===================== UPDATE =====================

    @Test
    void updateEventAsAdmin() {
        given()
                .header("Authorization", "Bearer " + adminToken)
                .contentType(ContentType.JSON)
                .body(validEvent("Updated by admin"))
                .when()
                .put("/events/1")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("title", equalTo("Updated by admin"));

        assertEventCount(2);
    }

    @Test
    void updateOwnEventAsOrganizer() {
        int myEventId = createEvent(organizerToken);

        given()
                .header("Authorization", "Bearer " + organizerToken)
                .contentType(ContentType.JSON)
                .body(validEvent("My Updated Event"))
                .when()
                .put("/events/" + myEventId)
                .then()
                .statusCode(200)
                .body("title", equalTo("My Updated Event"));
    }

    @Test
    void updateOthersEventAsOrganizerGives403() {
        // Event 1 is not owned by organizer2
        given()
                .header("Authorization", "Bearer " + organizerToken)
                .contentType(ContentType.JSON)
                .body(validEvent("Hijacked"))
                .when()
                .put("/events/1")
                .then()
                .statusCode(403)
                .body("error", equalTo("You can only change your own events"));
    }

    @Test
    void updateEventAsAttendeeGives403() {
        given()
                .header("Authorization", "Bearer " + attendeeToken)
                .contentType(ContentType.JSON)
                .body(validEvent("Attendee edit"))
                .when()
                .put("/events/1")
                .then()
                .statusCode(403);
    }

    @Test
    void updateEventNegativeIdGives400() {
        given()
                .header("Authorization", "Bearer " + adminToken)
                .contentType(ContentType.JSON)
                .body(validEvent("New Event"))
                .when()
                .put("/events/-5")
                .then()
                .statusCode(400);

        assertEventCount(2);
    }

    @Test
    void updateEventNotFoundGives404() {
        given()
                .header("Authorization", "Bearer " + adminToken)
                .contentType(ContentType.JSON)
                .body(validEvent("New Event"))
                .when()
                .put("/events/10")
                .then()
                .statusCode(404);

        assertEventCount(2);
    }

    // ===================== DELETE =====================

    @Test
    void deleteEventAsAdmin() {
        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .delete("/events/1")
                .then()
                .statusCode(204);

        assertEventCount(1);
    }

    @Test
    void deleteOwnEventAsOrganizer() {
        int myEventId = createEvent(organizerToken);

        given()
                .header("Authorization", "Bearer " + organizerToken)
                .when()
                .delete("/events/" + myEventId)
                .then()
                .statusCode(204);

        assertEventCount(2);
    }

    @Test
    void deleteOthersEventAsOrganizerGives403() {
        given()
                .header("Authorization", "Bearer " + organizerToken)
                .when()
                .delete("/events/1")
                .then()
                .statusCode(403);

        assertEventCount(2);
    }

    @Test
    void deleteFavouriteEventRemovesItFromFavourites() {
        given()
                .header("Authorization", "Bearer " + attendeeToken)
                .when()
                .post("/users/my/favorites/1")
                .then()
                .statusCode(204);

        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .delete("/events/1")
                .then()
                .statusCode(204);

        given()
                .header("Authorization", "Bearer " + attendeeToken)
                .when()
                .get("/users/my/favorites")
                .then()
                .statusCode(200)
                .body("size()", is(0));
    }

    @Test
    void deleteEventNegativeIdGives400() {
        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .delete("/events/-5")
                .then()
                .statusCode(400);

        assertEventCount(2);
    }

    @Test
    void deleteEventNotFoundGives404() {
        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .delete("/events/10")
                .then()
                .statusCode(404);

        assertEventCount(2);
    }

    @Test
    void deleteOwnAccountAttendee() {
        given()
                .header("Authorization", "Bearer " + attendeeToken)
                .when()
                .delete("/users/my")
                .then()
                .statusCode(204);
    }

    @Test
    void deleteOwnAccountOrganizer() {
        given()
                .header("Authorization", "Bearer " + organizerToken)
                .when()
                .delete("/users/my")
                .then()
                .statusCode(204);
    }

    @Test
    void deleteOwnAccountAdminGives403() {
        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .delete("/users/my")
                .then()
                .statusCode(403);
    }

    // ===================== HIGHLIGHTS & AREAS (plain lists, not paged) =====================

    @Test
    void readHighlightsIsPublic() {
        TestDataCreator.clearDatabase(emf);
        TestDataCreator.createHighlightEvents(emf);

        given()
                .when()
                .get("/events/highlights")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .body("size()", is(9))
                .body("[0].title", equalTo("Highlighted Event"))
                .body("[1].title", equalTo("Highlighted Far Event"))
                .body("title", not(hasItem("Past Event")))
                .body("title", not(hasItem("Far Future Event")));
    }

    @Test
    void readHighlightsReturnsSameEventsTwiceInARow() {
        TestDataCreator.clearDatabase(emf);
        TestDataCreator.createHighlightEvents(emf);

        List<Integer> first = given().when().get("/events/highlights")
                .then().statusCode(200).extract().path("id");
        List<Integer> second = given().when().get("/events/highlights")
                .then().statusCode(200).extract().path("id");

        assertThat(second, is(first));
    }

    @Test
    void readHighlightsIsNotTreatedAsAnId() {
        // Fails with 400 ("highlights" is not a number) if the route is registered after /events/{id}
        given()
                .when()
                .get("/events/highlights")
                .then()
                .statusCode(200);
    }

    @Test
    void readAreasIsPublicAndOnlyHasUpcomingCities() {
        TestDataCreator.clearDatabase(emf);
        TestDataCreator.createHighlightEvents(emf);   // all events are in "København K"

        given()
                .when()
                .get("/events/areas")
                .then()
                .statusCode(200)
                .body("size()", is(1))
                .body("[0]", equalTo("København K"));
    }

    @Test
    void readMainCategoriesHasKeyAndLabel() {
        given()
                .when()
                .get("/events/main-categories")
                .then()
                .statusCode(200)
                .body("size()", is(MainCategory.values().length))
                .body("find { it.key == 'ARTS_THEATRE' }.label", equalTo("Arts & Theatre"));
    }

    @Test
    void readCategoriesUnderMainCategory() {
        given()
                .when()
                .get("/events/main-categories/MUSIC/categories")
                .then()
                .statusCode(200)
                .body("size()", is(1))
                .body("[0]", equalTo("Music"));
    }

    @Test
    void readCategoriesUnderMainCategoryIsCaseInsensitive() {
        given()
                .when()
                .get("/events/main-categories/comedy/categories")
                .then()
                .statusCode(200)
                .body("[0]", equalTo("Comedy"));
    }

    @Test
    void readCategoriesUnderMainCategoryWithoutEventsIsEmpty() {
        given()
                .when()
                .get("/events/main-categories/SPORTS/categories")
                .then()
                .statusCode(200)
                .body("size()", is(0));
    }

    @Test
    void readCategoriesUnderUnknownMainCategoryGives400() {
        given()
                .when()
                .get("/events/main-categories/NOPE/categories")
                .then()
                .statusCode(400)
                .body("error", equalTo("Unknown main category: NOPE"));
    }

    @Test
    void readEventsFilteredByMainCategory() {
        given()
                .when()
                .get("/events?mainCategory=MUSIC")
                .then()
                .statusCode(200)
                .body("totalElements", is(1))
                .body("content[0].title", equalTo("Lukas Graham"));
    }

    @Test
    void readEventsMainCategoryWithoutEventsIsEmpty() {
        given()
                .when()
                .get("/events?mainCategory=SPORTS")
                .then()
                .statusCode(200)
                .body("content.size()", is(0))
                .body("totalElements", is(0));
    }

    @Test
    void readEventsMainCategoryAndCategoryMustBothMatch() {
        // Comedy is not under Music, so nothing matches both
        given()
                .when()
                .get("/events?mainCategory=MUSIC&category=Comedy")
                .then()
                .statusCode(200)
                .body("totalElements", is(0));
    }

    @Test
    void readEventsWithUnknownMainCategoryGives400() {
        given()
                .when()
                .get("/events?mainCategory=NOPE")
                .then()
                .statusCode(400);
    }

    @Test
    void readAllCategoriesUnderMainCategoryIncludesOnesWithoutEvents() {
        given()
                .when()
                .get("/events/main-categories/MUSIC/categories?all=true")
                .then()
                .statusCode(200)
                .body("size()", is(EventCategory.ofMain(MainCategory.MUSIC).size()))
                .body("$", hasItems("Rock", "Jazz", "Music"));   // only "Music" has an event in the test data
    }

    @Test
    void readEventByIdIncludesMainCategory() {
        given()
                .when()
                .get("/events/1")
                .then()
                .statusCode(200)
                .body("category", equalTo("Music"))
                .body("mainCategory", equalTo("MUSIC"));
    }

    @Test
    void readEventsByOrganizerIdAsAdmin() {
        int eventId = createEvent(organizerToken);
        int organizerId = userMap.get("organizer2").getUserId();

        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .get("/organizers/" + organizerId + "/events")
                .then()
                .statusCode(200)
                .body("totalElements", is(1))
                .body("content[0].id", equalTo(eventId));
    }

    @Test
    void readEventsByOrganizerIdForNonOrganizerGives404() {
        int adminId = userMap.get("admin").getUserId();

        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .get("/organizers/" + adminId + "/events")
                .then()
                .statusCode(404);
    }

    @Test
    void readEventsByOrganizerIdAsOrganizerGives403() {
        given()
                .header("Authorization", "Bearer " + organizerToken)
                .when()
                .get("/organizers/1/events")
                .then()
                .statusCode(403);
    }

    @Test
    void deleteOrganizerWithEventsAsAdmin() {
        createEvent(organizerToken);
        int organizerId = userMap.get("organizer2").getUserId();

        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .delete("/users/" + organizerId)
                .then()
                .statusCode(204);

        assertEventCount(2);
    }

    @Test
    void deleteEventWithAdvertAsAdmin() {
        int eventId = createEvent(organizerToken);

        given()
                .header("Authorization", "Bearer " + organizerToken)
                .contentType(ContentType.JSON)
                .body(Map.of("eventId", eventId, "addPlacement", "FRONTPAGE_HIGHLIGHT",
                        "startDate", "2027-01-05", "endDate", "2027-01-06"))
                .when()
                .post("/adverts")
                .then()
                .statusCode(201);

        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .delete("/events/" + eventId)
                .then()
                .statusCode(204);
    }
}