package es.uclm.esi.iso2.common.orders.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.orders.domain.OpenFollowUpSchedule;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;

/**
 * Reads the follow-up orders of the patient linked to the requester for the patient portal (UC05, C4 1.1.2). It is a
 * read-only contract: it never creates, changes or deletes an order or a scheduling need, and it never reads an
 * appointment. The patient is resolved from the authenticated requester; the client never sends a patient id.
 *
 * <p>The requester must be an active user with the {@code PATIENT} role and the permission
 * {@code USE_PATIENT_PORTAL}. A denied attempt is registered in the audit log as {@code ORDER_ACCESS_DENIED}. The
 * successful read is audited by C6 with {@code FOLLOW_UPS_ACCESSED}.</p>
 */
public interface IPatientFollowUpReadService {
    /**
     * Returns the follow-up orders of the patient linked to the requester, each with the scheduling needs that are
     * still open. A need is open when it is {@code PENDING} at any date or {@code BOOKED} with a due date today or
     * later; an overdue {@code BOOKED} need and a {@code CANCELLED} need are not open (D73). The order is returned
     * with an empty list when it has no open needs.
     *
     * @param requester the username of the patient who uses the portal
     * @return the follow-up orders in the order in which they were created; empty if the patient has none
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if the account is not linked to a patient
     */
    List<OpenFollowUpSchedule> getOpenFollowUpSchedules(String requester)
            throws AccessDeniedException, ValidationException;
}
