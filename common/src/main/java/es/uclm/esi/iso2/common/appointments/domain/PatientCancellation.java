package es.uclm.esi.iso2.common.appointments.domain;

import java.util.List;

/**
 * What C5 cancelled when a patient is discharged (UC12, D78): the appointments and the waitlist entries of the
 * patient as they were before the change, so that the discharge can put them back if a later step fails
 * (restorePatientCancellation). It is never saved.
 */
public class PatientCancellation {
    private final String patientId;
    private final List<Appointment> cancelledAppointments;
    private final List<WaitlistEntry> removedEntries;

    /**
     * Creates the result of the cancellation.
     *
     * @param patientId the internal id of the patient (C3)
     * @param cancelledAppointments the appointments that were cancelled, as they were before (BOOKED or RESCHEDULED)
     * @param removedEntries the waitlist entries that were removed, as they were before (WAITING)
     */
    public PatientCancellation(String patientId, List<Appointment> cancelledAppointments,
            List<WaitlistEntry> removedEntries) {
        this.patientId = patientId;
        this.cancelledAppointments = List.copyOf(cancelledAppointments);
        this.removedEntries = List.copyOf(removedEntries);
    }

    /** Returns the internal id of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the cancelled appointments as they were before; it cannot be modified. */
    public List<Appointment> getCancelledAppointments() {
        return cancelledAppointments;
    }

    /** Returns the removed waitlist entries as they were before; it cannot be modified. */
    public List<WaitlistEntry> getRemovedEntries() {
        return removedEntries;
    }
}
