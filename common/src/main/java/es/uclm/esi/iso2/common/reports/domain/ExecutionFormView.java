package es.uclm.esi.iso2.common.reports.domain;

import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.patients.domain.Patient;

/**
 * The data that the execution form shows (UC10): the appointment, its patient and the requirements of its test type.
 * It is built when the form is opened and it is not stored.
 */
public class ExecutionFormView {
    private final Appointment appointment;
    private final Patient patient;
    private final TestType testType;

    /**
     * Creates the view of the form.
     *
     * @param appointment the appointment to execute
     * @param patient the patient of the appointment (C3)
     * @param testType the test type of the appointment (C2)
     */
    public ExecutionFormView(Appointment appointment, Patient patient, TestType testType) {
        this.appointment = appointment;
        this.patient = patient;
        this.testType = testType;
    }

    /** Returns the appointment. */
    public Appointment getAppointment() {
        return appointment;
    }

    /** Returns the patient. */
    public Patient getPatient() {
        return patient;
    }

    /** Returns the test type. */
    public TestType getTestType() {
        return testType;
    }
}
