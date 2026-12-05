package es.uclm.esi.iso2.server.orders.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderFulfilmentStatus;
import es.uclm.esi.iso2.common.orders.domain.OrderTrackingEntry;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.orders.persistence.InMemoryClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemorySchedulingNeedRepository;
import es.uclm.esi.iso2.server.orders.service.RecordingAuditRecorder.AuditEntry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link OrderTrackingService} (UC08, C4 1.2.0, {@code doc/testing/test-cases/UC08-test-design.md},
 * TC08S-01..TC08S-21).
 */
@DisplayName("OrderTrackingService")
class OrderTrackingServiceTest {
    private static final String DOC1 = "mgarcia"; // active physician with ORDER_PROCEDURES
    private static final String DOC2 = "pnavarro"; // owns the foreign orders of the tests
    private static final String NO_PERMISSION = "jfernandez"; // active user without ORDER_PROCEDURES
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String DENIED = "ORDER_ACCESS_DENIED";
    private static final String OWN_ORDERS_ACCESSED = "OWN_ORDERS_ACCESSED";
    private static final String EXECUTION_SCHEDULES_ACCESSED = "EXECUTION_SCHEDULES_ACCESSED";
    private static final String NOT_FOUND = "Order not found.";

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private CountingOrderRepository orders;
    private InMemorySchedulingNeedRepository needs;
    private FakeAppointmentReadService appointments;
    private FakeExecutionStatusReadService reports;
    private FakePatientService patients;
    private FakeSystemParameterService parameters;
    private FakeAppointmentService schedules;
    private FakeRoleManagementService roles;
    private RecordingAuditRecorder audit;
    private OrderTrackingService service;

    @BeforeEach
    void setUp() {
        orders = new CountingOrderRepository();
        needs = new InMemorySchedulingNeedRepository();
        appointments = new FakeAppointmentReadService();
        reports = new FakeExecutionStatusReadService();
        patients = new FakePatientService();
        parameters = new FakeSystemParameterService();
        schedules = new FakeAppointmentService();
        roles = new FakeRoleManagementService();
        audit = new RecordingAuditRecorder();
        service = new OrderTrackingService(orders, needs, appointments, reports, patients, parameters, schedules,
                roles, audit, FIXED_CLOCK);
    }

    @Test
    @DisplayName("TC08S-01 getOwnOrders returns only the 5 orders of the physician, newest first")
    void tc08s01_ownOrdersOnlyNewestFirst() throws Exception {
        seedDoc1Orders();

        List<OrderTrackingEntry> entries = service.getOwnOrders(DOC1);

        assertEquals(List.of("ORD-1", "ORD-2", "ORD-3", "ORD-4", "ORD-5"), orderIds(entries));
    }

    @Test
    @DisplayName("TC08S-02 getOwnOrders without orders returns an empty list and still records the audit")
    void tc08s02_noOrdersEmptyListAndAudit() throws Exception {
        List<OrderTrackingEntry> entries = service.getOwnOrders(DOC1);

        assertTrue(entries.isEmpty());
        assertTrue(audit.entries().contains(new AuditEntry(DOC1, OWN_ORDERS_ACCESSED, "USER:" + DOC1)));
    }

    @Test
    @DisplayName("TC08S-03 getOwnOrders never returns the orders of another physician")
    void tc08s03_foreignOrdersNeverReturned() throws Exception {
        seedDoc1Orders();
        addOrder("ORD-9", "P-0002", "TT-01", DOC2, LocalDate.of(2026, 11, 28), "NEED-9",
                SchedulingNeedStatus.PENDING);

        List<OrderTrackingEntry> entries = service.getOwnOrders(DOC1);

        assertFalse(orderIds(entries).contains("ORD-9"));
    }

    @Test
    @DisplayName("TC08S-04 an order whose need is pending shows PENDING_SCHEDULING")
    void tc08s04_pendingNeedIsPendingScheduling() throws Exception {
        seedDoc1Orders();

        assertEquals(OrderFulfilmentStatus.PENDING_SCHEDULING, statusOf("ORD-1"));
    }

    @Test
    @DisplayName("TC08S-05 an order booked with an active appointment shows BOOKED")
    void tc08s05_bookedWithActiveAppointmentIsBooked() throws Exception {
        seedDoc1Orders();

        assertEquals(OrderFulfilmentStatus.BOOKED, statusOf("ORD-2"));
    }

    @Test
    @DisplayName("TC08S-06 a booked need without an active appointment shows PENDING_SCHEDULING")
    void tc08s06_bookedWithoutActiveAppointmentIsPendingScheduling() throws Exception {
        addOrder("ORD-6", "P-0001", "TT-01", DOC1, LocalDate.of(2026, 11, 25), "NEED-6",
                SchedulingNeedStatus.BOOKED);

        assertEquals(OrderFulfilmentStatus.PENDING_SCHEDULING, statusOf("ORD-6"));
    }

    @Test
    @DisplayName("TC08S-07 an executed appointment with a draft report, or without report, shows EXECUTED")
    void tc08s07_executedWithoutValidatedReportIsExecuted() throws Exception {
        seedDoc1Orders();
        addOrder("ORD-7", "P-0001", "TT-01", DOC1, LocalDate.of(2026, 11, 2), "NEED-7",
                SchedulingNeedStatus.BOOKED);
        appointments.activeFor("NEED-7", appointment("APP-7", "NEED-7", AppointmentStatus.EXECUTED));

        assertAll(
                () -> assertEquals(OrderFulfilmentStatus.EXECUTED, statusOf("ORD-4")),
                () -> assertEquals(OrderFulfilmentStatus.EXECUTED, statusOf("ORD-7")));
    }

    @Test
    @DisplayName("TC08S-08 an executed appointment with a validated report shows REPORT_VALIDATED")
    void tc08s08_validatedReportIsReportValidated() throws Exception {
        seedDoc1Orders();

        assertEquals(OrderFulfilmentStatus.REPORT_VALIDATED, statusOf("ORD-3"));
    }

    @Test
    @DisplayName("TC08S-09 a cancelled need shows CANCELLED")
    void tc08s09_cancelledNeedIsCancelled() throws Exception {
        seedDoc1Orders();

        assertEquals(OrderFulfilmentStatus.CANCELLED, statusOf("ORD-5"));
    }

    @Test
    @DisplayName("TC08S-10 getOwnOrders without ORDER_PROCEDURES is denied, audited and does not read the orders")
    void tc08s10_withoutPermissionDeniedAndNoRead() {
        seedDoc1Orders();
        orders.resetReads();

        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> service.getOwnOrders(NO_PERMISSION));

        assertAll(
                () -> assertNotNull(denied),
                () -> assertTrue(audit.entries().contains(new AuditEntry(NO_PERMISSION, DENIED, ORDER_PROCEDURES))),
                () -> assertEquals(0, orders.findByRequesterCalls()));
    }

    @Test
    @DisplayName("TC08S-11 getOwnOrders with a null or blank requester is denied")
    void tc08s11_nullOrBlankRequesterIsDenied() {
        assertThrows(AccessDeniedException.class, () -> service.getOwnOrders(null));
        assertThrows(AccessDeniedException.class, () -> service.getOwnOrders(" "));
    }

    @Test
    @DisplayName("TC08S-12 getOwnOrders records one audit entry whose target holds no clinical text")
    void tc08s12_successAuditsOnceWithoutClinicalText() throws Exception {
        seedDoc1Orders();
        audit.clear();

        service.getOwnOrders(DOC1);

        assertEquals(List.of(new AuditEntry(DOC1, OWN_ORDERS_ACCESSED, "USER:" + DOC1)), audit.entries());
    }

    @Test
    @DisplayName("TC08S-13 getExecutionSchedules returns the 3 free slots and asks C5 for the 30 days from today")
    void tc08s13_freeSlotsOfOwnOrderForThirtyDays() throws Exception {
        seedDoc1Orders();
        schedules.setFreeSlots(List.of(slot(1), slot(2), slot(3)));

        List<TimeSlot> result = service.getExecutionSchedules(DOC1, "ORD-1");

        assertAll(
                () -> assertEquals(3, result.size()),
                () -> assertEquals("TT-01", schedules.lastTestTypeId()),
                () -> assertEquals(TODAY, schedules.lastFromDate()),
                () -> assertEquals(TODAY.plusDays(30), schedules.lastToDate()));
    }

    @Test
    @DisplayName("TC08S-14 getExecutionSchedules without free slots returns an empty list and records the audit")
    void tc08s14_noFreeSlotsEmptyListAndAudit() throws Exception {
        seedDoc1Orders();
        schedules.setFreeSlots(List.of());

        List<TimeSlot> result = service.getExecutionSchedules(DOC1, "ORD-1");

        assertAll(
                () -> assertTrue(result.isEmpty()),
                () -> assertTrue(audit.entries().contains(
                        new AuditEntry(DOC1, EXECUTION_SCHEDULES_ACCESSED, "ORDER:ORD-1"))));
    }

    @Test
    @DisplayName("TC08S-15 getExecutionSchedules with a null, blank or missing order id says Order not found.")
    void tc08s15_nullBlankOrMissingOrderIdNotFound() {
        seedDoc1Orders();

        for (String orderId : new String[] {null, "", "   ", "ORD-999"}) {
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.getExecutionSchedules(DOC1, orderId));
            assertEquals(List.of(NOT_FOUND), error.getErrors());
        }
    }

    @Test
    @DisplayName("TC08S-16 getExecutionSchedules for an order of another physician says Order not found.")
    void tc08s16_foreignOrderSaysNotFound() {
        addOrder("ORD-9", "P-0002", "TT-01", DOC2, LocalDate.of(2026, 11, 28), "NEED-9",
                SchedulingNeedStatus.PENDING);

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.getExecutionSchedules(DOC1, "ORD-9"));

        assertEquals(List.of(NOT_FOUND), error.getErrors());
    }

    @Test
    @DisplayName("TC08S-17 getExecutionSchedules of a deactivated test type gives its message and no slots")
    void tc08s17_deactivatedTestTypeGivesMessageAndNoSlots() {
        addOrder("ORD-8", "P-0001", "TT-03", DOC1, LocalDate.of(2026, 11, 15), "NEED-8",
                SchedulingNeedStatus.PENDING);

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.getExecutionSchedules(DOC1, "ORD-8"));

        assertAll(
                () -> assertTrue(String.join(" ", error.getErrors()).contains("no longer active")),
                () -> assertEquals(0, schedules.freeSlotCalls()));
    }

    @Test
    @DisplayName("TC08S-18 getExecutionSchedules without ORDER_PROCEDURES is denied, audited and does not call C5")
    void tc08s18_withoutPermissionDeniedAndNoC5Call() {
        seedDoc1Orders();

        assertThrows(AccessDeniedException.class, () -> service.getExecutionSchedules(NO_PERMISSION, "ORD-1"));

        assertAll(
                () -> assertTrue(audit.entries().contains(new AuditEntry(NO_PERMISSION, DENIED, ORDER_PROCEDURES))),
                () -> assertEquals(0, schedules.freeSlotCalls()));
    }

    @Test
    @DisplayName("TC08S-19 getExecutionSchedules records the audit with the order id as target")
    void tc08s19_successAuditsWithOrderIdAsTarget() throws Exception {
        seedDoc1Orders();
        schedules.setFreeSlots(List.of(slot(1)));
        audit.clear();

        service.getExecutionSchedules(DOC1, "ORD-1");

        assertEquals(List.of(new AuditEntry(DOC1, EXECUTION_SCHEDULES_ACCESSED, "ORDER:ORD-1")), audit.entries());
    }

    @Test
    @DisplayName("TC08S-20 when C5 denies the free slots read, the access denied is not shown as an empty list")
    void tc08s20_c5DenialIsNotAnEmptyList() {
        seedDoc1Orders();
        schedules.deny(new AccessDeniedException(DOC1));

        assertThrows(AccessDeniedException.class, () -> service.getExecutionSchedules(DOC1, "ORD-1"));
    }

    @Test
    @DisplayName("TC08S-21 entries of the same date come with the nearest due date first")
    void tc08s21_sameDateOrdersByDueDate() throws Exception {
        addOrder("ORD-9", "P-0001", "TT-01", DOC1, LocalDate.of(2026, 11, 28), "NEED-9",
                SchedulingNeedStatus.PENDING);
        needs.save(new SchedulingNeed("NEED-9B", "ORD-9", LocalDate.of(2026, 12, 5), SchedulingNeedStatus.PENDING));

        List<OrderTrackingEntry> entries = service.getOwnOrders(DOC1);

        assertEquals(List.of(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 28)),
                entries.stream().map(OrderTrackingEntry::getDueDate).toList());
    }

    /** Seeds the orders O1..O5 of the physician DOC1 (table of the UC08 test design). */
    private void seedDoc1Orders() {
        addOrder("ORD-1", "P-0001", "TT-01", DOC1, LocalDate.of(2026, 12, 1), "NEED-1",
                SchedulingNeedStatus.PENDING);
        addOrder("ORD-2", "P-0002", "TT-02", DOC1, LocalDate.of(2026, 11, 20), "NEED-2",
                SchedulingNeedStatus.BOOKED);
        appointments.activeFor("NEED-2", appointment("APP-2", "NEED-2", AppointmentStatus.BOOKED));
        addOrder("ORD-3", "P-0003", "TT-01", DOC1, LocalDate.of(2026, 11, 10), "NEED-3",
                SchedulingNeedStatus.BOOKED);
        appointments.activeFor("NEED-3", appointment("APP-3", "NEED-3", AppointmentStatus.EXECUTED));
        reports.reportFor("APP-3", ReportStatus.VALIDATED);
        addOrder("ORD-4", "P-0001", "TT-02", DOC1, LocalDate.of(2026, 11, 5), "NEED-4",
                SchedulingNeedStatus.BOOKED);
        appointments.activeFor("NEED-4", appointment("APP-4", "NEED-4", AppointmentStatus.EXECUTED));
        reports.reportFor("APP-4", ReportStatus.DRAFT);
        addOrder("ORD-5", "P-0004", "TT-01", DOC1, LocalDate.of(2026, 10, 20), "NEED-5",
                SchedulingNeedStatus.CANCELLED);
    }

    /** Saves an order with one scheduling need; the due date is 30 days after the creation date. */
    private void addOrder(String orderId, String patientId, String testTypeId, String requester,
            LocalDate creationDate, String needId, SchedulingNeedStatus status) {
        ClinicalOrder order = new DiagnosticOrder(orderId, patientId, testTypeId, requester, "Cough", "Check",
                creationDate, "ROUTINE");
        orders.save(order);
        needs.save(new SchedulingNeed(needId, orderId, creationDate.plusDays(30), status));
    }

    private static Appointment appointment(String appointmentId, String needId, AppointmentStatus status) {
        LocalDateTime start = LocalDateTime.of(2026, 12, 10, 10, 0);
        return new Appointment(appointmentId, needId, "P-0001", "TT-01", "Room 1", DOC1, start,
                start.plusMinutes(10), status);
    }

    private static TimeSlot slot(int hour) {
        LocalDateTime start = LocalDateTime.of(2026, 12, 2, hour, 0);
        return new TimeSlot("Room 1", start, start.plusMinutes(10));
    }

    private OrderFulfilmentStatus statusOf(String orderId) throws Exception {
        return service.getOwnOrders(DOC1).stream()
                .filter(entry -> entry.getOrderId().equals(orderId))
                .findFirst()
                .orElseThrow()
                .getStatus();
    }

    private static List<String> orderIds(List<OrderTrackingEntry> entries) {
        return entries.stream().map(OrderTrackingEntry::getOrderId).toList();
    }

    /** The in-memory order repository, but it counts the reads by requester (to check that none was made). */
    private static final class CountingOrderRepository extends InMemoryClinicalOrderRepository {
        private int findByRequesterCalls;

        @Override
        public List<ClinicalOrder> findByRequester(String requester) {
            findByRequesterCalls++;
            return super.findByRequester(requester);
        }

        int findByRequesterCalls() {
            return findByRequesterCalls;
        }

        void resetReads() {
            findByRequesterCalls = 0;
        }
    }
}
