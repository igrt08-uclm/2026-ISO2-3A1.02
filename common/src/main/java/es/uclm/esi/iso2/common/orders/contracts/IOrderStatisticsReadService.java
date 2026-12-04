package es.uclm.esi.iso2.common.orders.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderWithNeeds;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Reads the orders for the metrics, the reports and the statistics of C9 (UC11, UC16 and UC21). It is a read-only
 * contract: it never changes an order or a need. A denied attempt is registered as {@code ORDER_ACCESS_DENIED}; a
 * successful read registers nothing, because the caller registers its own event.
 */
public interface IOrderStatisticsReadService {
    /**
     * Returns the orders of the requester created in a period, each with its scheduling needs (UC11). Only the orders
     * that the requester asked for are read: there is no way to read the orders of another physician.
     *
     * @param requester the username of who asks; it must be an active user with {@code CONSULT_OWN_METRICS}
     * @param fromDate the first day of the period
     * @param toDate the last day of the period
     * @param testTypeId only the orders of this test type; {@code null} or blank for all
     * @return the orders created between the two days, both included, by creation date and then by id
     * @throws AccessDeniedException if the requester is not an active user with {@code CONSULT_OWN_METRICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    List<OrderWithNeeds> getOwnOrdersInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
            String testTypeId) throws AccessDeniedException, ValidationException;

    /**
     * Returns the order of each scheduling need (UC16), so that C9 can link the appointments to their orders.
     *
     * @param requester the username of who asks; it must be an active user with {@code GENERATE_REPORTS}
     * @param needIds the ids of the scheduling needs; an id that does not exist is left out
     * @return the order of each need that exists, by need id; empty if the list is empty
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_REPORTS}
     * @throws ValidationException if the list of need ids is missing
     */
    Map<String, ClinicalOrder> getOrdersByNeedIds(String requester, Collection<String> needIds)
            throws AccessDeniedException, ValidationException;

    /**
     * Counts the orders created in a period, of every requester (UC21).
     *
     * @param requester the username of who asks; it must be an active user with {@code GENERATE_STATISTICS}
     * @param fromDate the first day of the period, included
     * @param toDate the last day of the period, included
     * @return the number of orders whose creation date is in the period
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_STATISTICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    int countOrdersInPeriod(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException;
}
