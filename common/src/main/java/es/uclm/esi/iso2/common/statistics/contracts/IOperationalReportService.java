package es.uclm.esi.iso2.common.statistics.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.OperationalReport;
import java.time.LocalDate;

/**
 * Generates the operational report of the appointments for UC16 (C9). It is a read-only contract and it stores
 * nothing.
 */
public interface IOperationalReportService {
    /**
     * Generates the operational report of the period. It is checked that the requester can generate reports, and the
     * generation is recorded in the audit log, also when the report is empty.
     *
     * @param requester the username of who asks; it needs {@code GENERATE_REPORTS}
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @param testTypeId test type used as filter, or null
     * @param room room used as filter, or null
     * @return the operational report of the period
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_REPORTS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    OperationalReport generateOperationalReport(String requester, LocalDate fromDate, LocalDate toDate,
            String testTypeId, String room) throws AccessDeniedException, ValidationException;
}
