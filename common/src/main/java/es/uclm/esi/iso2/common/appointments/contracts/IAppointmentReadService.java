package es.uclm.esi.iso2.common.appointments.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads the appointments for the use cases that only look at them: tracking the own orders (UC08, C4) and the metrics
 * and reports (UC11, UC16 and UC21, C9). It is a read-only contract: it never changes an appointment. A denied attempt is
 * registered as {@code APPOINTMENT_ACCESS_DENIED}; a successful read registers nothing, because the caller registers
 * its own event.
 */
public interface IAppointmentReadService {
    /**
     * Returns the current appointment of a scheduling need (UC08): the one that is {@code BOOKED}, {@code RESCHEDULED}
     * or {@code EXECUTED}. The {@code CANCELLED} ones that the need had before it was booked again are ignored.
     *
     * @param requester the username of who asks; it needs {@code ORDER_PROCEDURES} or {@code MANAGE_APPOINTMENTS}
     * @param needId the id of the scheduling need
     * @return the appointment, or empty if the need has none that is not cancelled; a requester with only
     *     {@code ORDER_PROCEDURES} gets only appointments of their own orders (the physician of the appointment is
     *     the requester), so a foreign need gives empty
     * @throws AccessDeniedException if the requester has neither permission
     * @throws ValidationException if the need id is missing
     */
    Optional<Appointment> findActiveAppointmentByNeed(String requester, String needId)
            throws AccessDeniedException, ValidationException;

    /**
     * Returns the appointments of some scheduling needs that are not cancelled (UC11).
     *
     * @param requester the username of who asks; it needs {@code CONSULT_OWN_METRICS}
     * @param needIds the ids of the scheduling needs; an id with no appointment gives nothing
     * @return the appointments that are not cancelled and belong to the requester (the physician of the appointment
     *     is the requester), by start and then by id; the ones of foreign needs are never returned
     * @throws AccessDeniedException if the requester does not have {@code CONSULT_OWN_METRICS}
     * @throws ValidationException if the list of need ids is missing
     */
    List<Appointment> findAppointmentsByNeedIds(String requester, Collection<String> needIds)
            throws AccessDeniedException, ValidationException;

    /**
     * Returns the appointments of a period in every state (UC16): those whose start is on a day between the two dates,
     * both included.
     *
     * @param requester the username of who asks; it needs {@code GENERATE_REPORTS}
     * @param fromDate the first day of the period
     * @param toDate the last day of the period
     * @param testTypeId only the appointments of this test type; {@code null} or blank for all
     * @param room only the appointments of this room; {@code null} or blank for all
     * @return the appointments of the period, by start and then by id
     * @throws AccessDeniedException if the requester does not have {@code GENERATE_REPORTS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    List<Appointment> findAppointmentsInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
            String testTypeId, String room) throws AccessDeniedException, ValidationException;

    /**
     * Counts the appointments of a period by state (UC21): those whose start is on a day between the two dates, both
     * included.
     *
     * @param requester the username of who asks; it needs {@code GENERATE_STATISTICS}
     * @param fromDate the first day of the period
     * @param toDate the last day of the period
     * @return the number of appointments of each state; every state is present, with 0 if there is none
     * @throws AccessDeniedException if the requester does not have {@code GENERATE_STATISTICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    Map<AppointmentStatus, Integer> countAppointmentsByStatus(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException;
}
