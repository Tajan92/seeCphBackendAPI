package app.entities;

import app.config.HibernateTestConfig;
import app.enums.EventCategory;
import app.enums.MainCategory;
import app.utils.TestDataCreator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EventMainCategoryTest {

    private EntityManagerFactory emf;

    @BeforeAll
    void setUpAll() {
        emf = HibernateTestConfig.getEntityManagerFactory();
    }

    @BeforeEach
    void setUp() {
        TestDataCreator.clearDatabase(emf);
    }

    private Event persistEvent(EventCategory category) {
        Event event = Event.builder()
                .title("Category test " + category)
                .startDate(LocalDate.now().plusDays(1))
                .category(category)
                .build();

        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            em.persist(event);
            em.getTransaction().commit();
        }
        return event;
    }

    private Event readEvent(int id) {
        try (EntityManager em = emf.createEntityManager()) {   // new EntityManager = read from the database, not the cache
            return em.find(Event.class, id);
        }
    }

    @Test
    void savedCategoryKeepsItsMainCategory() {
        Event saved = persistEvent(EventCategory.HIP_HOP_RAP);

        Event found = readEvent(saved.getEventId());

        assertThat(found.getCategory()).isEqualTo(EventCategory.HIP_HOP_RAP);
        assertThat(found.getCategory().getMain()).isEqualTo(MainCategory.MUSIC);
    }

    @ParameterizedTest
    @EnumSource(value = EventCategory.class, names = {"TECHNO", "COMEDY", "CINEMA", "WORKSHOP", "OTHERS"})
    void everyMainCategoryRoundTripsThroughTheDatabase(EventCategory category) {
        Event saved = persistEvent(category);

        Event found = readEvent(saved.getEventId());

        assertThat(found.getCategory()).isEqualTo(category);
        assertThat(found.getCategory().getMain()).isEqualTo(category.getMain());
    }

    @Test
    void categoryIsStoredAsEnumNameNotNumber() {
        // @Enumerated(STRING): new categories can be added anywhere in the enum without changing saved data
        Event saved = persistEvent(EventCategory.PARTY_CLUB);

        try (EntityManager em = emf.createEntityManager()) {
            Object stored = em.createNativeQuery("SELECT event_category FROM event WHERE event_id = :id")
                    .setParameter("id", saved.getEventId())
                    .getSingleResult();

            assertThat(stored).isEqualTo("PARTY_CLUB");
        }
    }

    @Test
    void eventWithoutCategoryIsAllowed() {
        Event saved = persistEvent(null);

        Event found = readEvent(saved.getEventId());

        assertThat(found.getCategory()).isNull();
    }
}