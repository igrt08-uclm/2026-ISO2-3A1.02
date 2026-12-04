package es.uclm.esi.iso2.common.reports.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.reports.domain.PerformedProcedureSummary;
import es.uclm.esi.iso2.common.reports.domain.ValidatedProcedureReport;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;
import java.util.Optional;

/**
 * Reads of C7 for the patient portal (UC03, D70): the procedures performed on the patient linked to the requester, their
 * validated reports and their imaging studies. The operations only read. Each one requires the role {@code PATIENT}
 * and the permission {@code USE_PATIENT_PORTAL}, resolves the patient linked to the requester and registers a denied
 * attempt in the audit log.
 */
public interface IPatientProcedureReadService {
    /**
     * Lists the procedures performed on the linked patient, newest first.
     *
     * @param requester the user of the patient portal
     * @return the performed procedures; empty if there are none
     * @throws AccessDeniedException if the requester is not a patient or cannot use the portal
     * @throws ValidationException if the requester is missing or no patient is linked to the account
     */
    List<PerformedProcedureSummary> listPerformedProcedures(String requester)
            throws AccessDeniedException, ValidationException;

    /**
     * Gives the validated report of an own performed procedure with its addenda.
     *
     * @param requester the user of the patient portal
     * @param executionId the id of the execution
     * @return the report, or empty if the execution is the patient's and performed but has no validated report yet
     * @throws AccessDeniedException if the requester is not a patient or cannot use the portal
     * @throws ValidationException if the execution is missing, belongs to another patient or was not performed
     *     (the same message for all three, so that nothing is revealed), or no patient is linked to the account
     */
    Optional<ValidatedProcedureReport> readValidatedReport(String requester, String executionId)
            throws AccessDeniedException, ValidationException;

    /**
     * Gives the imaging study of an own performed procedure with a validated report. It repeats the checks of
     * {@link #readValidatedReport}.
     *
     * @param requester the user of the patient portal
     * @param executionId the id of the execution
     * @return the study, or empty if the execution has no validated report or RIS/PACS cannot give it
     * @throws AccessDeniedException if the requester is not a patient or cannot use the portal
     * @throws ValidationException if the execution is unavailable for the patient (see {@link #readValidatedReport})
     */
    Optional<ImagingStudy> readProcedureStudy(String requester, String executionId)
            throws AccessDeniedException, ValidationException;
}
