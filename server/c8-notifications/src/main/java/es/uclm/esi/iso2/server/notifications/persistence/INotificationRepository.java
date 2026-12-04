package es.uclm.esi.iso2.server.notifications.persistence;

import es.uclm.esi.iso2.common.notifications.domain.Notification;
import java.util.List;

/** Storage of the notifications of UC02. Each implementation keeps the notifications in its own way (D-030). */
public interface INotificationRepository {
    /**
     * Gives the next free id for a new notification.
     *
     * @return the new id, for example {@code NOT-0001}
     */
    String nextNotificationId();

    /**
     * Gives a notification by its id.
     *
     * @param notificationId the id to look for
     * @return the notification, or {@code null} if there is none
     */
    Notification findById(String notificationId);

    /**
     * Gives the reminder of an appointment.
     *
     * @param appointmentId the id of the appointment
     * @return the reminder, or {@code null} if there is none
     */
    Notification findReminderOf(String appointmentId);

    /**
     * Gives the report notice of a report.
     *
     * @param reportId the id of the report
     * @return the report notice, or {@code null} if there is none
     */
    Notification findReportNoticeOf(String reportId);

    /**
     * Gives every notification of a patient, with every status.
     *
     * @param patientId the id of the patient
     * @return the notifications of the patient; empty if there are none
     */
    List<Notification> findByPatient(String patientId);

    /**
     * Gives every notification.
     *
     * @return all the notifications; empty if there are none
     */
    List<Notification> findAll();

    /**
     * Saves a new notification, or updates a notification that already has the same id.
     *
     * @param notification the notification to save
     */
    void save(Notification notification);
}
