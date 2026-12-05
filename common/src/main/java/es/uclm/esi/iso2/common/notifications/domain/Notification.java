package es.uclm.esi.iso2.common.notifications.domain;

import java.time.LocalDateTime;

/**
 * A notification sent (or not sent) to a patient (UC02). There is at most one notification per appointment (reminder)
 * or per report (report notice). A failed attempt is updated in place, so it keeps its id.
 */
public class Notification {
    private final String notificationId;
    private final String patientId;
    private final NotificationType type;
    private final String appointmentId;
    private final String reportId;
    private final String text;
    private NotificationChannel channel;
    private final LocalDateTime date;
    private NotificationStatus status;

    /**
     * Creates a notification.
     *
     * @param notificationId the id of the notification
     * @param patientId the id of the patient
     * @param type the kind of notification
     * @param appointmentId the id of the appointment, for a reminder; {@code null} otherwise
     * @param reportId the id of the report, for a report notice; {@code null} otherwise
     * @param text the text sent to the patient
     * @param channel the channel used, or {@code null} if nothing was sent
     * @param date the moment of the last attempt
     * @param status the result of the last attempt
     */
    public Notification(String notificationId, String patientId, NotificationType type, String appointmentId,
            String reportId, String text, NotificationChannel channel, LocalDateTime date, NotificationStatus status) {
        this.notificationId = notificationId;
        this.patientId = patientId;
        this.type = type;
        this.appointmentId = appointmentId;
        this.reportId = reportId;
        this.text = text;
        this.channel = channel;
        this.date = date;
        this.status = status;
    }

    /** Returns the id of the notification. */
    public String getNotificationId() {
        return notificationId;
    }

    /** Returns the id of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the kind of notification. */
    public NotificationType getType() {
        return type;
    }

    /** Returns the id of the appointment, or {@code null} for a report notice. */
    public String getAppointmentId() {
        return appointmentId;
    }

    /** Returns the id of the report, or {@code null} for a reminder. */
    public String getReportId() {
        return reportId;
    }

    /** Returns the text sent to the patient. */
    public String getText() {
        return text;
    }

    /** Returns the channel used, or {@code null} if nothing was sent. */
    public NotificationChannel getChannel() {
        return channel;
    }

    /**
     * Sets the channel used by the last attempt.
     *
     * @param channel the channel, or {@code null} if nothing was sent
     */
    public void setChannel(NotificationChannel channel) {
        this.channel = channel;
    }

    /** Returns the moment of the last attempt. */
    public LocalDateTime getDate() {
        return date;
    }

    /** Returns the status of the last attempt. */
    public NotificationStatus getStatus() {
        return status;
    }

    /**
     * Sets the status of the last attempt.
     *
     * @param status the new status
     */
    public void setStatus(NotificationStatus status) {
        this.status = status;
    }
}
