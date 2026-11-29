package es.uclm.esi.iso2.server.portal.persistence;

import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import java.util.List;

/** Stores the incident reports of the patient portal (UC04). */
public interface IIncidentReportRepository {

    /** Returns the report with that id, or {@code null} if there is none (UC04). */
    IncidentReport findById(String reportId);

    /** Returns the reports of a patient, in order of insertion (UC04). */
    List<IncidentReport> findByPatient(String patientId);

    /** Returns the reports of an appointment, in order of insertion (UC04). */
    List<IncidentReport> findByAppointment(String appointmentId);

    /** Returns all the reports, in order of insertion (UC04). */
    List<IncidentReport> findAll();

    /** Saves a report, replacing any other with the same id (UC04). */
    void save(IncidentReport report);
}
