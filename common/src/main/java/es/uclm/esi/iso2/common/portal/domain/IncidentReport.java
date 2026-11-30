package es.uclm.esi.iso2.common.portal.domain;

import java.time.LocalDateTime;

/**
 * An incident that a patient reports about one of their appointments (UC04, D54). It is immutable and is never edited
 * or deleted (D55, D-022).
 */
public class IncidentReport {
    private final String reportId;
    private final String appointmentId;
    private final String patientId;
    private final LocalDateTime submittedAt;
    private final String description;

    /**
     * Creates the report.
     *
     * @param reportId the id given by the server ({@code INC-0001})
     * @param appointmentId the id of the appointment the incident is about (C5)
     * @param patientId the internal id of the patient (C3)
     * @param submittedAt the moment when the patient sent the report
     * @param description what happened, in free text
     */
    public IncidentReport(String reportId, String appointmentId, String patientId, LocalDateTime submittedAt,
            String description) {
        this.reportId = reportId;
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.submittedAt = submittedAt;
        this.description = description;
    }

    /** Returns the id given by the server. */
    public String getReportId() {
        return reportId;
    }

    /** Returns the id of the appointment the incident is about. */
    public String getAppointmentId() {
        return appointmentId;
    }

    /** Returns the internal id of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the moment when the patient sent the report. */
    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    /** Returns the description of the incident. */
    public String getDescription() {
        return description;
    }
}
