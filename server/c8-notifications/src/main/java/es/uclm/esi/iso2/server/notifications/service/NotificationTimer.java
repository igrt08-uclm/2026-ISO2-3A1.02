package es.uclm.esi.iso2.server.notifications.service;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Control class of C8: runs the check of notifications when the server starts and then every hour (D89). The client
 * {@code Main} starts it and stops it on exit. The interval can be shortened through the constructor, only for tests.
 */
public class NotificationTimer {
    private static final long DEFAULT_HOURS = 1;

    private final Runnable check;
    private final long interval;
    private final TimeUnit unit;
    private ScheduledExecutorService executor;

    /**
     * Creates a timer with the default interval of one hour.
     *
     * @param check what to run, normally {@code NotificationService::checkNotifications}
     */
    public NotificationTimer(Runnable check) {
        this(check, DEFAULT_HOURS, TimeUnit.HOURS);
    }

    /**
     * Creates a timer with a given interval.
     *
     * @param check what to run
     * @param interval time between two runs
     * @param unit unit of the interval
     */
    public NotificationTimer(Runnable check, long interval, TimeUnit unit) {
        this.check = check;
        this.interval = interval;
        this.unit = unit;
    }

    /** Returns the time between two runs. */
    public Duration getInterval() {
        return Duration.of(interval, unit.toChronoUnit());
    }

    /** Starts the timer: the first run is immediate. Starting it twice keeps a single schedule. */
    public synchronized void start() {
        if (executor != null) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "notification-timer");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(this::runSafely, 0, interval, unit);
    }

    /** Stops the timer. It does nothing if it was not started. */
    public synchronized void stop() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    /** A run that fails must not cancel the next ones. */
    private void runSafely() {
        try {
            check.run();
        } catch (RuntimeException e) {
            // the next run tries again
            return;
        }
    }
}
