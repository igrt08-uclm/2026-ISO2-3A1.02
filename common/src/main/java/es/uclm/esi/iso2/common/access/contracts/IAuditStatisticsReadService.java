package es.uclm.esi.iso2.common.access.contracts;

import es.uclm.esi.iso2.common.access.domain.AuditActivitySummary;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.time.LocalDate;
import java.util.List;

/**
 * Reads the audit log for the global statistics and the usage report of UC21 (C9). It is a read-only contract: it
 * checks {@code GENERATE_STATISTICS}, not {@code CONSULT_AUDIT}, and it gives each entry without the username.
 */
public interface IAuditStatisticsReadService {
    /**
     * Returns the entries of the audit log of the period, the newest first, with the roles of their authors. Nothing is
     * registered in the audit log when it succeeds (C9 registers the generation of the statistics); a denied attempt is
     * registered as {@code AUDIT_ACCESS_DENIED} on {@code GENERATE_STATISTICS}.
     *
     * @param requester the username of who asks; it must be an active user with {@code GENERATE_STATISTICS}
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @return the entries of the period
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_STATISTICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    List<AuditActivitySummary> getAuditEntriesForStatistics(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException;
}
