package es.uclm.esi.iso2.common.reports.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.reports.domain.ExecutionStatistics;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Reads the state of the report of an executed procedure, for tracking the own orders (UC08, C4). It is a read-only
 * contract: it never changes an execution or a report, and it gives only the state, never the content. It does not
 * check that the appointment belongs to an order of the requester: the caller does it before it asks (AN-C4 D85, D86).
 * C7 only answers when the execution was recorded by the requester (the ordering physician); for another physician the
 * answer is empty. A denied attempt is registered as {@code ACCESS_DENIED}; a successful read registers nothing, because the caller
 * registers its own event.
 */
public interface IExecutionStatusReadService {
    /**
     * Returns the state of the report of the execution of an appointment.
     *
     * @param requester the username of who asks; it must be an active user with {@code ORDER_PROCEDURES}
     * @param appointmentId the id of the appointment
     * @return the state of the report ({@code DRAFT} or {@code VALIDATED}), or empty if the appointment has no
     *         execution, its execution has no report yet, or the execution was recorded by another physician (a
     *         foreign appointment gives empty, so nothing is revealed)
     * @throws AccessDeniedException if the requester is not an active user with {@code ORDER_PROCEDURES}
     * @throws ValidationException if the appointment id is missing
     */
    Optional<ReportStatus> getReportStatusByAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Counts the procedures performed and the reports validated in a period (UC21), both dates included.
     *
     * @param requester the username of who asks; it must be an active user with {@code GENERATE_STATISTICS}
     * @param fromDate the first day of the period
     * @param toDate the last day of the period
     * @return the procedures with {@code performed = true} counted by the day of their execution, and the reports
     *     counted by the day they were validated
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_STATISTICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    ExecutionStatistics getExecutionStatistics(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException;
}
