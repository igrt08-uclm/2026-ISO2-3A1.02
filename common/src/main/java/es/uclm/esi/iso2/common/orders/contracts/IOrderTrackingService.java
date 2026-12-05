package es.uclm.esi.iso2.common.orders.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.orders.domain.OrderTrackingEntry;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;

/**
 * Lets a physician track the own orders and consult the execution schedules (UC08, C4 1.2.0). It is read-only: it never
 * books, moves or cancels an appointment, and it never edits an order (D-039). Every access is audited.
 *
 * <p>The requester must be an active user with {@code ORDER_PROCEDURES}. A denied attempt is registered as
 * {@code ORDER_ACCESS_DENIED}.</p>
 */
public interface IOrderTrackingService {
    /**
     * Returns one entry per scheduling need of the orders that the requester asked for, newest order first.
     *
     * @param requester the username of the physician
     * @return the entries; empty if the physician has no orders
     * @throws AccessDeniedException if the requester has no {@code ORDER_PROCEDURES}
     * @throws ValidationException if the requester data is not valid
     */
    List<OrderTrackingEntry> getOwnOrders(String requester) throws AccessDeniedException, ValidationException;

    /**
     * Returns the free execution slots of the test type of an own order, in the next 30 days.
     *
     * @param requester the username of the physician
     * @param orderId the id of an order of the requester; a foreign or missing order gives "Order not found."
     * @return the free slots; empty if there are none
     * @throws AccessDeniedException if the requester has no {@code ORDER_PROCEDURES}
     * @throws ValidationException if the order is missing, foreign or its test type is no longer active
     */
    List<TimeSlot> getExecutionSchedules(String requester, String orderId)
            throws AccessDeniedException, ValidationException;
}
