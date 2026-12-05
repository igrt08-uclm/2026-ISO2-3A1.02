package es.uclm.esi.iso2.common.notifications.domain;

/**
 * Result of the last delivery attempt of a notification (UC02).
 */
public enum NotificationStatus {
    /** The message was sent through the gateway. */
    SENT,
    /** The gateway failed; the notification is tried again in the next check. */
    FAILED,
    /** The patient has no e-mail and no phone, so nothing was sent. */
    NOT_DELIVERED
}
