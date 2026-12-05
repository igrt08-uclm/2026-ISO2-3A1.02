package es.uclm.esi.iso2.common.notifications.domain;

/**
 * Channel used to send a notification (UC02). E-mail is tried first; SMS is used when the patient has no e-mail.
 */
public enum NotificationChannel {
    /** Sent to the e-mail address of the patient. */
    EMAIL,
    /** Sent to the phone number of the patient. */
    SMS
}
