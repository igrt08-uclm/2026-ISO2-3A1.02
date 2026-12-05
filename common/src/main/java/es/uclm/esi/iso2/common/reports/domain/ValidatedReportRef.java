package es.uclm.esi.iso2.common.reports.domain;

import java.time.LocalDateTime;

/**
 * Reference to a validated report, for the notices of UC02: which report, of which patient and when it was validated. It
 * never carries the content of the report. It is built when it is read and it is not stored.
 */
public class ValidatedReportRef {
    private final String reportId;
    private final String patientId;
    private final LocalDateTime validatedAt;

    /**
     * Creates the reference.
     *
     * @param reportId the id of the report
     * @param patientId the id of the patient of the report
     * @param validatedAt the moment the report was validated
     */
    public ValidatedReportRef(String reportId, String patientId, LocalDateTime validatedAt) {
        this.reportId = reportId;
        this.patientId = patientId;
        this.validatedAt = validatedAt;
    }

    /**
     * Returns the id of the report.
     *
     * @return the report id
     */
    public String getReportId() {
        return reportId;
    }

    /**
     * Returns the id of the patient.
     *
     * @return the patient id
     */
    public String getPatientId() {
        return patientId;
    }

    /**
     * Returns the moment the report was validated.
     *
     * @return the validation date and time
     */
    public LocalDateTime getValidatedAt() {
        return validatedAt;
    }
}
