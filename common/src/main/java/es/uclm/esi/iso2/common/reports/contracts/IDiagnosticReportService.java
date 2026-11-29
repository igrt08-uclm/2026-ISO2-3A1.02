package es.uclm.esi.iso2.common.reports.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ReportWorkspaceView;
import es.uclm.esi.iso2.common.reports.domain.ReportableExecutionView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;

/**
 * Writes, validates and completes the diagnostic reports (UC09, C7). Every operation needs the permission
 * {@code WRITE_REPORTS}.
 */
public interface IDiagnosticReportService {
    /**
     * Returns the performed procedures of the physician, with their reports.
     *
     * @param requester the username of the physician
     * @return the executions, newest first; empty if there are none
     * @throws AccessDeniedException if the requester does not have {@code WRITE_REPORTS}
     */
    List<ReportableExecutionView> getMyReportableExecutions(String requester) throws AccessDeniedException;

    /**
     * Opens the report of an execution, to write it (physician of the execution) or to review the draft of another
     * physician.
     *
     * @param requester the username of the physician
     * @param executionId the execution
     * @return the execution, its study, its report and its addenda
     * @throws AccessDeniedException if the requester does not have {@code WRITE_REPORTS}
     * @throws ValidationException if the execution does not exist, was not performed or the requester cannot open it
     */
    ReportWorkspaceView openReport(String requester, String executionId)
            throws AccessDeniedException, ValidationException;

    /**
     * Creates or updates the draft of the report of an execution.
     *
     * @param requester the username of the physician of the execution
     * @param executionId the execution
     * @param findings the findings
     * @param impression the impression
     * @param imageReferences the images to link; may be empty or {@code null}
     * @return the stored draft
     * @throws AccessDeniedException if the requester does not have {@code WRITE_REPORTS}
     * @throws ValidationException if the draft cannot be written or its data is not valid; nothing is stored
     */
    DiagnosticReport saveDraft(String requester, String executionId, String findings, String impression,
            List<String> imageReferences) throws AccessDeniedException, ValidationException;

    /**
     * Returns the drafts that the requester can validate: those written by other physicians.
     *
     * @param requester the username of the reviewer
     * @return the drafts, oldest first; empty if there are none
     * @throws AccessDeniedException if the requester does not have {@code WRITE_REPORTS}
     */
    List<ReportableExecutionView> getReportsToValidate(String requester) throws AccessDeniedException;

    /**
     * Validates the draft of another physician, as a second opinion (D65).
     *
     * @param requester the username of the reviewer
     * @param reportId the report
     * @return the validated report
     * @throws AccessDeniedException if the requester does not have {@code WRITE_REPORTS}
     * @throws ValidationException if the report does not exist, is already validated or was written by the requester
     */
    DiagnosticReport validateReport(String requester, String reportId)
            throws AccessDeniedException, ValidationException;

    /**
     * Adds an addendum to a validated report; the report does not change.
     *
     * @param requester the username of the physician of the execution
     * @param reportId the report
     * @param text the text of the addendum
     * @return the stored addendum
     * @throws AccessDeniedException if the requester does not have {@code WRITE_REPORTS}
     * @throws ValidationException if the report cannot receive an addendum from the requester or the text is not valid
     */
    Addendum addAddendum(String requester, String reportId, String text)
            throws AccessDeniedException, ValidationException;
}
