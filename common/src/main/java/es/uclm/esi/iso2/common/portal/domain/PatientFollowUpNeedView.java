package es.uclm.esi.iso2.common.portal.domain;

import java.time.LocalDate;

/**
 * An open scheduling need of a follow-up order, as the patient portal shows it (UC05, C6 1.3.0): its due date and
 * whether an appointment is already booked for it. It is computed when it is asked for and never saved.
 */
public class PatientFollowUpNeedView {
    private final LocalDate dueDate;
    private final boolean booked;

    /**
     * Creates the view of an open scheduling need (UC05).
     *
     * @param dueDate due date of the scheduling need
     * @param booked {@code true} if an appointment is already booked for this need
     */
    public PatientFollowUpNeedView(LocalDate dueDate, boolean booked) {
        this.dueDate = dueDate;
        this.booked = booked;
    }

    /**
     * Returns the due date of the scheduling need (UC05).
     *
     * @return due date of the need
     */
    public LocalDate getDueDate() {
        return dueDate;
    }

    /**
     * Returns whether an appointment is already booked for this scheduling need (UC05).
     *
     * @return {@code true} if an appointment is booked
     */
    public boolean isBooked() {
        return booked;
    }
}
