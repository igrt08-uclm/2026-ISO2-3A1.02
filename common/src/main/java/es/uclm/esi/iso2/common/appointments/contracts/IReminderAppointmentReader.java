package es.uclm.esi.iso2.common.appointments.contracts;

import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Reads the appointments that need a reminder, for the notifications of UC02 (D93). It is a server-side contract for the
 * Timer of C8, which acts without a user: it has no requester, checks no permission and registers nothing in the audit
 * log. It is wired only into C8 and it never changes anything.
 */
public interface IReminderAppointmentReader {
    /**
     * Gives the appointments that are still going to happen and start in a time window.
     *
     * @param from the start of the window, included
     * @param to the end of the window, excluded
     * @return the appointments {@code BOOKED} or {@code RESCHEDULED} with {@code from <= start < to}, by start and then
     *     by id; empty if a limit is {@code null}
     */
    List<Appointment> findAppointmentsStartingBetween(LocalDateTime from, LocalDateTime to);
}
