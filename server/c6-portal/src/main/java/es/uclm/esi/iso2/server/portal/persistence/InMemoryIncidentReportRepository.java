package es.uclm.esi.iso2.server.portal.persistence;

import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Keeps the incident reports in memory (D-030), so they are lost when the program closes (UC04). */
public class InMemoryIncidentReportRepository implements IIncidentReportRepository {
    private final Map<String, IncidentReport> reports = new LinkedHashMap<>();

    @Override
    public IncidentReport findById(String reportId) {
        return reports.get(reportId);
    }

    @Override
    public List<IncidentReport> findByPatient(String patientId) {
        return reports.values().stream()
                .filter(report -> Objects.equals(report.getPatientId(), patientId))
                .toList();
    }

    @Override
    public List<IncidentReport> findByAppointment(String appointmentId) {
        return reports.values().stream()
                .filter(report -> Objects.equals(report.getAppointmentId(), appointmentId))
                .toList();
    }

    @Override
    public List<IncidentReport> findAll() {
        return List.copyOf(reports.values());
    }

    @Override
    public void save(IncidentReport report) {
        reports.put(report.getReportId(), report);
    }
}
