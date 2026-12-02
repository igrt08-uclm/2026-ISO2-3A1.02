package es.uclm.esi.iso2.server.orders.persistence;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link InMemorySchedulingNeedRepository} (TC06S-44 of the test design of UC06). */
@DisplayName("InMemorySchedulingNeedRepository")
class InMemorySchedulingNeedRepositoryTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

    private InMemorySchedulingNeedRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemorySchedulingNeedRepository();
    }

    private static SchedulingNeed need(String needId, SchedulingNeedStatus status) {
        return new SchedulingNeed(needId, "ORD-0001", TODAY, status);
    }

    @Test
    @DisplayName("TC06S-44a an unknown id gives null")
    void unknownId() {
        assertNull(repository.findById("NEED-9999"));
    }

    @Test
    @DisplayName("TC06S-44b only the pending needs are returned, in the order of saving")
    void onlyPendingNeeds() {
        repository.save(need("NEED-0001", SchedulingNeedStatus.PENDING));
        repository.save(need("NEED-0002", SchedulingNeedStatus.BOOKED));
        repository.save(need("NEED-0003", SchedulingNeedStatus.PENDING));
        List<SchedulingNeed> pending = repository.findPending();
        assertAll(
                () -> assertEquals(2, pending.size()),
                () -> assertEquals("NEED-0001", pending.get(0).getNeedId()),
                () -> assertEquals("NEED-0003", pending.get(1).getNeedId()));
    }

    @Test
    @DisplayName("TC06S-44c saving the same id twice replaces the need and keeps its place")
    void saveReplacesAndKeepsThePlace() {
        repository.save(need("NEED-0001", SchedulingNeedStatus.PENDING));
        repository.save(need("NEED-0002", SchedulingNeedStatus.PENDING));
        repository.save(need("NEED-0001", SchedulingNeedStatus.BOOKED));
        repository.save(need("NEED-0001", SchedulingNeedStatus.PENDING));
        List<SchedulingNeed> pending = repository.findPending();
        assertAll(
                () -> assertEquals(2, pending.size()),
                () -> assertEquals("NEED-0001", pending.get(0).getNeedId()),
                () -> assertEquals(SchedulingNeedStatus.PENDING, repository.findById("NEED-0001").getStatus()));
    }

    @Test
    @DisplayName("TC4P-18 findByOrderId returns empty list for unknown or null order id")
    void findByOrderIdReturnsEmptyListForUnknownOrNullOrderId() {
        repository.save(need("NEED-0001", SchedulingNeedStatus.PENDING));

        List<SchedulingNeed> unknown = repository.findByOrderId("ORD-9999");
        List<SchedulingNeed> nullOrder = repository.findByOrderId(null);

        assertAll(
                () -> assertTrue(unknown.isEmpty()),
                () -> assertTrue(nullOrder.isEmpty()));
    }

    @Test
    @DisplayName("TC4P-19 findByOrderId returns all needs of the order regardless of status in insertion order")
    void findByOrderIdReturnsAllNeedsOfOrderRegardlessOfStatusInInsertionOrder() {
        repository.save(new SchedulingNeed("NEED-0001", "ORD-0001", TODAY, SchedulingNeedStatus.PENDING));
        repository.save(new SchedulingNeed("NEED-0002", "ORD-0002", TODAY, SchedulingNeedStatus.PENDING));
        repository.save(new SchedulingNeed("NEED-0003", "ORD-0001", TODAY.plusDays(1), SchedulingNeedStatus.BOOKED));
        repository.save(new SchedulingNeed("NEED-0004", "ORD-0001", TODAY.plusDays(2), SchedulingNeedStatus.PENDING));
        repository.save(new SchedulingNeed("NEED-0001", "ORD-0001", TODAY, SchedulingNeedStatus.BOOKED));

        List<SchedulingNeed> found = repository.findByOrderId("ORD-0001");

        assertAll(
                () -> assertEquals(List.of("NEED-0001", "NEED-0003", "NEED-0004"),
                        found.stream().map(SchedulingNeed::getNeedId).toList()),
                () -> assertEquals(List.of(SchedulingNeedStatus.BOOKED, SchedulingNeedStatus.BOOKED,
                        SchedulingNeedStatus.PENDING),
                        found.stream().map(SchedulingNeed::getStatus).toList()));
    }

    @Test
    @DisplayName("TC4Q-21 findPending excludes CANCELLED needs while findByOrderId and findById include them")
    void findPendingExcludesCancelledAndFindByOrderIdIncludesCancelled() {
        // Arrange
        repository.save(new SchedulingNeed("NEED-0001", "ORD-0001", TODAY, SchedulingNeedStatus.PENDING));
        repository.save(new SchedulingNeed("NEED-0002", "ORD-0001", TODAY.plusDays(1), SchedulingNeedStatus.BOOKED));
        repository.save(new SchedulingNeed("NEED-0003", "ORD-0001", TODAY.plusDays(2), SchedulingNeedStatus.CANCELLED));

        // Act
        List<SchedulingNeed> pending = repository.findPending();
        List<SchedulingNeed> byOrder = repository.findByOrderId("ORD-0001");
        SchedulingNeed cancelled = repository.findById("NEED-0003");

        // Assert
        assertAll(
                () -> assertEquals(List.of("NEED-0001"), pending.stream().map(SchedulingNeed::getNeedId).toList()),
                () -> assertEquals(List.of("NEED-0001", "NEED-0002", "NEED-0003"),
                        byOrder.stream().map(SchedulingNeed::getNeedId).toList()),
                () -> assertEquals(SchedulingNeedStatus.CANCELLED, cancelled.getStatus()));
    }
}
