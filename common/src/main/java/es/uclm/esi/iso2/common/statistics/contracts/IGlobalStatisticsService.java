package es.uclm.esi.iso2.common.statistics.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.GlobalStatisticsReport;
import java.time.LocalDate;

/**
 * Generates the global statistics of the system for UC21 (C9). It is a read-only contract and it stores nothing.
 */
public interface IGlobalStatisticsService {
    /**
     * Generates the global statistics of the period. It is checked that the requester can generate them, and the
     * generation is recorded in the audit log, also when there is no activity.
     *
     * @param requester the username of who asks; it needs {@code GENERATE_STATISTICS}
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @return the global statistics of the period
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_STATISTICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    GlobalStatisticsReport generateGlobalStatistics(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException;
}
