package app.entities;

import app.enums.EventCategory;
import app.enums.MainCategory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.*;

import java.util.Properties;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.MatcherAssert.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class EventMainCategoryTest {

    private EntityManagerFactory emf;
    private EntityManager em;

    @BeforeAll
    public void setup() {
        // Configure H2 in-memory database for testing
        Properties props = new Properties();
        props.put("jakarta.persistence.jdbc.url", "jdbc:h2:mem:testdb");
        props.put("jakarta.persistence.jdbc.driver", "org.h2.Driver");
        props.put("jakarta.persistence.jdbc.user", "sa");
        props.put("jakarta.persistence.jdbc.password", "");
        props.put("eclipselink.ddl-generation", "create-or-override"); // Or use Hibernate's hbm2ddl

        emf = Persistence.createEntityManagerFactory("test-pu", props);
        em = emf.createEntityManager();
    }

    @AfterAll
    public void teardown() {
        if (em != null) em.close();
        if (emf != null) emf.close();
    }

    @Test
    public void testEventCategoryWithMainCategoryPersistence() {
        // Arrange
        Event event = new Event();
        event.setCategory(EventCategory.MUSIC); // This has MainCategory.MUSIC

        // Act
        em.getTransaction().begin();
        em.persist(event);
        em.getTransaction().commit();

        // Query back to verify
        em.clear(); // Clear cache to force a database read
        Event savedEvent = em.createQuery("SELECT e FROM Event e WHERE e.eventId = :id", Event.class)
                .setParameter("id", event.getEventId())
                .getSingleResult();

        // Assert
        assertThat(savedEvent.getCategory()).isEqualTo(EventCategory.MUSIC);
        assertThat(savedEvent.getCategory().getMain()).isEqualTo(MainCategory.MUSIC);
    }
}
