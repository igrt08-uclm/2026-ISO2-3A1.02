package es.uclm.esi.iso2.server.reports.persistence;

import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import java.util.List;

/** Where the diagnostic reports are kept (D-030). A report is never removed (D-022). */
public interface IDiagnosticReportRepository {
    /**
     * Returns a report.
     *
     * @param reportId the identifier of the report
     * @return the report, or {@code null} if there is none
     */
    DiagnosticReport findById(String reportId);

    /**
     * Returns the report of an execution; there is one at most.
     *
     * @param executionId the identifier of the execution
     * @return the report, or {@code null} if the execution has none
     */
    DiagnosticReport findByExecution(String executionId);

    /**
     * Returns the reports with a status.
     *
     * @param status the status
     * @return the reports, in the order they were first saved
     */
    List<DiagnosticReport> findByStatus(ReportStatus status);

    /**
     * Returns every report.
     *
     * @return the reports, in the order they were first saved
     */
    List<DiagnosticReport> findAll();

    /**
     * Stores a report, replacing the one with the same identifier.
     *
     * @param report the report to store
     */
    void save(DiagnosticReport report);
}
