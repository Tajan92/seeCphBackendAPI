package app.enums;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure unit tests (no database): checks that every EventCategory is linked to the right MainCategory
 * and that the lookups built from that link work.
 */
class EventCategoryTest {

    // ---------- Every subcategory has exactly one main category ----------

    @ParameterizedTest
    @EnumSource(EventCategory.class)
    void everyEventCategoryHasAMainCategory(EventCategory category) {
        assertThat(category.getMain())
                .as("%s has no main category", category)
                .isNotNull();
    }

    @ParameterizedTest
    @EnumSource(MainCategory.class)
    void everyMainCategoryHasAtLeastOneSubcategory(MainCategory main) {
        assertThat(EventCategory.ofMain(main))
                .as("%s has no subcategories, so it would always be empty in the frontend", main)
                .isNotEmpty();
    }

    @Test
    void ofMainSplitsAllCategoriesWithoutGapsOrDuplicates() {
        List<EventCategory> fromAllMains = Arrays.stream(MainCategory.values())
                .flatMap(main -> EventCategory.ofMain(main).stream())
                .toList();

        assertThat(fromAllMains)
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrder(EventCategory.values());
    }

    @ParameterizedTest
    @EnumSource(MainCategory.class)
    void ofMainOnlyReturnsCategoriesWithThatMain(MainCategory main) {
        assertThat(EventCategory.ofMain(main))
                .allSatisfy(category -> assertThat(category.getMain()).isEqualTo(main));
    }

    // ---------- Specific mappings (one or more per main category) ----------

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "ROCK, MUSIC",
            "HIP_HOP_RAP, MUSIC",
            "MUSIC, MUSIC",
            "TECHNO, NIGHTLIFE",
            "PARTY_CLUB, NIGHTLIFE",
            "THEATRE, ARTS_THEATRE",
            "OPERA, ARTS_THEATRE",
            "COMEDY, COMEDY",
            "SOCCER, SPORTS",
            "FITNESS, SPORTS",
            "CINEMA, FILM",
            "DOCUMENTARY, FILM",
            "FAMILY, FAMILY",
            "CHILDRENS_THEATRE, FAMILY",
            "CHILDRENS_MUSIC, FAMILY",
            "FOOD_DRINK, FESTIVALS_FOOD",
            "HOLIDAY, FESTIVALS_FOOD",
            "WORKSHOP, WORKSHOPS_TALKS",
            "LECTURE_SEMINAR, WORKSHOPS_TALKS",
            "MULTIMEDIA, OTHER",
            "OTHERS, OTHER"
    })
    void categoryBelongsToExpectedMain(EventCategory category, MainCategory expectedMain) {
        assertThat(category.getMain()).isEqualTo(expectedMain);
    }

    @Test
    void musicGenresAreUnderMusicButClubNightsAreNot() {
        assertThat(EventCategory.ofMain(MainCategory.MUSIC))
                .contains(EventCategory.ROCK, EventCategory.JAZZ, EventCategory.POP)
                .doesNotContain(EventCategory.TECHNO, EventCategory.CHILDRENS_MUSIC);
    }

    // ---------- Lookups from API labels and aliases ----------

    @ParameterizedTest(name = "\"{0}\" -> {1} ({2})")
    @CsvSource({
            "Rock, ROCK, MUSIC",
            "rock, ROCK, MUSIC",
            "'  Stand-up  ', COMEDY, COMEDY",
            "Hip Hop / Rap, HIP_HOP_RAP, MUSIC",
            "Club Night, PARTY_CLUB, NIGHTLIFE",
            "Film, CINEMA, FILM",
            "Cooking, WORKSHOP, WORKSHOPS_TALKS",
            "Christmas, HOLIDAY, FESTIVALS_FOOD",
            "Yoga, HEALTH_WELLNESS, OTHER"
    })
    void fromLabelFindsCategoryAndItsMain(String label, EventCategory expected, MainCategory expectedMain) {
        EventCategory category = EventCategory.fromLabel(label);

        assertThat(category).isEqualTo(expected);
        assertThat(category.getMain()).isEqualTo(expectedMain);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Not a category", "xyz"})
    void fromLabelWithUnknownValueGivesOthers(String label) {
        assertThat(EventCategory.fromLabel(label)).isEqualTo(EventCategory.OTHERS);
        assertThat(EventCategory.fromLabel(label).getMain()).isEqualTo(MainCategory.OTHER);
    }

    @Test
    void findByLabelOrNameAcceptsEnumNameAndLabel() {
        assertThat(EventCategory.findByLabelOrName("HIP_HOP_RAP")).isEqualTo(EventCategory.HIP_HOP_RAP);
        assertThat(EventCategory.findByLabelOrName("hip_hop_rap")).isEqualTo(EventCategory.HIP_HOP_RAP);
        assertThat(EventCategory.findByLabelOrName("Hip-Hop/Rap")).isEqualTo(EventCategory.HIP_HOP_RAP);
    }

    @Test
    void findByLabelOrNameWithUnknownValueGivesNull() {
        assertThat(EventCategory.findByLabelOrName("Not a category")).isNull();
        assertThat(EventCategory.findByLabelOrName(null)).isNull();
    }

    // ---------- JSON ----------

    @Test
    void mainCategoryIsSerialisedAsItsLabel() throws Exception {
        ObjectMapper mapper = new ObjectMapper();

        assertThat(mapper.writeValueAsString(MainCategory.ARTS_THEATRE)).isEqualTo("\"Arts & Theatre\"");
        assertThat(mapper.writeValueAsString(MainCategory.FESTIVALS_FOOD)).isEqualTo("\"Festivals & Food\"");
    }

    @Test
    void eventCategoryJsonRoundTripKeepsMain() throws Exception {
        ObjectMapper mapper = new ObjectMapper();

        String json = mapper.writeValueAsString(EventCategory.TECHNO);       // "Techno"
        EventCategory back = mapper.readValue(json, EventCategory.class);

        assertThat(json).isEqualTo("\"Techno\"");
        assertThat(back).isEqualTo(EventCategory.TECHNO);
        assertThat(back.getMain()).isEqualTo(MainCategory.NIGHTLIFE);
    }
}