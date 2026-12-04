package es.uclm.esi.iso2.common.reports.domain;

import java.time.LocalDateTime;

/**
 * A row of the list of procedures performed on a patient, for the patient portal (UC03): which execution, when, which
 * test type, who did it and whether its report is already validated. It is built when the list is read and it is not
 * stored.
 */
public class PerformedProcedureSummary {
    private final String executionId;
    private final LocalDateTime executedAt;
    private final String testTypeId;
    private final String physician;
    private final boolean validatedReportAvailable;

    /**
     * Creates the row.
     *
     * @param executionId the id of the execution
     * @param executedAt the date and time of the execution
     * @param testTypeId the id of the test type (C2)
     * @param physician the physician who recorded the execution
     * @param validatedReportAvailable {@code true} if the execution has a validated report
     */
    public PerformedProcedureSummary(String executionId, LocalDateTime executedAt, String testTypeId, String physician,
            boolean validatedReportAvailable) {
        this.executionId = executionId;
        this.executedAt = executedAt;
        this.testTypeId = testTypeId;
        this.physician = physician;
        this.validatedReportAvailable = validatedReportAvailable;
    }

    /**
     * Returns the id of the execution.
     *
     * @return the execution id
     */
    public String getExecutionId() {
        return executionId;
    }

    /**
     * Returns the date and time of the execution.
     *
     * @return the date and time
     */
    public LocalDateTime getExecutedAt() {
        return executedAt;
    }

    /**
     * Returns the id of the test type.
     *
     * @return the test type id
     */
    public String getTestTypeId() {
        return testTypeId;
    }

    /**
     * Returns the physician who recorded the execution.
     *
     * @return the physician
     */
    public String getPhysician() {
        return physician;
    }

    /**
     * Tells whether the execution has a validated report.
     *
     * @return {@code true} if a validated report exists
     */
    public boolean isValidatedReportAvailable() {
        return validatedReportAvailable;
    }
}
