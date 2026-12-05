package es.uclm.esi.iso2.common.portal.domain;

import java.time.LocalDateTime;

/**
 * A row of the procedure history of the patient portal (UC03): which execution, when, which test type, who performed
 * it and whether its report is already validated. It is built when the history is read and it is not stored.
 */
public class PatientProcedureSummary {
    private final String executionId;
    private final LocalDateTime executedAt;
    private final String testTypeName;
    private final String physician;
    private final boolean reportAvailable;

    /**
     * Creates the row.
     *
     * @param executionId the id of the execution
     * @param executedAt the date and time of the execution
     * @param testTypeName the name of the test type (C2)
     * @param physician the physician who recorded the execution
     * @param reportAvailable {@code true} if the execution has a validated report
     */
    public PatientProcedureSummary(String executionId, LocalDateTime executedAt, String testTypeName,
            String physician, boolean reportAvailable) {
        this.executionId = executionId;
        this.executedAt = executedAt;
        this.testTypeName = testTypeName;
        this.physician = physician;
        this.reportAvailable = reportAvailable;
    }

    /**
     * Returns the id of the execution.
     *
     * @return the id of the execution
     */
    public String getExecutionId() {
        return executionId;
    }

    /**
     * Returns the date and time of the execution.
     *
     * @return the date and time of the execution
     */
    public LocalDateTime getExecutedAt() {
        return executedAt;
    }

    /**
     * Returns the name of the test type.
     *
     * @return the name of the test type
     */
    public String getTestTypeName() {
        return testTypeName;
    }

    /**
     * Returns the physician who recorded the execution.
     *
     * @return the physician who recorded the execution
     */
    public String getPhysician() {
        return physician;
    }

    /** Tells whether the execution has a validated report. */
    public boolean isReportAvailable() {
        return reportAvailable;
    }
}
