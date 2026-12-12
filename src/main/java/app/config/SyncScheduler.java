package app.config;

import app.exceptions.ConflictException;
import app.service.EventService;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Starts the event sync once a day at a fixed time, Copenhagen time.
 * Replaces the GitHub Actions schedule, which can be delayed by hours.
 */
@Slf4j
public class SyncScheduler {
    private static final ZoneId COPENHAGEN = ZoneId.of("Europe/Copenhagen");

    private final EventService eventService;
    private final LocalTime runAt;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "sync-scheduler");
        thread.setDaemon(true);   // doesn't keep the JVM alive on shutdown
        return thread;
    });

    public SyncScheduler(EventService eventService, LocalTime runAt) {
        this.eventService = eventService;
        this.runAt = runAt;
    }

    public void start() {
        scheduleNext();
    }

    public void stop() {
        scheduler.shutdownNow();
    }

    private void scheduleNext() {
        ZonedDateTime next = nextRun(ZonedDateTime.now(COPENHAGEN));
        long delayMs = Duration.between(ZonedDateTime.now(COPENHAGEN), next).toMillis();
        log.info("Next scheduled event sync: {}", next);
        scheduler.schedule(this::runAndScheduleNext, delayMs, TimeUnit.MILLISECONDS);
    }

    private void runAndScheduleNext() {
        try {
            eventService.syncEvents();   // starts the async sync and returns immediately
            log.info("Scheduled event sync started");
        } catch (ConflictException e) {
            log.warn("Scheduled sync skipped: a sync is already running");
        } catch (Exception e) {
            log.error("Scheduled sync could not start", e);
        } finally {
            scheduleNext();   // always plan tomorrow's run, even if today's failed
        }
    }

    // Today at runAt if that hasn't passed yet, otherwise tomorrow
    ZonedDateTime nextRun(ZonedDateTime now) {
        ZonedDateTime next = now.with(runAt);
        return next.isAfter(now) ? next : next.plusDays(1);
    }
}