package es.uclm.esi.iso2.common.statistics.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.OwnMetricsReport;
import java.time.LocalDate;

/**
 * Calculates the own metrics of a physician for UC11 (C9). It is a read-only contract and it stores nothing.
 */
public interface IOwnMetricsService {
    /**
     * Returns the own metrics of the requester for the period. It is checked that the requester can consult them, and
     * the consultation is recorded in the audit log, also when the report is empty.
     *
     * @param requester the username of who asks; it needs {@code CONSULT_OWN_METRICS}
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @param testTypeId test type used as filter, or null for all test types
     * @return the own metrics of the period
     * @throws AccessDeniedException if the requester is not an active user with {@code CONSULT_OWN_METRICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    OwnMetricsReport getOwnMetrics(String requester, LocalDate fromDate, LocalDate toDate, String testTypeId)
            throws AccessDeniedException, ValidationException;
}
