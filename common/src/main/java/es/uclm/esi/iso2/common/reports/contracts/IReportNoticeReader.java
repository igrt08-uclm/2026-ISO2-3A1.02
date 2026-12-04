package es.uclm.esi.iso2.common.reports.contracts;

import es.uclm.esi.iso2.common.reports.domain.ValidatedReportRef;
import java.util.List;

/**
 * Reads the validated reports to notify their patients, for UC02 (D93). It is a server-side contract for the Timer of C8,
 * which acts without a user: it has no requester, checks no permission and registers nothing in the audit log. It is
 * wired only into C8, it never gives the content of a report and it never changes anything.
 */
public interface IReportNoticeReader {
    /**
     * Gives a reference to every validated report.
     *
     * @return the references of the reports in state {@code VALIDATED}, the oldest validation first; empty if there
     *     are none
     */
    List<ValidatedReportRef> findValidatedReports();
}
