package es.uclm.esi.iso2.common.portal.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureDetail;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureHistoryEntry;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;
import java.util.Optional;

/**
 * Lets a patient consult the history of their own completed diagnostic procedures and open one of them (UC03, C6 1.4.0).
 * Both operations need the {@code PATIENT} role and {@code USE_PATIENT_PORTAL}; the patient is always the one linked to
 * the requester and the client never sends a patient id. The consultations and the denied attempts are registered in
 * the audit log (UC19).
 */
public interface IPatientProcedureHistoryService {
    /**
     * Returns the completed procedures of the patient linked to the requester, newest first (UC03).
     *
     * @param requester username of the patient
     * @return the procedures performed on the patient, newest first; empty if there are none
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if the account is not linked to a patient
     */
    List<PatientProcedureHistoryEntry> getCompletedProcedureHistory(String requester)
            throws AccessDeniedException, ValidationException;

    /**
     * Returns the report of one completed procedure of the patient linked to the requester, or an empty optional if
     * its report is not validated yet (UC03).
     *
     * @param requester username of the patient
     * @param executionId identifier of the execution
     * @return the report, addenda and image references of the procedure, or empty if its report is not validated yet
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if {@code executionId} is blank, or the execution is missing, belongs to another
     *         patient or was not performed ("Procedure unavailable.")
     */
    Optional<PatientProcedureDetail> openProcedure(String requester, String executionId)
            throws AccessDeniedException, ValidationException;
}
