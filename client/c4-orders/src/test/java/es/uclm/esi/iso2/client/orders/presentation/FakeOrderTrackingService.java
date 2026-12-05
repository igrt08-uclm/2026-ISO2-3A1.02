package es.uclm.esi.iso2.client.orders.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.orders.contracts.IOrderTrackingService;
import es.uclm.esi.iso2.common.orders.domain.OrderTrackingEntry;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Test double of {@link IOrderTrackingService} for the screen {@link IU_TrackOrders}. The test sets the orders and the
 * free slots of each order, or makes a read fail, and then checks how many times the screen asked.
 */
class FakeOrderTrackingService implements IOrderTrackingService {
    private List<OrderTrackingEntry> orders = List.of();
    private final Map<String, List<TimeSlot>> slotsByOrder = new HashMap<>();
    private AccessDeniedException ordersDenied;
    private RuntimeException ordersFailure;
    private AccessDeniedException slotsDenied;
    private RuntimeException slotsFailure;
    private int ownOrdersCalls;
    private int executionSchedulesCalls;

    /** Sets the orders that the screen gets from C4. */
    void setOrders(List<OrderTrackingEntry> entries) {
        orders = List.copyOf(entries);
    }

    /** Sets the free slots that the screen gets for one order. */
    void setSlots(String orderId, List<TimeSlot> slots) {
        slotsByOrder.put(orderId, List.copyOf(slots));
    }

    void denyOrders() {
        ordersDenied = new AccessDeniedException("requester");
    }

    void failOrders() {
        ordersFailure = new IllegalStateException("server down");
    }

    void denySlots() {
        slotsDenied = new AccessDeniedException("requester");
    }

    void failSlots() {
        slotsFailure = new IllegalStateException("server down");
    }

    int ownOrdersCalls() {
        return ownOrdersCalls;
    }

    int executionSchedulesCalls() {
        return executionSchedulesCalls;
    }

    @Override
    public List<OrderTrackingEntry> getOwnOrders(String requester) throws AccessDeniedException {
        ownOrdersCalls++;
        if (ordersDenied != null) {
            throw ordersDenied;
        }
        if (ordersFailure != null) {
            throw ordersFailure;
        }
        return orders;
    }

    @Override
    public List<TimeSlot> getExecutionSchedules(String requester, String orderId)
            throws AccessDeniedException, ValidationException {
        executionSchedulesCalls++;
        if (slotsDenied != null) {
            throw slotsDenied;
        }
        if (slotsFailure != null) {
            throw slotsFailure;
        }
        return slotsByOrder.getOrDefault(orderId, List.of());
    }
}
