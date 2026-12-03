package es.uclm.esi.iso2.common.portal.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;
import java.util.Optional;

/**
 * Lets a patient consult their follow-up examinations and the clinical guidelines of their test types (UC05, C6 1.3.0).
 * Both operations need the {@code PATIENT} role and {@code USE_PATIENT_PORTAL}; the patient is always the one linked to
 * the requester (D48) and the client never sends a patient id. The consultations and the denied attempts are registered
 * in the audit log (UC19).
 */
public interface IPatientFollowUpService {
    /**
     * Returns the follow-up orders of the patient linked to the requester with their open needs, in the order of C4
     * (UC05).
     *
     * @param requester username of the patient
     * @return follow-up orders of the patient with their open scheduling needs, in the order of C4
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if the account is not linked to a patient
     */
    List<PatientFollowUpView> getMyFollowUps(String requester) throws AccessDeniedException, ValidationException;

    /**
     * Returns the general clinical guideline of a test type, or an empty optional if it has none (UC05, D74).
     *
     * @param requester username of the patient
     * @param testTypeId identifier of the test type
     * @return general clinical guideline of the test type, or empty if it has none
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if {@code testTypeId} is blank or there is no test type with that id
     */
    Optional<String> getClinicalGuidelines(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException;
}
