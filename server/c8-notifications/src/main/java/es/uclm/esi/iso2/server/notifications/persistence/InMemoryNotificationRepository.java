package es.uclm.esi.iso2.server.notifications.persistence;

import es.uclm.esi.iso2.common.notifications.domain.Notification;
import es.uclm.esi.iso2.common.notifications.domain.NotificationType;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Keeps the notifications in memory (D-030), so they are lost when the program closes. It uses a thread-safe map, because
 * the timer and the client read it from different threads. The ids come from a counter of this repository.
 */
public class InMemoryNotificationRepository implements INotificationRepository {
    private final Map<String, Notification> notifications = new ConcurrentHashMap<>();
    private final AtomicInteger counter = new AtomicInteger();

    @Override
    public String nextNotificationId() {
        return String.format("NOT-%04d", counter.incrementAndGet());
    }

    @Override
    public Notification findById(String notificationId) {
        return notifications.get(notificationId);
    }

    @Override
    public Notification findReminderOf(String appointmentId) {
        return notifications.values().stream()
                .filter(notification -> notification.getType() == NotificationType.REMINDER)
                .filter(notification -> Objects.equals(notification.getAppointmentId(), appointmentId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public Notification findReportNoticeOf(String reportId) {
        return notifications.values().stream()
                .filter(notification -> notification.getType() == NotificationType.REPORT_AVAILABLE)
                .filter(notification -> Objects.equals(notification.getReportId(), reportId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<Notification> findByPatient(String patientId) {
        return notifications.values().stream()
                .filter(notification -> Objects.equals(notification.getPatientId(), patientId))
                .toList();
    }

    @Override
    public List<Notification> findAll() {
        return List.copyOf(notifications.values());
    }

    @Override
    public void save(Notification notification) {
        notifications.put(notification.getNotificationId(), notification);
    }
}
