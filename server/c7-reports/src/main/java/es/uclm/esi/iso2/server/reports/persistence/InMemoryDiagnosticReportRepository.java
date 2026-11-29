package es.uclm.esi.iso2.server.reports.persistence;

import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Keeps the diagnostic reports in memory (D-030), so they are lost when the program closes. */
public class InMemoryDiagnosticReportRepository implements IDiagnosticReportRepository {
    private final Map<String, DiagnosticReport> reports = new LinkedHashMap<>();

    @Override
    public DiagnosticReport findById(String reportId) {
        return reports.get(reportId);
    }

    @Override
    public DiagnosticReport findByExecution(String executionId) {
        return reports.values().stream()
                .filter(report -> Objects.equals(report.getExecutionId(), executionId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<DiagnosticReport> findByStatus(ReportStatus status) {
        return reports.values().stream()
                .filter(report -> report.getStatus() == status)
                .toList();
    }

    @Override
    public List<DiagnosticReport> findAll() {
        return List.copyOf(reports.values());
    }

    @Override
    public void save(DiagnosticReport report) {
        reports.put(report.getReportId(), report);
    }
}
