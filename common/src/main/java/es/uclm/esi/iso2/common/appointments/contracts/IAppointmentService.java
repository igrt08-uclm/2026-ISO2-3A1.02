package es.uclm.esi.iso2.common.appointments.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.PatientCancellation;
import es.uclm.esi.iso2.common.appointments.domain.PendingNeedView;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.time.LocalDate;
import java.util.List;

/**
 * Books, moves, confirms, executes and cancels the appointments of the patients (UC13, C5). Admissions staff use
 * {@code MANAGE_APPOINTMENTS} (D37); patients with {@code USE_PATIENT_PORTAL} can read, confirm and cancel their own
 * appointments (D48, D51, D53); staff with {@code RECORD_EXECUTIONS} can read one appointment and mark it as
 * {@code EXECUTED} (D62). Cancelling and restoring the appointments and waitlist entries of a discharged patient accept
 * only {@code MANAGE_PATIENTS} (UC12, D77, D78). Every denied attempt and every state change is registered in the audit
 * log (UC19), except the cancellations of a discharge, which C3 registers (D77). An appointment is never deleted: it is
 * cancelled and its slot is free again (D-022).
 */
public interface IAppointmentService {
    /**
     * Returns the pending scheduling needs of C4 with the data of the patient, the test type and the priority, so
     * that the admissions staff can choose the one to book.
     *
     * @param requester the username of the user who asks
     * @return the pending needs, in the order in which C4 created them
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_APPOINTMENTS}
     * @throws ValidationException if one of the data of the needs cannot be read
     */
    List<PendingNeedView> getPendingSchedulingNeeds(String requester) throws AccessDeniedException, ValidationException;

    /**
     * Returns the free slots of the room of a test type between two dates, built from the schedule of the room, the
     * duration of the test type and the appointments that are not cancelled.
     *
     * @param requester the username of the user who asks
     * @param testTypeId the id of the test type (C2)
     * @param fromDate the first day of the range, included
     * @param toDate the last day of the range, included
     * @return the free slots, in chronological order
     * @throws AccessDeniedException if the requester has neither {@code MANAGE_APPOINTMENTS} nor {@code ORDER_PROCEDURES}
     * @throws ValidationException if the range is not valid, the test type does not exist or is not active
     */
    List<TimeSlot> getFreeSlots(String requester, String testTypeId, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException;

    /**
     * Books a free slot for a pending scheduling need and marks the need as booked in C4. The physician of the
     * appointment is the one who ordered the test.
     *
     * @param requester the username of the admissions staff who books
     * @param needId the id of the pending scheduling need
     * @param slot the slot to book
     * @return the created appointment
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_APPOINTMENTS}
     * @throws ValidationException with every reason if the booking is not valid; nothing is saved
     */
    Appointment bookAppointment(String requester, String needId, TimeSlot slot)
            throws AccessDeniedException, ValidationException;

    /**
     * Moves an appointment to a new free slot; the old slot is free again and {@code confirmedByPatient} is reset to
     * {@code false} (D51).
     *
     * @param requester the username of the admissions staff who moves it
     * @param appointmentId the id of the appointment
     * @param newSlot the new slot
     * @return the appointment, with its new slot and the status {@code RESCHEDULED}
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_APPOINTMENTS}
     * @throws ValidationException with every reason if the move is not valid or the appointment is cancelled or
     *         executed; nothing is saved
     */
    Appointment rescheduleAppointment(String requester, String appointmentId, TimeSlot newSlot)
            throws AccessDeniedException, ValidationException;

    /**
     * Confirms attendance for an upcoming appointment (D51). Idempotent if already confirmed.
     *
     * @param requester the username of the admissions staff or of the linked patient
     * @param appointmentId the id of the appointment
     * @return the confirmed appointment
     * @throws AccessDeniedException if the requester has neither {@code MANAGE_APPOINTMENTS} nor
     *         {@code USE_PATIENT_PORTAL} for the linked patient of the appointment
     * @throws ValidationException if the appointment does not exist, is in the past, or is cancelled or executed
     */
    Appointment confirmAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Cancels an appointment: its slot is free again and its scheduling need is pending in C4 again.
     *
     * @param requester the username of the admissions staff or of the linked patient who cancels it
     * @param appointmentId the id of the appointment
     * @return the appointment, with the status {@code CANCELLED}
     * @throws AccessDeniedException if the requester has neither {@code MANAGE_APPOINTMENTS} nor
     *         {@code USE_PATIENT_PORTAL} for the linked patient of the appointment
     * @throws ValidationException if the appointment does not exist, is already cancelled or is executed
     */
    Appointment cancelAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Returns every appointment, cancelled ones included.
     *
     * @param requester the username of the user who asks
     * @return the appointments, in the order in which they were booked
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_APPOINTMENTS}
     */
    List<Appointment> getAppointments(String requester) throws AccessDeniedException;

    /**
     * Returns the appointments of a patient, cancelled ones included.
     *
     * @param requester the username of the admissions staff or of the linked patient
     * @param patientId the internal id of the patient
     * @return the appointments of the patient; empty if there are none
     * @throws AccessDeniedException if the requester has neither {@code MANAGE_APPOINTMENTS} nor
     *         {@code USE_PATIENT_PORTAL} for that linked patient
     * @throws ValidationException if the patient id is not given
     */
    List<Appointment> getAppointmentsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException;

    /**
     * Returns one appointment by its id (D62).
     *
     * @param requester the username of the user who asks
     * @param appointmentId the id of the appointment
     * @return the appointment
     * @throws AccessDeniedException if the requester has neither {@code MANAGE_APPOINTMENTS} nor
     *         {@code RECORD_EXECUTIONS}
     * @throws ValidationException if the id is blank or there is no appointment with that id
     */
    Appointment getAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Marks an appointment as {@code EXECUTED}; it keeps occupying its slot (D62).
     *
     * @param requester the username of the user who records the execution
     * @param appointmentId the id of the appointment
     * @return the appointment, with the status {@code EXECUTED}
     * @throws AccessDeniedException if the requester has neither {@code MANAGE_APPOINTMENTS} nor
     *         {@code RECORD_EXECUTIONS}
     * @throws ValidationException if the id is blank, the appointment does not exist, or it is cancelled or already
     *         executed
     */
    Appointment markAppointmentExecuted(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Cancels the scheduled appointments and removes the waitlist entries of a patient who is being discharged
     * (UC12, D78). Each {@code BOOKED} or {@code RESCHEDULED} appointment becomes {@code CANCELLED}, frees its slot
     * and sends its scheduling need back to {@code PENDING} in C4; each {@code WAITING} entry becomes
     * {@code REMOVED}. Executed and cancelled appointments do not change and nothing is deleted (D-022). If C4
     * rejects a need, the appointments already cancelled are put back and nothing changes (all or nothing). The
     * changes are not registered here: C3 registers them after the whole discharge (D77).
     *
     * @param requester the username of the admissions staff member who discharges the patient
     * @param patientId the internal id of the patient
     * @return the appointments and entries as they were before the change; empty lists if the patient has nothing
     *         to cancel or is unknown
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_PATIENTS}, or C4 denies the
     *         change of a need
     * @throws ValidationException if the patient id is not given, or C4 rejects the change of a need
     */
    PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException;

    /**
     * Undoes {@link #cancelAppointmentsOfPatient(String, String)} when a later step of the discharge fails (UC12,
     * D78): each appointment is saved again as it was, its scheduling need is marked {@code BOOKED} in C4, and each
     * entry is saved again as it was ({@code WAITING}). Only the discharge calls it; nothing is registered.
     *
     * @param requester the username of the admissions staff member who discharges the patient
     * @param cancellation the result of the cancellation to undo
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_PATIENTS}, or C4 denies the
     *         change of a need
     * @throws ValidationException if the cancellation is not given, or C4 rejects the change of a need
     */
    void restorePatientCancellation(String requester, PatientCancellation cancellation)
            throws AccessDeniedException, ValidationException;
}
