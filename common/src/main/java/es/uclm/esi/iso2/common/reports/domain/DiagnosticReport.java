package es.uclm.esi.iso2.common.reports.domain;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The diagnostic report of a performed procedure (UC09, C7). There is one per execution. It can be edited while it is a
 * draft; once validated by another physician it never changes (D64) and is only completed with addenda (D66).
 */
public class DiagnosticReport {
    private final String reportId;
    private final String executionId;
    private final String patientId;
    private final String author;
    private final LocalDateTime createdAt;
    private final String findings;
    private final String impression;
    private final List<String> imageReferences;
    private final ReportStatus status;
    private final String validator;
    private final LocalDateTime validatedAt;

    /**
     * Creates a report.
     *
     * @param reportId the identifier, for example {@code REP-0001}
     * @param executionId the execution that the report describes
     * @param patientId the patient of the execution
     * @param author the username of the physician who writes it
     * @param createdAt when the report was created
     * @param findings what the physician sees in the study
     * @param impression the diagnostic conclusion
     * @param imageReferences the references of the linked images, never the images (D67); copied, and a {@code null}
     *     list is kept as {@code null}
     * @param status whether it is a draft or validated
     * @param validator the username of the physician who validated it, {@code null} in a draft
     * @param validatedAt when it was validated, {@code null} in a draft
     */
    public DiagnosticReport(String reportId, String executionId, String patientId, String author,
            LocalDateTime createdAt, String findings, String impression, List<String> imageReferences,
            ReportStatus status, String validator, LocalDateTime validatedAt) {
        this.reportId = reportId;
        this.executionId = executionId;
        this.patientId = patientId;
        this.author = author;
        this.createdAt = createdAt;
        this.findings = findings;
        this.impression = impression;
        this.imageReferences = imageReferences == null ? null : List.copyOf(imageReferences);
        this.status = status;
        this.validator = validator;
        this.validatedAt = validatedAt;
    }

    /**
     * Returns a validated copy of this report; this one does not change.
     *
     * @param validator the username of the physician who validates it
     * @param validatedAt when it is validated
     * @return the same report with status {@code VALIDATED}
     */
    public DiagnosticReport validated(String validator, LocalDateTime validatedAt) {
        return new DiagnosticReport(reportId, executionId, patientId, author, createdAt, findings, impression,
                imageReferences, ReportStatus.VALIDATED, validator, validatedAt);
    }

    /** Returns the identifier of the report. */
    public String getReportId() {
        return reportId;
    }

    /** Returns the identifier of the execution. */
    public String getExecutionId() {
        return executionId;
    }

    /** Returns the identifier of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the username of the author. */
    public String getAuthor() {
        return author;
    }

    /** Returns when the report was created. */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** Returns the findings. */
    public String getFindings() {
        return findings;
    }

    /** Returns the impression. */
    public String getImpression() {
        return impression;
    }

    /** Returns the references of the linked images; the list cannot be modified. */
    public List<String> getImageReferences() {
        return imageReferences;
    }

    /** Returns the status of the report. */
    public ReportStatus getStatus() {
        return status;
    }

    /** Returns the username of the validator, {@code null} in a draft. */
    public String getValidator() {
        return validator;
    }

    /** Returns when the report was validated, {@code null} in a draft. */
    public LocalDateTime getValidatedAt() {
        return validatedAt;
    }
}
