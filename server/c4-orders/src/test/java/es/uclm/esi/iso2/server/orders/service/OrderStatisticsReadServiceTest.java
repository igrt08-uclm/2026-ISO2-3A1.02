package es.uclm.esi.iso2.server.orders.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderWithNeeds;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.orders.persistence.InMemoryClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemorySchedulingNeedRepository;
import es.uclm.esi.iso2.server.orders.service.RecordingAuditRecorder.AuditEntry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the read service of C4 1.1.4 (#349): {@link ClinicalOrderService} as {@code IOrderStatisticsReadService},
 * for the reads of UC11 (own orders), UC16 (order of each need) and UC21 (count). The orders and needs are put
 * straight into the in-memory repositories, so the tests do not depend on how orders are created.
 */
@DisplayName("ClinicalOrderService read service (C4 1.1.4)")
class OrderStatisticsReadServiceTest {
    private static final String PHYSICIAN = "mgarcia";
    private static final String METRICS = "metrics";
    private static final String METRICS_INACTIVE = "metricsInactive";
    private static final String REPORTS = "reports";
    private static final String STATISTICS = "statistics";

    private static final String DENIED = "ORDER_ACCESS_DENIED";
    private static final String ORDERS = "orders";
    private static final String PATIENT = "P-0001";

    private static final String PERIOD_REQUIRED = "The period is required.";
    private static final String END_BEFORE_START = "The end date cannot be before the start date.";
    private static final String NEEDS_REQUIRED = "The scheduling needs are required";

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate FROM = LocalDate.of(2026, 11, 10);
    private static final LocalDate TO = LocalDate.of(2026, 11, 20);

    private RecordingAuditRecorder audit;
    private InMemoryClinicalOrderRepository orders;
    private InMemorySchedulingNeedRepository needs;
    private ClinicalOrderService service;

    @BeforeEach
    void setUp() {
        audit = new RecordingAuditRecorder();
        orders = new InMemoryClinicalOrderRepository();
        needs = new InMemorySchedulingNeedRepository();
        service = new ClinicalOrderService(orders, needs, new FakeRoleManagementService(), audit,
                new FakeSystemParameterService(), new FakePatientService(), CLOCK);
    }

    private void diagnostic(String orderId, String requester, String testTypeId, LocalDate date) {
        orders.save(new DiagnosticOrder(orderId, PATIENT, testTypeId, requester, "Chest pain", "Rule out pneumonia",
                date, "URGENT"));
    }

    private void followUp(String orderId, String requester, String testTypeId, LocalDate date) {
        orders.save(new FollowUpOrder(orderId, PATIENT, testTypeId, requester, "Control", "Follow-up", date, 4));
    }

    private void need(String needId, String orderId, LocalDate dueDate, SchedulingNeedStatus status) {
        needs.save(new SchedulingNeed(needId, orderId, dueDate, status));
    }

    private static List<String> orderIds(List<OrderWithNeeds> found) {
        return found.stream().map(item -> item.getOrder().getOrderId()).toList();
    }

    private static List<String> needIds(OrderWithNeeds item) {
        return item.getNeeds().stream().map(SchedulingNeed::getNeedId).toList();
    }

    private List<String> errorsOf(Executable call) {
        return assertThrows(ValidationException.class, call).getErrors();
    }

    private void assertDenied(String requester, Executable call) {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class, call);
        assertEquals(requester, denied.getRequester());
        assertEquals(List.of(new AuditEntry(requester, DENIED, ORDERS)), audit.entries());
    }

    @Test
    @DisplayName("TC-C4P4-01 a user without CONSULT_OWN_METRICS is denied and the attempt is registered")
    void deniesOwnOrdersWithoutConsultOwnMetrics() {
        assertDenied(PHYSICIAN, () -> service.getOwnOrdersInPeriod(PHYSICIAN, FROM, TO, null));
    }

    @Test
    @DisplayName("TC-C4P4-02 an inactive user with CONSULT_OWN_METRICS is denied")
    void deniesOwnOrdersForInactiveUser() {
        assertDenied(METRICS_INACTIVE, () -> service.getOwnOrdersInPeriod(METRICS_INACTIVE, FROM, TO, null));
    }

    @Test
    @DisplayName("TC-C4P4-03 a user without GENERATE_REPORTS is denied when reading the orders of needs")
    void deniesNeedOrdersWithoutGenerateReports() {
        diagnostic("ORD-0001", PHYSICIAN, "TT-01", FROM);
        need("NEED-0001", "ORD-0001", FROM, SchedulingNeedStatus.PENDING);
        assertDenied(METRICS, () -> service.getOrdersByNeedIds(METRICS, List.of("NEED-0001")));
    }

    @Test
    @DisplayName("TC-C4P4-04 a user with only GENERATE_REPORTS is denied the count of GENERATE_STATISTICS")
    void deniesCountWithoutGenerateStatistics() {
        assertDenied(REPORTS, () -> service.countOrdersInPeriod(REPORTS, FROM, TO));
    }

    @Test
    @DisplayName("TC-C4P4-05 the permission is checked before the period: denied even with missing dates")
    void checksPermissionBeforeThePeriod() {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> service.getOwnOrdersInPeriod(PHYSICIAN, null, null, null));
        assertEquals(PHYSICIAN, denied.getRequester());
        assertEquals(1, audit.entries().size());
    }

    @Test
    @DisplayName("TC-C4P4-06 a successful own-orders read registers nothing")
    void ownOrdersReadSucceedsWithoutAudit() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", METRICS, "TT-01", FROM.plusDays(5));
        List<OrderWithNeeds> found = service.getOwnOrdersInPeriod(METRICS, FROM, TO, null);
        assertAll(
                () -> assertEquals(List.of("ORD-0001"), orderIds(found)),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC-C4P4-07 a successful read of the orders of needs registers nothing")
    void needOrdersReadSucceedsWithoutAudit() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", PHYSICIAN, "TT-01", FROM);
        need("NEED-0001", "ORD-0001", FROM, SchedulingNeedStatus.PENDING);
        Map<String, ClinicalOrder> found = service.getOrdersByNeedIds(REPORTS, List.of("NEED-0001"));
        assertAll(
                () -> assertEquals(1, found.size()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC-C4P4-08 a successful count registers nothing")
    void countSucceedsWithoutAudit() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", PHYSICIAN, "TT-01", FROM);
        assertAll(
                () -> assertEquals(1, service.countOrdersInPeriod(STATISTICS, FROM, TO)),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC-C4P4-09 the own-orders read gives only the orders of the requester")
    void ownOrdersOnlyOfTheRequester() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", METRICS, "TT-01", FROM);
        diagnostic("ORD-0002", PHYSICIAN, "TT-01", FROM);
        assertEquals(List.of("ORD-0001"), orderIds(service.getOwnOrdersInPeriod(METRICS, FROM, TO, null)));
    }

    @Test
    @DisplayName("TC-C4P4-10 both end days are included and the days outside the period are left out")
    void ownOrdersIncludeBothEndDaysOnly() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", METRICS, "TT-01", FROM.minusDays(1));
        diagnostic("ORD-0002", METRICS, "TT-01", FROM);
        diagnostic("ORD-0003", METRICS, "TT-01", TO);
        diagnostic("ORD-0004", METRICS, "TT-01", TO.plusDays(1));
        assertEquals(List.of("ORD-0002", "ORD-0003"),
                orderIds(service.getOwnOrdersInPeriod(METRICS, FROM, TO, null)));
    }

    @Test
    @DisplayName("TC-C4P4-11 the test type filter works, and a blank filter means no filter")
    void ownOrdersFilterByTestTypeOrNoFilter() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", METRICS, "TT-01", FROM);
        diagnostic("ORD-0002", METRICS, "TT-02", FROM);
        assertAll(
                () -> assertEquals(List.of("ORD-0002"),
                        orderIds(service.getOwnOrdersInPeriod(METRICS, FROM, TO, "TT-02"))),
                () -> assertEquals(2, service.getOwnOrdersInPeriod(METRICS, FROM, TO, null).size()),
                () -> assertEquals(2, service.getOwnOrdersInPeriod(METRICS, FROM, TO, "").size()),
                () -> assertEquals(2, service.getOwnOrdersInPeriod(METRICS, FROM, TO, "   ").size()));
    }

    @Test
    @DisplayName("TC-C4P4-12 a physician without orders gets an empty list")
    void physicianWithoutOrdersGetsEmptyList() throws AccessDeniedException, ValidationException {
        assertTrue(service.getOwnOrdersInPeriod(METRICS, FROM, TO, null).isEmpty());
    }

    @Test
    @DisplayName("TC-C4P4-13 diagnostic and follow-up orders come with their needs in any state")
    void ownOrdersKeepDiagnosticAndFollowUpWithNeedsInAnyState() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", METRICS, "TT-01", FROM);
        followUp("ORD-0002", METRICS, "TT-02", TO);
        need("NEED-0001", "ORD-0001", FROM, SchedulingNeedStatus.PENDING);
        need("NEED-0002", "ORD-0002", TO, SchedulingNeedStatus.BOOKED);
        need("NEED-0003", "ORD-0002", TO, SchedulingNeedStatus.CANCELLED);
        List<OrderWithNeeds> found = service.getOwnOrdersInPeriod(METRICS, FROM, TO, null);
        assertAll(
                () -> assertEquals(List.of("ORD-0001", "ORD-0002"), orderIds(found)),
                () -> assertEquals(List.of("NEED-0001"), needIds(found.get(0))),
                () -> assertEquals(List.of("NEED-0002", "NEED-0003"), needIds(found.get(1))));
    }

    @Test
    @DisplayName("TC-C4P4-14 orders are sorted by date and id, and needs by due date and id")
    void ordersSortedByDateThenIdAndNeedsByDueDateThenId() throws AccessDeniedException, ValidationException {
        LocalDate next = FROM.plusDays(1);
        diagnostic("ORD-0002", METRICS, "TT-01", next);
        diagnostic("ORD-0001", METRICS, "TT-01", next);
        diagnostic("ORD-0003", METRICS, "TT-01", FROM);
        need("NEED-0002", "ORD-0001", FROM.plusDays(5), SchedulingNeedStatus.PENDING);
        need("NEED-0001", "ORD-0001", FROM.plusDays(3), SchedulingNeedStatus.PENDING);
        need("NEED-0004", "ORD-0001", FROM.plusDays(3), SchedulingNeedStatus.BOOKED);
        List<OrderWithNeeds> found = service.getOwnOrdersInPeriod(METRICS, FROM, TO, null);
        assertAll(
                () -> assertEquals(List.of("ORD-0003", "ORD-0001", "ORD-0002"), orderIds(found)),
                () -> assertEquals(List.of("NEED-0001", "NEED-0004", "NEED-0002"), needIds(found.get(1))));
    }

    @Test
    @DisplayName("TC-C4P4-15 a missing start or end date is rejected")
    void missingDatesAreRejected() {
        assertAll(
                () -> assertEquals(List.of(PERIOD_REQUIRED),
                        errorsOf(() -> service.getOwnOrdersInPeriod(METRICS, null, TO, null))),
                () -> assertEquals(List.of(PERIOD_REQUIRED),
                        errorsOf(() -> service.getOwnOrdersInPeriod(METRICS, FROM, null, null))));
    }

    @Test
    @DisplayName("TC-C4P4-16 an end date before the start date is rejected in both reads of periods")
    void endDateBeforeStartDateIsRejected() {
        assertAll(
                () -> assertEquals(List.of(END_BEFORE_START),
                        errorsOf(() -> service.getOwnOrdersInPeriod(METRICS, TO, FROM, null))),
                () -> assertEquals(List.of(END_BEFORE_START),
                        errorsOf(() -> service.countOrdersInPeriod(STATISTICS, TO, FROM))));
    }

    @Test
    @DisplayName("TC-C4P4-17 each known need maps to its order and unknown needs are left out")
    void needIdsMapToTheirOrderAndUnknownAreLeftOut() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", PHYSICIAN, "TT-01", FROM);
        need("NEED-0001", "ORD-0001", FROM, SchedulingNeedStatus.PENDING);
        Map<String, ClinicalOrder> found = service.getOrdersByNeedIds(REPORTS, List.of("NEED-0001", "NEED-9999"));
        assertAll(
                () -> assertEquals(1, found.size()),
                () -> assertSame(orders.findById("ORD-0001"), found.get("NEED-0001")),
                () -> assertNull(found.get("NEED-9999")));
    }

    @Test
    @DisplayName("TC-C4P4-25 a need whose order does not exist is left out")
    void needWhoseOrderDoesNotExistIsLeftOut() throws AccessDeniedException, ValidationException {
        need("NEED-0003", "ORD-GHOST", FROM, SchedulingNeedStatus.PENDING);
        Map<String, ClinicalOrder> found = service.getOrdersByNeedIds(REPORTS, List.of("NEED-0003"));
        assertTrue(found.isEmpty());
    }

    @Test
    @DisplayName("TC-C4P4-26 an unknown user is denied and the attempt is registered")
    void unknownUserIsDenied() {
        assertDenied("nobody", () -> service.getOwnOrdersInPeriod("nobody", FROM, TO, null));
    }

    @Test
    @DisplayName("TC-C4P4-18 an empty list of needs gives an empty map")
    void emptyNeedIdsGiveEmptyMap() throws AccessDeniedException, ValidationException {
        assertTrue(service.getOrdersByNeedIds(REPORTS, List.of()).isEmpty());
    }

    @Test
    @DisplayName("TC-C4P4-19 a null list of needs is rejected")
    void nullNeedIdsAreRejected() {
        assertEquals(List.of(NEEDS_REQUIRED), errorsOf(() -> service.getOrdersByNeedIds(REPORTS, null)));
    }

    @Test
    @DisplayName("TC-C4P4-20 two needs of the same order give the same order twice")
    void twoNeedsOfTheSameOrderGiveTheOrderTwice() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", PHYSICIAN, "TT-01", FROM);
        need("NEED-0001", "ORD-0001", FROM, SchedulingNeedStatus.PENDING);
        need("NEED-0002", "ORD-0001", FROM, SchedulingNeedStatus.BOOKED);
        Map<String, ClinicalOrder> found = service.getOrdersByNeedIds(REPORTS, List.of("NEED-0001", "NEED-0002"));
        assertAll(
                () -> assertEquals(2, found.size()),
                () -> assertSame(found.get("NEED-0001"), found.get("NEED-0002")));
    }

    @Test
    @DisplayName("TC-C4P4-21 the count includes every requester and both end days")
    void countIncludesEveryRequesterAndBothEndDays() throws AccessDeniedException, ValidationException {
        diagnostic("ORD-0001", PHYSICIAN, "TT-01", FROM.minusDays(1));
        diagnostic("ORD-0002", PHYSICIAN, "TT-01", FROM);
        diagnostic("ORD-0003", METRICS, "TT-01", TO);
        diagnostic("ORD-0004", METRICS, "TT-01", TO.plusDays(1));
        diagnostic("ORD-0005", METRICS, "TT-01", FROM.plusDays(1));
        assertEquals(3, service.countOrdersInPeriod(STATISTICS, FROM, TO));
    }

    @Test
    @DisplayName("TC-C4P4-22 the count is zero when there are no orders in the period")
    void countIsZeroWhenNoOrdersInPeriod() throws AccessDeniedException, ValidationException {
        assertEquals(0, service.countOrdersInPeriod(STATISTICS, FROM, TO));
    }
}
