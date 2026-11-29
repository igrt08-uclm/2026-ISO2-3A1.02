package es.uclm.esi.iso2.common.portal.domain;

import java.time.LocalDateTime;

/**
 * A request of a patient to move one of their appointments (UC01, D52). It does not move the appointment: the
 * admissions staff read it and handle it. It is immutable and is never deleted: it only changes to
 * {@link RescheduleRequestStatus#HANDLED} (D-022).
 */
public class RescheduleRequest {
    private final String requestId;
    private final String appointmentId;
    private final String patientId;
    private final LocalDateTime requestedAt;
    private final String preferredDates;
    private final String reason;
    private final RescheduleRequestStatus status;

    /**
     * Creates the request.
     *
     * @param requestId the id given by the server ({@code REQ-0001})
     * @param appointmentId the id of the appointment the patient wants to move (C5)
     * @param patientId the internal id of the patient (C3)
     * @param requestedAt the moment when the patient made the request
     * @param preferredDates the dates that suit the patient, in free text
     * @param reason why the patient asks for the change
     * @param status the state of the request
     */
    public RescheduleRequest(String requestId, String appointmentId, String patientId, LocalDateTime requestedAt,
            String preferredDates, String reason, RescheduleRequestStatus status) {
        this.requestId = requestId;
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.requestedAt = requestedAt;
        this.preferredDates = preferredDates;
        this.reason = reason;
        this.status = status;
    }

    /** Returns the id given by the server. */
    public String getRequestId() {
        return requestId;
    }

    /** Returns the id of the appointment the patient wants to move. */
    public String getAppointmentId() {
        return appointmentId;
    }

    /** Returns the internal id of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the moment when the patient made the request. */
    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    /** Returns the dates that suit the patient. */
    public String getPreferredDates() {
        return preferredDates;
    }

    /** Returns the reason of the request. */
    public String getReason() {
        return reason;
    }

    /** Returns the state of the request. */
    public RescheduleRequestStatus getStatus() {
        return status;
    }

    /**
     * Returns a copy of this request with the status {@link RescheduleRequestStatus#HANDLED} (UC01).
     *
     * @return the handled request; this object is not changed
     */
    public RescheduleRequest handled() {
        return new RescheduleRequest(requestId, appointmentId, patientId, requestedAt, preferredDates, reason,
                RescheduleRequestStatus.HANDLED);
    }
}
