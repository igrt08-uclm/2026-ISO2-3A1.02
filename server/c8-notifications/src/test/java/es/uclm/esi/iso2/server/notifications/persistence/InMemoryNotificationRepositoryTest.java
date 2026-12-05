package es.uclm.esi.iso2.server.notifications.persistence;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.notifications.domain.Notification;
import es.uclm.esi.iso2.common.notifications.domain.NotificationChannel;
import es.uclm.esi.iso2.common.notifications.domain.NotificationStatus;
import es.uclm.esi.iso2.common.notifications.domain.NotificationType;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link InMemoryNotificationRepository}, written from {@code UC02-server-test-design.md} (TC02S-53 to TC02S-58). */
class InMemoryNotificationRepositoryTest {
    private static final LocalDateTime DATE = LocalDateTime.of(2026, 11, 10, 10, 0);
    private final InMemoryNotificationRepository repository = new InMemoryNotificationRepository();

    private static Notification reminder(String id, String patient, String appointment) {
        return new Notification(id, patient, NotificationType.REMINDER, appointment, null, "text",
                NotificationChannel.EMAIL, DATE, NotificationStatus.SENT);
    }

    private static Notification notice(String id, String patient, String report) {
        return new Notification(id, patient, NotificationType.REPORT_AVAILABLE, null, report, "text",
                NotificationChannel.SMS, DATE, NotificationStatus.SENT);
    }

    @Test
    @DisplayName("TC02S-53 a saved notification is found by id; an unknown id gives null")
    void findsById() {
        Notification saved = reminder("NOT-0001", "P1", "A1");
        repository.save(saved);
        assertAll(
                () -> assertSame(saved, repository.findById("NOT-0001")),
                () -> assertNull(repository.findById("NOT-9999")));
    }

    @Test
    @DisplayName("TC02S-54 the reminder of an appointment is found; an unknown appointment gives null")
    void findsReminder() {
        Notification saved = reminder("NOT-0001", "P1", "A1");
        repository.save(saved);
        repository.save(notice("NOT-0002", "P1", "RP1"));
        assertAll(
                () -> assertSame(saved, repository.findReminderOf("A1")),
                () -> assertNull(repository.findReminderOf("A9")));
    }

    @Test
    @DisplayName("TC02S-55 the notice of a report is found; an unknown report gives null")
    void findsReportNotice() {
        Notification saved = notice("NOT-0002", "P1", "RP1");
        repository.save(reminder("NOT-0001", "P1", "A1"));
        repository.save(saved);
        assertAll(
                () -> assertSame(saved, repository.findReportNoticeOf("RP1")),
                () -> assertNull(repository.findReportNoticeOf("RP9")));
    }

    @Test
    @DisplayName("TC02S-56 the notifications of a patient are found; another patient gives an empty list")
    void findsByPatient() {
        repository.save(reminder("NOT-0001", "P1", "A1"));
        repository.save(notice("NOT-0002", "P1", "RP1"));
        repository.save(reminder("NOT-0003", "P2", "A2"));
        assertAll(
                () -> assertEquals(2, repository.findByPatient("P1").size()),
                () -> assertTrue(repository.findByPatient("P9").isEmpty()));
    }

    @Test
    @DisplayName("TC02S-57 saving the same id twice keeps one entry")
    void saveUpdatesInPlace() {
        repository.save(reminder("NOT-0001", "P1", "A1"));
        repository.save(notice("NOT-0002", "P1", "RP1"));
        Notification again = reminder("NOT-0001", "P1", "A1");
        again.setStatus(NotificationStatus.FAILED);
        repository.save(again);
        assertAll(
                () -> assertEquals(2, repository.findAll().size()),
                () -> assertEquals(NotificationStatus.FAILED, repository.findById("NOT-0001").getStatus()));
    }

    @Test
    @DisplayName("TC02S-58 the ids follow the counter")
    void generatesIds() {
        assertAll(
                () -> assertEquals("NOT-0001", repository.nextNotificationId()),
                () -> assertEquals("NOT-0002", repository.nextNotificationId()),
                () -> assertEquals("NOT-0003", repository.nextNotificationId()));
    }
}
