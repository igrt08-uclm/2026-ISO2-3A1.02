package es.uclm.esi.iso2.common.portal.domain;

import es.uclm.esi.iso2.common.appointments.domain.Appointment;

/**
 * What a patient sees of one of their appointments (UC01, D50): the appointment of C5 with the name and the
 * preparation of its test type (C2) and whether a reschedule request is pending. It is derived on every query and
 * never persisted.
 */
public class PatientAppointmentView {
    private final Appointment appointment;
    private final String testTypeName;
    private final String preparation;
    private final boolean hasPendingRescheduleRequest;

    /**
     * Creates the view.
     *
     * @param appointment the appointment of C5
     * @param testTypeName the name of the test type of the appointment (C2)
     * @param preparation what the patient must do before the test (C2)
     * @param hasPendingRescheduleRequest {@code true} if the appointment has a pending reschedule request
     */
    public PatientAppointmentView(Appointment appointment, String testTypeName, String preparation,
            boolean hasPendingRescheduleRequest) {
        this.appointment = appointment;
        this.testTypeName = testTypeName;
        this.preparation = preparation;
        this.hasPendingRescheduleRequest = hasPendingRescheduleRequest;
    }

    /** Returns the appointment of C5. */
    public Appointment getAppointment() {
        return appointment;
    }

    /** Returns the name of the test type. */
    public String getTestTypeName() {
        return testTypeName;
    }

    /** Returns the preparation of the test type. */
    public String getPreparation() {
        return preparation;
    }

    /** Returns {@code true} if the appointment has a pending reschedule request. */
    public boolean hasPendingRescheduleRequest() {
        return hasPendingRescheduleRequest;
    }
}
