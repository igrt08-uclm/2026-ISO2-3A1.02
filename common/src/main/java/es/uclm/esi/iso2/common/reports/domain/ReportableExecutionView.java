package es.uclm.esi.iso2.common.reports.domain;

/**
 * A row of the lists of reports (UC09): an execution with the names of its patient and test type, and its report. It is
 * built when the list is read and it is not stored.
 */
public class ReportableExecutionView {
    private final ProcedureExecution execution;
    private final String patientName;
    private final String testTypeName;
    private final DiagnosticReport report;

    /**
     * Creates the row.
     *
     * @param execution the performed execution
     * @param patientName the full name of the patient (C3)
     * @param testTypeName the name of the test type (C2)
     * @param report the report of the execution, {@code null} if it has none yet
     */
    public ReportableExecutionView(ProcedureExecution execution, String patientName, String testTypeName,
            DiagnosticReport report) {
        this.execution = execution;
        this.patientName = patientName;
        this.testTypeName = testTypeName;
        this.report = report;
    }

    /** Returns the execution. */
    public ProcedureExecution getExecution() {
        return execution;
    }

    /** Returns the full name of the patient. */
    public String getPatientName() {
        return patientName;
    }

    /** Returns the name of the test type. */
    public String getTestTypeName() {
        return testTypeName;
    }

    /** Returns the report, {@code null} if there is none. */
    public DiagnosticReport getReport() {
        return report;
    }
}
