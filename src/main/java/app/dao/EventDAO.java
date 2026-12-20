package app.dao;

import app.entities.Advert;
import app.entities.Event;
import app.enums.AddPlacement;
import app.enums.EventCategory;
import app.enums.MainCategory;
import app.enums.SourceProvider;
import app.exceptions.DatabaseException;
import app.exceptions.DatabaseIdException;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class EventDAO extends GenericDAO<Event> {

    public EventDAO(EntityManagerFactory emf) {
        super(emf, Event.class, Event.class.getSimpleName());
    }

    public List<Event> readAllBySource(SourceProvider provider) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("SELECT e FROM Event e WHERE e.sourceProvider = :provider", Event.class)
                    .setParameter("provider", provider)
                    .getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Reading " + provider + " events failed", e);
        }
    }

    public List<Event> searchAndFilterEvent(String search, EventCategory category, MainCategory mainCategory, LocalDate startDate, String postalCode, int page, int pageSize, String city, LocalDate endDate) {
        try (EntityManager em = emf.createEntityManager()) {
            if (!readDistinctCategoriesInDb().contains(category)) {
                category = null;
            }
            StringBuilder jpql = new StringBuilder("SELECT e FROM Event e LEFT JOIN e.location l WHERE 1=1");
            jpql.append(searchFilter(search, category, mainCategory, startDate, postalCode, city, endDate));
            jpql.append(" ORDER BY e.startDate ASC, e.startTime ASC, e.eventId ASC");

            TypedQuery<Event> query = em.createQuery(jpql.toString(), Event.class);
            setFilters(query, search, category, mainCategory, startDate, postalCode, city, endDate);
            query.setFirstResult((page - 1) * pageSize);
            query.setMaxResults(pageSize);
            return query.getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Search & filter failed", e);
        }
    }


    public long countBySearchAndFilter(String search, EventCategory category, MainCategory mainCategory, LocalDate startDate, String postalCode, String city, LocalDate endDate) {
        try (EntityManager em = emf.createEntityManager()) {
            if (!readDistinctCategoriesInDb().contains(category)) {
                category = null;
            }
            StringBuilder jpql = new StringBuilder(
                    "SELECT COUNT(DISTINCT e) FROM Event e LEFT JOIN e.location l WHERE 1=1");
            jpql.append(searchFilter(search, category, mainCategory, startDate, postalCode, city, endDate));
            TypedQuery<Long> query = em.createQuery(jpql.toString(), Long.class);
            setFilters(query, search, category, mainCategory, startDate, postalCode, city, endDate);
            return query.getSingleResult();
        } catch (PersistenceException e) {
            throw new DatabaseException("Counting events failed", e);
        }
    }

    public List<Event> readEventsByUserId(int userId, int page, int pageSize) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("""
                SELECT e FROM Event e LEFT JOIN e.organizer o LEFT JOIN e.admin a
                WHERE o.userId = :userId OR a.userId = :userId
                ORDER BY e.startDate ASC, e.eventId ASC
                """, Event.class)
                    .setParameter("userId", userId)
                    .setFirstResult((page - 1) * pageSize)
                    .setMaxResults(pageSize)
                    .getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Reading events for user " + userId + " failed", e);
        }
    }

    public long countEventsByUserId(int userId) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("""
                SELECT COUNT(DISTINCT e) FROM Event e LEFT JOIN e.organizer o LEFT JOIN e.admin a
                WHERE o.userId = :userId OR a.userId = :userId
                """, Long.class)
                    .setParameter("userId", userId)
                    .getSingleResult();
        } catch (PersistenceException e) {
            throw new DatabaseException("Counting events for user " + userId + " failed", e);
        }
    }

    public List<EventCategory> readDistinctCategoriesInDb() {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("SELECT DISTINCT e.category FROM Event e WHERE e.category IS NOT NULL",
                            EventCategory.class)
                    .getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Failed to read active categories", e);
        }
    }

    public List<EventCategory> readDistinctCategoriesIn(List<EventCategory> categories) {
        if (categories == null || categories.isEmpty()) return List.of();
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("SELECT DISTINCT e.category FROM Event e WHERE e.category IN :categories",
                            EventCategory.class)
                    .setParameter("categories", categories)
                    .getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Failed to read categories", e);
        }
    }

    private String searchFilter(String search, EventCategory category, MainCategory mainCategory, LocalDate startDate, String postalCode, String city, LocalDate endDate) {
        StringBuilder jpql = new StringBuilder();
        if (category != null) jpql.append(" AND e.category = :category");
        if (mainCategory != null) jpql.append(" AND e.category IN :mainCategories");
        if (startDate != null) jpql.append(" AND e.startDate >= :startDate");
        if (endDate != null) jpql.append(" AND e.startDate <= :endDate");
        if (postalCode != null && !postalCode.isBlank()) jpql.append(" AND l.postalCode = :postalCode");
        if (city != null && !city.isBlank()) jpql.append(" AND LOWER(l.city) = :city");
        if (search != null && !search.isBlank()) jpql.append(" AND (LOWER(e.title) LIKE :search"
                + " OR LOWER(e.description) LIKE :search"
                + " OR LOWER(l.address) LIKE :search"
                + " OR LOWER(l.city) LIKE :search"
                + " OR l.postalCode LIKE :search)"
                + " OR e.category IN :searchCategories)");
        return jpql.toString();
    }

    private void setFilters(Query query, String search, EventCategory category, MainCategory mainCategory, LocalDate startDate, String postalCode, String city, LocalDate endDate) {
        if (category != null) query.setParameter("category", category);
        if (mainCategory != null) query.setParameter("mainCategories", EventCategory.ofMain(mainCategory));
        if (startDate != null) query.setParameter("startDate", startDate);
        if (endDate != null) query.setParameter("endDate", endDate);
        if (postalCode != null && !postalCode.isBlank()) query.setParameter("postalCode", postalCode.trim());
        if (search != null && !search.isBlank()) query.setParameter("search", "%" + search.trim().toLowerCase() + "%");
        if (search != null && !search.isBlank()) {
            String text = search.trim().toLowerCase();
            query.setParameter("search", "%" + text + "%");
            query.setParameter("searchCategories", categoriesMatching(text));
        }
        if (city != null && !city.isBlank()) query.setParameter("city", city.trim().toLowerCase());
    }

    public List<Event> readHighlightedEvents(LocalDate today) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("""
                SELECT DISTINCT e FROM Advert a JOIN a.event e
                WHERE a.addPlacement = :placement
                  AND a.startDate <= :today AND a.endDate >= :today
                  AND e.startDate >= :today
                ORDER BY e.startDate ASC, e.startTime ASC
                """, Event.class)
                    .setParameter("placement", AddPlacement.FRONTPAGE_HIGHLIGHT)
                    .setParameter("today", today)
                    .getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Finding highlighted events failed", e);
        }
    }

    public List<Event> readEventsBetween(LocalDate from, LocalDate to) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("""
                SELECT e FROM Event e LEFT JOIN FETCH e.location
                WHERE e.startDate BETWEEN :from AND :to
                """, Event.class)
                    .setParameter("from", from)
                    .setParameter("to", to)
                    .getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Finding events between " + from + " and " + to + " failed", e);
        }
    }

    public List<String> readDistinctCities(LocalDate today) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.createQuery("""
                SELECT DISTINCT l.city FROM Event e JOIN e.location l
                WHERE l.city IS NOT NULL
                  AND e.startDate >= :today
                ORDER BY l.city
                """, String.class)
                    .setParameter("today", today)
                    .getResultList();
        } catch (PersistenceException e) {
            throw new DatabaseException("Failed to read event areas", e);
        }
    }
    @Override
    public void delete(Event entity) {
        if (entity == null || entity.getId() == null) {
            throw new DatabaseIdException("Event id is required for deleting");
        }
        try (EntityManager em = emf.createEntityManager()) {
            Event managed = em.find(Event.class, entity.getId());
            if (managed == null) {
                throw new DatabaseIdException("Event not found with id: " + entity.getId());
            }
            em.getTransaction().begin();
            try {
                for (Advert advert : new ArrayList<>(managed.getAdverts())) {
                    if (advert.getOrganizer() != null && advert.getOrganizer().getAdverts() != null) {
                        advert.getOrganizer().getAdverts().remove(advert);
                    }
                    if (advert.getAdmin() != null && advert.getAdmin().getAdverts() != null) {
                        advert.getAdmin().getAdverts().remove(advert);
                    }
                    em.remove(advert);
                }
                em.remove(managed);
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
                throw new DatabaseException("Delete Event failed", e);
            }
        }
    }

    private static List<EventCategory> categoriesMatching(String text) {
        List<EventCategory> matches = Arrays.stream(EventCategory.values())
                .filter(c -> c.getLabel().toLowerCase().contains(text))
                .toList();
        return matches.isEmpty() ? List.of(EventCategory.OTHERS) : matches;
    }
}
