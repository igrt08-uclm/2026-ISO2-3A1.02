package es.uclm.esi.iso2.common.configuration.contracts;

import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.Optional;

/**
 * Reads the imaging study of a procedure whose report is already validated, for the patient portal (UC03, D70). It is
 * a server-side contract: only the C7 patient read service calls it, after checking the requester, the ownership of
 * the execution and the validated report. It never changes anything.
 */
public interface IValidatedReportImagingReader {
    /**
     * Gives the imaging study, if RIS/PACS can give it. The read is registered in the audit log (UC03).
     *
     * @param requester the user on whose behalf the study is read; it is used for the audit log
     * @param studyId the id of the study
     * @return the study, or empty if RIS/PACS is not available or did not give it
     * @throws ValidationException if the study id is missing
     */
    Optional<ImagingStudy> readStudyForValidatedReport(String requester, String studyId) throws ValidationException;
}
