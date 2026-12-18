package app.service;

import app.config.AppConstants;
import app.dao.EventDAO;
import app.dao.UserDAO;
import app.dto.billetto.BillettoDTO;
import app.dto.event.EventDTORequest;
import app.dto.event.EventDTOResponse;
import app.dto.event.MainCategoryDTO;
import app.dto.event.PageDTO;
import app.dto.ticketMaster.TicketMasterDTO;
import app.dto.user.UserDTOResponse;
import app.entities.Address;
import app.entities.Event;
import app.entities.users.Admin;
import app.entities.users.Organizer;
import app.entities.users.User;
import app.enums.EventCategory;
import app.enums.MainCategory;
import app.enums.SourceProvider;
import app.enums.UserRole;
import app.exceptions.ConflictException;
import app.exceptions.DatabaseIdException;
import app.exceptions.SecurityValidationException;
import app.mapper.BillettoConverter;
import app.mapper.EventConverter;
import app.mapper.TicketMasterConverter;
import app.utils.APIReader;
import app.utils.DefaultDescription;
import app.utils.GeoUtil;
import io.javalin.http.HttpStatus;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

@Slf4j
public class EventService {
    private static final int HIGHLIGHT_COUNT = 9;
    private static final int HIGHLIGHT_DAYS = 14;
    private static final int MAX_AI_DESCRIPTIONS_PER_SYNC = 15;

    private final EventDAO eventDAO;
    private final UserDAO userDAO;
    private final AddressService addressService;
    private final APIReader apiReader;
    private final TicketMasterConverter ticketMasterConverter;
    private final BillettoConverter billettoConverter;
    private final EventConverter eventConverter;
    private final AtomicBoolean syncRunning = new AtomicBoolean(false);
    private int aiDescriptionCounter;

    public EventService(EventDAO eventDAO, AddressService addressService, UserDAO userDAO) {
        this.eventDAO = eventDAO;
        this.addressService = addressService;
        this.userDAO = userDAO;
        this.apiReader = new APIReader();
        this.ticketMasterConverter = new TicketMasterConverter();
        this.billettoConverter = new BillettoConverter();
        this.eventConverter = new EventConverter();
    }

    // ===================== CRUD ======================

    public EventDTOResponse create(EventDTORequest input, int userId) {
        User user = userDAO.readById(userId);
        Address address = addressService.createOrFindAddress(input.postalCode(), input.city(), input.address());
        GeoUtil.Coordinates coordinates = GeoUtil.findCoordinates(address);

        Event event = Event.builder()
                .title(input.title())
                .description(input.description())
                .price(input.price())
                .free(input.free())
                .location(address)
                .longitude(coordinates != null ? coordinates.longitude() : null)
                .latitude(coordinates != null ? coordinates.latitude() : null)
                .startTime(input.startTime())
                .startDate(input.startDate())
                .url(input.url())
                .imageUrl(resolveImageUrl(input))
                .category(input.category())
                .build();

        if (user instanceof Organizer organizer) {
            event.setOrganizer(organizer);
            event.setSourceProvider(SourceProvider.ORGANIZER);
        } else if (user instanceof Admin admin) {
            event.setAdmin(admin);
            event.setSourceProvider(SourceProvider.ADMIN);
        }

        Event createdEvent = eventDAO.create(event);
        return eventConverter.convertEntityToDTO(createdEvent);
    }

    public EventDTOResponse updateById(int id, EventDTORequest input, UserDTOResponse currentUser) {
        Event event = eventDAO.readById(id);
        requireOwnerOrAdmin(event, currentUser);

        Address address = addressService.createOrFindAddress(input.postalCode(), input.city(), input.address());
        GeoUtil.Coordinates coordinates = GeoUtil.findCoordinates(address);

        event.setTitle(input.title());
        event.setDescription(input.description());
        event.setPrice(input.price());
        event.setFree(input.free());
        event.setLocation(address);
        event.setLongitude(coordinates != null ? coordinates.longitude() : null);
        event.setLatitude(coordinates != null ? coordinates.latitude() : null);
        event.setStartTime(input.startTime());
        event.setStartDate(input.startDate());
        event.setUrl(input.url());
        event.setImageUrl(resolveImageUrl(input));
        event.setCategory(input.category());

        Event updatedEvent = eventDAO.update(event);
        return eventConverter.convertEntityToDTO(updatedEvent);
    }

    public EventDTOResponse getById(int id) {
        return eventConverter.convertEntityToDTO(eventDAO.readById(id));
    }

    public PageDTO<EventDTOResponse> getByUserId(int userId, int page, int pageSize) {
        if (page < 1) page = 1;
        if (pageSize < 1 || pageSize > 100) pageSize = 20;

        List<EventDTOResponse> content = eventConverter.convertEntityListToDTOList(
                eventDAO.readEventsByUserId(userId, page, pageSize));
        long total = eventDAO.countEventsByUserId(userId);

        return PageDTO.of(content, page, pageSize, total);
    }

    public List<EventDTOResponse> getAll() {
        List<Event> events = eventDAO.readAll();
        return events == null ? List.of() : eventConverter.convertEntityListToDTOList(events);
    }

    public PageDTO<EventDTOResponse> getAllEventsBySearchAndFilter(String search, EventCategory category, MainCategory mainCategory,
                                                                   LocalDate startDate, String postalCode, int page, int pageSize,
                                                                   String city, LocalDate endDate) {
        if (page < 1) page = 1;
        if (pageSize < 1 || pageSize > 100) pageSize = 20;

        List<Event> events = eventDAO.searchAndFilterEvent(search, category, mainCategory, startDate, postalCode, page, pageSize, city, endDate);
        List<EventDTOResponse> content = events == null ? List.of() : eventConverter.convertEntityListToDTOList(events);

        long total = eventDAO.countBySearchAndFilter(search, category, mainCategory, startDate, postalCode, city, endDate);

        return PageDTO.of(content, page, pageSize, total);
    }

    public List<EventCategory> getAllActiveEventCategories() {
        return eventDAO.readDistinctCategoriesInDb();
    }

    public List<String> getAllActiveAreas() {
        return eventDAO.readDistinctCities(LocalDate.now());
    }

    public List<MainCategoryDTO> getAllMainCategories() {
        return Arrays.stream(MainCategory.values())
                .map(MainCategoryDTO::from)
                .toList();
    }

    public List<EventCategory> getActiveCategoriesByMain(MainCategory main) {
        return eventDAO.readDistinctCategoriesIn(EventCategory.ofMain(main)).stream()
                .sorted()
                .toList();
    }

    public List<EventCategory> getAllCategoriesByMain(MainCategory main) {
        return EventCategory.ofMain(main);
    }

    public void deleteById(int id, UserDTOResponse currentUser) {
        Event event = eventDAO.readById(id);
        requireOwnerOrAdmin(event, currentUser);
        eventDAO.delete(event);
    }

    public PageDTO<EventDTOResponse> getByOrganizerId(int organizerId, int page, int pageSize) {
        User user = userDAO.readById(organizerId);   // 404 if the id doesn't exist
        if (!(user instanceof Organizer)) {
            throw new DatabaseIdException("Organizer with id " + organizerId + " not found");
        }
        return getByUserId(organizerId, page, pageSize);
    }

    // ===================== HIGHLIGHTS =====================

    public List<EventDTOResponse> getHighlights() {
        LocalDate today = LocalDate.now();

        // 1. Paid highlights first
        List<Event> highlights = new ArrayList<>(eventDAO.readHighlightedEvents(today));
        if (highlights.size() >= HIGHLIGHT_COUNT) {
            return eventConverter.convertEntityListToDTOList(highlights.subList(0, HIGHLIGHT_COUNT));
        }

        // 2. Fill up with random events from the next 14 days, same selection all week
        Set<Integer> usedIds = highlights.stream()
                .map(Event::getEventId)
                .collect(Collectors.toSet());
        long weekSeed = weekSeed(today);

        List<Event> fill = eventDAO.readEventsBetween(today, today.plusDays(HIGHLIGHT_DAYS)).stream()
                .filter(e -> !usedIds.contains(e.getEventId()))
                .sorted(Comparator.comparingLong(e -> weeklyRank(e.getEventId(), weekSeed)))
                .limit(HIGHLIGHT_COUNT - highlights.size())
                .toList();

        highlights.addAll(fill);
        return eventConverter.convertEntityListToDTOList(highlights);
    }

    // Same value for the whole ISO week, e.g. 2026-W48 -> 202648
    private static long weekSeed(LocalDate date) {
        return date.get(IsoFields.WEEK_BASED_YEAR) * 100L
                + date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    // A random number that is fixed for this event in this week
    private static long weeklyRank(int eventId, long weekSeed) {
        return new SplittableRandom(weekSeed * 1_000_003L + eventId).nextLong();
    }

    // ===================== SYNC =====================

    public void syncEvents() {
        if (!syncRunning.compareAndSet(false, true)) {
            throw new ConflictException("Sync is already running");
        }
        CompletableFuture.runAsync(() -> {
            try (ExecutorService executorService = Executors.newFixedThreadPool(2)) {
                Future<List<Event>> tmFuture = executorService.submit(this::fetchTmEvents);
                Future<List<Event>> billettoFuture = executorService.submit(this::fetchBillettoEvents);

                aiDescriptionCounter = 0;

                saveSource(tmFuture, SourceProvider.API_TICKETMASTER);
                saveSource(billettoFuture, SourceProvider.API_BILLETTO);

                runDeleteExpiredEventsSync();
                log.info("Background sync completed successfully.");
            } catch (Exception e) {
                log.error("Error during background sync", e);
            } finally {
                syncRunning.set(false);
            }
        });
    }

    private List<Event> fetchTmEvents() {
        List<Event> events = new ArrayList<>();
        for (TicketMasterDTO dto : apiReader.getApiAsTmDTO()) {
            if (dto != null && dto.embedded() != null && dto.embedded().events() != null) {
                events.addAll(ticketMasterConverter.ticketMasterDtoToEvent(dto));
            }
        }
        return events;
    }

    private List<Event> fetchBillettoEvents() {
        List<Event> events = new ArrayList<>();
        for (BillettoDTO dto : apiReader.getApiAsBillettoDTO()) {
            events.addAll(billettoConverter.billettoDtoToEvents(dto));
        }
        return events;
    }

    private void saveSource(Future<List<Event>> future, SourceProvider provider) {
        try {
            saveApiEventsToDB(future.get(), provider);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("{} sync was interrupted", provider, e);
        } catch (ExecutionException e) {
            log.error("Fetching {} events failed", provider, e.getCause());
        }
    }

    private void saveApiEventsToDB(List<Event> events, SourceProvider provider) {
        Map<String, Event> existingEvents = eventDAO.readAllBySource(provider).stream()
                .filter(e -> e.getApiEventId() != null)
                .collect(Collectors.toMap(Event::getApiEventId, e -> e, (a, b) -> a));

        int created = 0;
        int updated = 0;
        int failed = 0;

        for (Event event : events) {
            try {
                Address a = event.getLocation();
                if (a != null) {
                    event.setLocation(addressService.createOrFindAddress(a.getPostalCode(), a.getCity(), a.getAddress()));
                }

                Event existing = existingEvents.get(event.getApiEventId());
                if (existing == null) {
                    event.setDescription(checkForDescription(event));
                    eventDAO.create(event);
                    existingEvents.put(event.getApiEventId(), event);   // avoid duplicates within one sync
                    created++;
                } else {
                    copyApiFields(event, existing);
                    existing.setDescription(checkForDescription(existing));
                    eventDAO.update(existing);
                    updated++;
                }
            } catch (Exception e) {
                failed++;
                Throwable root = e;
                while (root.getCause() != null) root = root.getCause();
                log.warn("Sync failed for {} event {}: {} (cause: {})",
                        provider, event.getApiEventId(), e.getMessage(), root.getMessage());
            }
        }
        log.info("{} sync done: {} created, {} updated, {} failed", provider, created, updated, failed);
    }

    private void runDeleteExpiredEventsSync() {
        LocalDate cutoff = LocalDate.now();
        for (Event event : eventDAO.readAll()) {
            if (event.getStartDate() != null && event.getStartDate().isBefore(cutoff)) {
                eventDAO.delete(event);
            }
        }
    }

    // ===================== HELPERS =====================

    private void requireOwnerOrAdmin(Event event, UserDTOResponse currentUser) {
        if (currentUser.userRole() == UserRole.ADMIN) return;

        boolean isOwner = event.getOrganizer() != null
                && Objects.equals(event.getOrganizer().getUserId(), currentUser.id());
        if (!isOwner) {
            throw new SecurityValidationException(HttpStatus.FORBIDDEN.getCode(), "You can only change your own events");
        }
    }

    private String resolveImageUrl(EventDTORequest input) {
        return input.useDefaultImage() ? AppConstants.DEFAULT_IMAGE_URL : input.primaryImageUrl();
    }

    private void copyApiFields(Event from, Event to) {
        to.setTitle(from.getTitle());
        to.setPrice(from.getPrice());
        to.setStartDate(from.getStartDate());
        to.setStartTime(from.getStartTime());
        to.setLocation(from.getLocation());
        to.setLatitude(from.getLatitude());
        to.setLongitude(from.getLongitude());
        to.setCategory(from.getCategory());
        to.setImageUrl(from.getImageUrl());
        to.setUrl(from.getUrl());
        if (from.getDescription() != null && !from.getDescription().isBlank()) {
            to.setDescription(from.getDescription());
        }
    }

    private String checkForDescription(Event event) {
        String description = event.getDescription();
        boolean needsDescription = description == null
                || description.isEmpty()
                || (description.contains("<!-- default-message -->") && !description.contains("(Description created with AI)"));

        if (!needsDescription) {
            return description;
        }
        if (aiDescriptionCounter >= MAX_AI_DESCRIPTIONS_PER_SYNC) {
            return DefaultDescription.generateDefaultDescription(event);
        }

        aiDescriptionCounter++;
        String aiDescription = apiReader.geminiDescriptionCreator(event);
        try {
            Thread.sleep(4000);   // stay under Gemini's rate limit
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return aiDescription;
    }
}