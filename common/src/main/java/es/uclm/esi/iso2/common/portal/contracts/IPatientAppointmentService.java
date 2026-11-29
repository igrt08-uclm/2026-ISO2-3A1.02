package es.uclm.esi.iso2.common.portal.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequest;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;

/**
 * Lets a patient see, confirm, ask to reschedule and cancel their own upcoming appointments, and lets the admissions
 * staff read and handle the reschedule requests (UC01, C6). Patients need {@code USE_PATIENT_PORTAL} and the patient
 * is always the one linked to the requester (D48); admissions staff need {@code MANAGE_APPOINTMENTS}. Every denied
 * attempt and every change is registered in the audit log (UC19). An appointment is never deleted (D-022).
 */
public interface IPatientAppointmentService {
    /**
     * Returns the upcoming appointments of the patient linked to the requester, with the name and the preparation of
     * their test type and whether they have a pending reschedule request.
     *
     * @param requester the username of the patient
     * @return the booked or rescheduled appointments that start in the future, sorted by start time
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if no patient is linked to the requester or the data cannot be read
     */
    List<PatientAppointmentView> getMyUpcomingAppointments(String requester)
            throws AccessDeniedException, ValidationException;

    /**
     * Confirms attendance for one of the upcoming appointments of the patient (idempotent).
     *
     * @param requester the username of the patient
     * @param appointmentId the id of the appointment
     * @return the confirmed appointment
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if no patient is linked, or the appointment is not given, is not of the patient,
     *         is cancelled or is in the past
     */
    Appointment confirmAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Asks the admissions staff to move one of the upcoming appointments of the patient.
     * The appointment is not moved.
     *
     * @param requester the username of the patient
     * @param appointmentId the id of the appointment
     * @param preferredDates the dates that suit the patient, at most 500 characters
     * @param reason why the patient asks for the change, at most 500 characters
     * @return the saved request, with the status {@code PENDING}
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException with every reason if the appointment cannot be modified, the preferred dates or the
     *         reason are not valid, or the appointment already has a pending request; nothing is saved
     */
    RescheduleRequest requestReschedule(String requester, String appointmentId, String preferredDates, String reason)
            throws AccessDeniedException, ValidationException;

    /**
     * Cancels one of the upcoming appointments of the patient; it is not deleted (D-022).
     *
     * @param requester the username of the patient
     * @param appointmentId the id of the appointment
     * @return the appointment, with the status {@code CANCELLED}
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if no patient is linked, or the appointment is not given, is not of the patient,
     *         is cancelled or is in the past
     */
    Appointment cancelAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Returns the reschedule requests that the admissions staff have not handled yet.
     *
     * @param requester the username of the admissions staff
     * @return the pending requests, in the order in which they were made
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_APPOINTMENTS}
     */
    List<RescheduleRequest> getPendingRescheduleRequests(String requester) throws AccessDeniedException;

    /**
     * Marks a pending reschedule request as handled.
     *
     * @param requester the username of the admissions staff
     * @param requestId the id of the request
     * @return the request, with the status {@code HANDLED}
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_APPOINTMENTS}
     * @throws ValidationException if the id is not given, there is no such request or it is already handled
     */
    RescheduleRequest markRescheduleRequestHandled(String requester, String requestId)
            throws AccessDeniedException, ValidationException;
}
