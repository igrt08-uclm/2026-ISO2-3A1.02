package es.uclm.esi.iso2.common.reports.domain;

import java.time.LocalDateTime;

/**
 * What happened when the procedure of an appointment was carried out, or why it could not be done (UC10, C7). There is
 * one per appointment and it never changes once recorded (D61, D-022). The client sends it with the execution id, the
 * patient, the test type, the physician and the moment empty, and the server fills them.
 */
public class ProcedureExecution {
    private final String executionId;
    private final String appointmentId;
    private final String patientId;
    private final String testTypeId;
    private final String physician;
    private final LocalDateTime executedAt;
    private final boolean performed;
    private final boolean safetyChecked;
    private final boolean consentChecked;
    private final String contrastSubstance;
    private final String contrastDose;
    private final boolean incident;
    private final String incidentDescription;

    /**
     * Creates the execution of an appointment.
     *
     * @param executionId the identifier, for example {@code EXE-0001}
     * @param appointmentId the appointment that was executed
     * @param patientId the patient of the appointment
     * @param testTypeId the test type of the appointment
     * @param physician the username of the physician who records it
     * @param executedAt when it was recorded
     * @param performed whether the procedure was done
     * @param safetyChecked whether the safety checks were completed
     * @param consentChecked whether the consent of the patient was confirmed
     * @param contrastSubstance the contrast substance given
     * @param contrastDose the contrast dose given
     * @param incident whether there was an incident
     * @param incidentDescription what happened in the incident
     */
    public ProcedureExecution(String executionId, String appointmentId, String patientId, String testTypeId,
            String physician, LocalDateTime executedAt, boolean performed, boolean safetyChecked,
            boolean consentChecked, String contrastSubstance, String contrastDose, boolean incident,
            String incidentDescription) {
        this.executionId = executionId;
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.testTypeId = testTypeId;
        this.physician = physician;
        this.executedAt = executedAt;
        this.performed = performed;
        this.safetyChecked = safetyChecked;
        this.consentChecked = consentChecked;
        this.contrastSubstance = contrastSubstance;
        this.contrastDose = contrastDose;
        this.incident = incident;
        this.incidentDescription = incidentDescription;
    }

    /** Returns the identifier of the execution. */
    public String getExecutionId() {
        return executionId;
    }

    /** Returns the identifier of the appointment. */
    public String getAppointmentId() {
        return appointmentId;
    }

    /** Returns the identifier of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the identifier of the test type. */
    public String getTestTypeId() {
        return testTypeId;
    }

    /** Returns the username of the physician. */
    public String getPhysician() {
        return physician;
    }

    /** Returns when the execution was recorded. */
    public LocalDateTime getExecutedAt() {
        return executedAt;
    }

    /** Returns whether the procedure was done. */
    public boolean isPerformed() {
        return performed;
    }

    /** Returns whether the safety checks were completed. */
    public boolean isSafetyChecked() {
        return safetyChecked;
    }

    /** Returns whether the consent of the patient was confirmed. */
    public boolean isConsentChecked() {
        return consentChecked;
    }

    /** Returns the contrast substance. */
    public String getContrastSubstance() {
        return contrastSubstance;
    }

    /** Returns the contrast dose. */
    public String getContrastDose() {
        return contrastDose;
    }

    /** Returns whether there was an incident. */
    public boolean isIncident() {
        return incident;
    }

    /** Returns the description of the incident. */
    public String getIncidentDescription() {
        return incidentDescription;
    }
}
