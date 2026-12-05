package es.uclm.esi.iso2.common.orders.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link OpenFollowUpSchedule} (C4 1.1.2, #320, {@code doc/testing/test-cases/C4-patch-1.1.2-test-design.md}).
 */
@DisplayName("OpenFollowUpSchedule")
class OpenFollowUpScheduleTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private static FollowUpOrder sampleOrder() {
        return new FollowUpOrder("ORD-0001", "P-0001", "TT-02", "mgarcia",
                "Control of nodule", "Periodic check", TODAY.minusMonths(1), 6);
    }

    @Test
    @DisplayName("TC4P-20 exposes order and defensive unmodifiable copy of openNeeds")
    void exposesOrderAndDefensiveUnmodifiableCopyOfOpenNeeds() {
        FollowUpOrder order = sampleOrder();
        SchedulingNeed first = new SchedulingNeed("NEED-0001", "ORD-0001", TODAY, SchedulingNeedStatus.PENDING);
        SchedulingNeed second = new SchedulingNeed("NEED-0002", "ORD-0001", TODAY.plusDays(30),
                SchedulingNeedStatus.BOOKED);
        List<SchedulingNeed> mutableNeeds = new ArrayList<>(List.of(first));

        OpenFollowUpSchedule schedule = new OpenFollowUpSchedule(order, mutableNeeds);
        mutableNeeds.add(second);

        assertAll(
                () -> assertSame(order, schedule.getOrder()),
                () -> assertEquals(List.of(first), schedule.getOpenNeeds()),
                () -> assertThrows(UnsupportedOperationException.class, () -> schedule.getOpenNeeds().add(second)));
    }

    @Test
    @DisplayName("TC4P-21 normalizes null and empty openNeeds to an empty unmodifiable list")
    void normalizesNullAndEmptyOpenNeedsToEmptyUnmodifiableList() {
        FollowUpOrder order = sampleOrder();
        SchedulingNeed extra = new SchedulingNeed("NEED-0001", "ORD-0001", TODAY, SchedulingNeedStatus.PENDING);

        OpenFollowUpSchedule fromNullNeeds = new OpenFollowUpSchedule(order, null);
        OpenFollowUpSchedule fromEmptyNeedsAndNullOrder = new OpenFollowUpSchedule(null, List.of());

        assertAll(
                () -> assertSame(order, fromNullNeeds.getOrder()),
                () -> assertNotNull(fromNullNeeds.getOpenNeeds()),
                () -> assertTrue(fromNullNeeds.getOpenNeeds().isEmpty()),
                () -> assertThrows(UnsupportedOperationException.class, () -> fromNullNeeds.getOpenNeeds().add(extra)),
                () -> assertNull(fromEmptyNeedsAndNullOrder.getOrder()),
                () -> assertNotNull(fromEmptyNeedsAndNullOrder.getOpenNeeds()),
                () -> assertTrue(fromEmptyNeedsAndNullOrder.getOpenNeeds().isEmpty()),
                () -> assertThrows(UnsupportedOperationException.class,
                        () -> fromEmptyNeedsAndNullOrder.getOpenNeeds().add(extra)));
    }
}
