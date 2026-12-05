package es.uclm.esi.iso2.common.notifications.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.notifications.domain.Notification;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;

/**
 * Public contract of the notifications component C8 (UC02). The patient reads their own notifications through it. The
 * timer that sends the notifications does not use this contract; it runs inside C8 (D89, D93).
 */
public interface INotificationService {
    /**
     * Gives every notification of the patient linked to the requester, with every status, newest first. Needs the
     * permission {@code USE_PATIENT_PORTAL}.
     *
     * @param requester the user who asks
     * @return the notifications of the linked patient, newest first; empty if there are none
     * @throws AccessDeniedException if the requester has no {@code USE_PATIENT_PORTAL} permission
     * @throws ValidationException if no patient record is linked to the requester
     */
    List<Notification> getMyNotifications(String requester) throws AccessDeniedException, ValidationException;
}
