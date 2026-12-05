package es.uclm.esi.iso2.common.notifications.domain;

/**
 * Kind of notification sent to a patient (UC02). A reminder is about an appointment; a report notice says that a
 * validated report is ready in the patient portal.
 */
public enum NotificationType {
    /** Reminder of an appointment starting in the next 24 hours. */
    REMINDER,
    /** Notice that a validated diagnostic report is available. */
    REPORT_AVAILABLE
}
