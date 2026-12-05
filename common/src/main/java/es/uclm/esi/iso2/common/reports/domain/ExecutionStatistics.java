package es.uclm.esi.iso2.common.reports.domain;

/**
 * The counts of C7 for the global statistics of UC21: the procedures performed and the reports validated in a period.
 * It is built when it is read and it is not stored.
 */
public class ExecutionStatistics {
    private final int performedProcedures;
    private final int validatedReports;

    /**
     * Creates the counts.
     *
     * @param performedProcedures the number of procedures performed in the period
     * @param validatedReports the number of reports validated in the period
     */
    public ExecutionStatistics(int performedProcedures, int validatedReports) {
        this.performedProcedures = performedProcedures;
        this.validatedReports = validatedReports;
    }

    /**
     * Returns the number of procedures performed.
     *
     * @return the number of performed procedures
     */
    public int getPerformedProcedures() {
        return performedProcedures;
    }

    /**
     * Returns the number of reports validated.
     *
     * @return the number of validated reports
     */
    public int getValidatedReports() {
        return validatedReports;
    }
}
