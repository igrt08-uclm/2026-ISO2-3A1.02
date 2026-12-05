package es.uclm.esi.iso2.server.notifications.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link NotificationTimer}, written from {@code UC02-server-test-design.md} (TC02S-46 to TC02S-52). The timer
 * receives the check to run ({@code NotificationService::checkNotifications} in {@code Main}) and, optionally, the
 * interval. The tests use a few milliseconds and never wait for a real hour.
 */
class NotificationTimerTest {
    private static final long WAIT_SECONDS = 5;

    @Test
    @DisplayName("TC02S-46 the check runs once at the start, without waiting for the interval")
    void runsAtStart() throws InterruptedException {
        CountDownLatch ran = new CountDownLatch(1);
        NotificationTimer timer = new NotificationTimer(ran::countDown);
        timer.start();
        try {
            assertTrue(ran.await(WAIT_SECONDS, TimeUnit.SECONDS));
        } finally {
            timer.stop();
        }
    }

    @Test
    @DisplayName("TC02S-47 with a short interval the check runs again and again")
    void runsEveryInterval() throws InterruptedException {
        CountDownLatch ranThreeTimes = new CountDownLatch(3);
        NotificationTimer timer = new NotificationTimer(ranThreeTimes::countDown, 10, TimeUnit.MILLISECONDS);
        timer.start();
        try {
            assertTrue(ranThreeTimes.await(WAIT_SECONDS, TimeUnit.SECONDS));
        } finally {
            timer.stop();
        }
    }

    @Test
    @DisplayName("TC02S-48 the default interval is one hour")
    void defaultIntervalIsOneHour() {
        assertEquals(Duration.ofHours(1), new NotificationTimer(() -> { }).getInterval());
    }

    @Test
    @DisplayName("TC02S-49 after stop the check does not run any more")
    void stopsRunning() throws InterruptedException {
        AtomicInteger runs = new AtomicInteger();
        CountDownLatch ran = new CountDownLatch(1);
        NotificationTimer timer = new NotificationTimer(() -> {
            runs.incrementAndGet();
            ran.countDown();
        }, 10, TimeUnit.MILLISECONDS);
        timer.start();
        assertTrue(ran.await(WAIT_SECONDS, TimeUnit.SECONDS));
        timer.stop();
        int afterStop = runs.get();
        TimeUnit.MILLISECONDS.sleep(100);
        assertEquals(afterStop, runs.get());
    }

    @Test
    @DisplayName("TC02S-50 a check that throws does not stop the timer")
    void survivesAnException() throws InterruptedException {
        AtomicInteger runs = new AtomicInteger();
        CountDownLatch ranTwice = new CountDownLatch(2);
        NotificationTimer timer = new NotificationTimer(() -> {
            ranTwice.countDown();
            if (runs.incrementAndGet() == 1) {
                throw new IllegalStateException("first run fails");
            }
        }, 10, TimeUnit.MILLISECONDS);
        timer.start();
        try {
            assertTrue(ranTwice.await(WAIT_SECONDS, TimeUnit.SECONDS));
        } finally {
            timer.stop();
        }
    }

    @Test
    @DisplayName("TC02S-51 starting twice keeps a single schedule")
    void startingTwiceKeepsOneSchedule() throws InterruptedException {
        AtomicInteger runs = new AtomicInteger();
        NotificationTimer timer = new NotificationTimer(runs::incrementAndGet);
        timer.start();
        timer.start();
        TimeUnit.MILLISECONDS.sleep(200);
        timer.stop();
        assertEquals(1, runs.get());
    }

    @Test
    @DisplayName("TC02S-52 stopping a timer that never started does nothing")
    void stopWithoutStart() {
        assertDoesNotThrow(() -> new NotificationTimer(() -> { }).stop());
    }
}
