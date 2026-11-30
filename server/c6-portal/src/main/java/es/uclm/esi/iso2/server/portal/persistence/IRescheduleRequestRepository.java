package es.uclm.esi.iso2.server.portal.persistence;

import es.uclm.esi.iso2.common.portal.domain.RescheduleRequest;
import java.util.List;

/** Keeps the reschedule requests of the patients (UC01, D52). A request is never deleted (D-022). */
public interface IRescheduleRequestRepository {
    /**
     * Returns the request with the given id.
     *
     * @param requestId the id of the request
     * @return the request, or {@code null} if there is none
     */
    RescheduleRequest findById(String requestId);

    /**
     * Returns the requests that are still pending.
     *
     * @return the pending requests, in the order in which they were saved
     */
    List<RescheduleRequest> findPending();

    /**
     * Returns the pending request of an appointment.
     *
     * @param appointmentId the id of the appointment
     * @return the pending request, or {@code null} if the appointment has none
     */
    RescheduleRequest findPendingByAppointment(String appointmentId);

    /**
     * Returns every request, handled ones included.
     *
     * @return the requests, in the order in which they were saved
     */
    List<RescheduleRequest> findAll();

    /**
     * Saves a request; if one with the same id exists, it is replaced and keeps its position.
     *
     * @param request the request to save
     */
    void save(RescheduleRequest request);
}
