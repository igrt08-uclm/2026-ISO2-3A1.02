package es.uclm.esi.iso2.server.reports.persistence;

import es.uclm.esi.iso2.common.reports.domain.Addendum;
import java.util.List;

/** Where the addenda of the reports are kept (D-030). An addendum is never removed (D-022). */
public interface IAddendumRepository {
    /**
     * Returns an addendum.
     *
     * @param addendumId the identifier of the addendum
     * @return the addendum, or {@code null} if there is none
     */
    Addendum findById(String addendumId);

    /**
     * Returns the addenda of a report.
     *
     * @param reportId the identifier of the report
     * @return the addenda, oldest first (the order they were saved)
     */
    List<Addendum> findByReport(String reportId);

    /**
     * Returns every addendum.
     *
     * @return the addenda, in the order they were saved
     */
    List<Addendum> findAll();

    /**
     * Stores an addendum.
     *
     * @param addendum the addendum to store
     */
    void save(Addendum addendum);
}
