package es.uclm.esi.iso2.server.orders.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OpenFollowUpSchedule;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.orders.persistence.InMemoryClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemorySchedulingNeedRepository;
import es.uclm.esi.iso2.server.orders.service.RecordingAuditRecorder.AuditEntry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link PatientFollowUpReadService} (C4 1.1.2, #320,
 * {@code doc/testing/test-cases/C4-patch-1.1.2-test-design.md}, TC4P-01..TC4P-17).
 */
@DisplayName("PatientFollowUpReadService")
class PatientFollowUpReadServiceTest {
    private static final String PATIENT_1 = "patient1";
    private static final String PHYSICIAN = "mgarcia";
    private static final String PORTAL_INACTIVE = "portalInactive";
    private static final String PORTAL_STAFF = "portalStaff";
    private static final String UNLINKED_PATIENT = "unlinkedPatient";
    private static final String BLANK_LINKED_PATIENT = "blankLinkedPatient";
    private static final String UNKNOWN = "nobody";

    private static final String PATIENT_ID_1 = "P-0001";
    private static final String PATIENT_ID_2 = "P-0002";
    private static final String DENIED = "ORDER_ACCESS_DENIED";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String LINKED_PATIENT_ERROR = "No patient record is linked to this user account";

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private TrackingOrderRepository orders;
    private TrackingNeedRepository needs;
    private FakePortalRoleManagementService roles;
    private RecordingAuditRecorder audit;
    private PatientFollowUpReadService service;

    @BeforeEach
    void setUp() {
        orders = new TrackingOrderRepository();
        needs = new TrackingNeedRepository();
        roles = new FakePortalRoleManagementService();
        audit = new RecordingAuditRecorder();
        service = new PatientFollowUpReadService(orders, needs, roles, audit, FIXED_CLOCK);
    }

    private static FollowUpOrder followUpOrder(String orderId, String patientId) {
        return new FollowUpOrder(orderId, patientId, "TT-02", PHYSICIAN,
                "Control of nodule", "Periodic check", TODAY.minusMonths(1), 6);
    }

    private static DiagnosticOrder diagnosticOrder(String orderId, String patientId) {
        return new DiagnosticOrder(orderId, patientId, "TT-01", PHYSICIAN,
                "Chest pain", "Rule out pneumonia", TODAY.minusDays(5), "PRIO-01");
    }

    private static SchedulingNeed need(String needId, String orderId, LocalDate dueDate, SchedulingNeedStatus status) {
        return new SchedulingNeed(needId, orderId, dueDate, status);
    }

    @Test
    @DisplayName("TC4P-01 denies active user without USE_PATIENT_PORTAL without reading roles")
    void deniesUserWithoutPortalPermissionWithoutReadingRoles() {
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));

        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> service.getOpenFollowUpSchedules(PHYSICIAN));

        assertAll(
                () -> assertEquals(PHYSICIAN, denied.getRequester()),
                () -> assertEquals(List.of(new AuditEntry(PHYSICIAN, DENIED, USE_PATIENT_PORTAL)), audit.entries()),
                () -> assertEquals(0, roles.rolesCalls),
                () -> assertEquals(0, roles.linkedPatientCalls),
                () -> assertEquals(0, orders.findByPatientCalls),
                () -> assertEquals(0, needs.findByOrderIdCalls));
    }

    @Test
    @DisplayName("TC4P-02 denies inactive patient with USE_PATIENT_PORTAL without reading roles")
    void deniesInactivePatientWithPortalPermissionWithoutReadingRoles() {
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));

        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> service.getOpenFollowUpSchedules(PORTAL_INACTIVE));

        assertAll(
                () -> assertEquals(PORTAL_INACTIVE, denied.getRequester()),
                () -> assertEquals(List.of(new AuditEntry(PORTAL_INACTIVE, DENIED, USE_PATIENT_PORTAL)),
                        audit.entries()),
                () -> assertEquals(0, roles.rolesCalls),
                () -> assertEquals(0, roles.linkedPatientCalls),
                () -> assertEquals(0, orders.findByPatientCalls),
                () -> assertEquals(0, needs.findByOrderIdCalls));
    }

    @Test
    @DisplayName("TC4P-03 denies unknown user without reading roles")
    void deniesUnknownUserWithoutReadingRoles() {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> service.getOpenFollowUpSchedules(UNKNOWN));

        assertAll(
                () -> assertEquals(UNKNOWN, denied.getRequester()),
                () -> assertEquals(List.of(new AuditEntry(UNKNOWN, DENIED, USE_PATIENT_PORTAL)), audit.entries()),
                () -> assertEquals(0, roles.rolesCalls),
                () -> assertEquals(0, roles.linkedPatientCalls),
                () -> assertEquals(0, orders.findByPatientCalls),
                () -> assertEquals(0, needs.findByOrderIdCalls));
    }

    @Test
    @DisplayName("TC4P-04 denies null requester without reading roles")
    void deniesNullRequesterWithoutReadingRoles() {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> service.getOpenFollowUpSchedules(null));

        assertAll(
                () -> assertNull(denied.getRequester()),
                () -> assertEquals(List.of(new AuditEntry(null, DENIED, USE_PATIENT_PORTAL)), audit.entries()),
                () -> assertEquals(0, roles.rolesCalls),
                () -> assertEquals(0, roles.linkedPatientCalls),
                () -> assertEquals(0, orders.findByPatientCalls),
                () -> assertEquals(0, needs.findByOrderIdCalls));
    }

    @Test
    @DisplayName("TC4P-05 denies active user with USE_PATIENT_PORTAL but without PATIENT role")
    void deniesActiveUserWithPortalPermissionButWithoutPatientRole() {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                () -> service.getOpenFollowUpSchedules(PORTAL_STAFF));

        assertAll(
                () -> assertEquals(PORTAL_STAFF, denied.getRequester()),
                () -> assertEquals(List.of(new AuditEntry(PORTAL_STAFF, DENIED, USE_PATIENT_PORTAL)), audit.entries()),
                () -> assertEquals(1, roles.rolesCalls),
                () -> assertEquals(0, roles.linkedPatientCalls),
                () -> assertEquals(0, orders.findByPatientCalls),
                () -> assertEquals(0, needs.findByOrderIdCalls));
    }

    @Test
    @DisplayName("TC4P-06 rejects patient account with null linked patient id")
    void rejectsPatientWithNullLinkedPatientId() {
        ValidationException validation = assertThrows(ValidationException.class,
                () -> service.getOpenFollowUpSchedules(UNLINKED_PATIENT));

        assertAll(
                () -> assertEquals(List.of(LINKED_PATIENT_ERROR), validation.getErrors()),
                () -> assertTrue(audit.entries().isEmpty()),
                () -> assertEquals(0, orders.findByPatientCalls),
                () -> assertEquals(0, needs.findByOrderIdCalls));
    }

    @Test
    @DisplayName("TC4P-07 rejects patient account with blank linked patient id")
    void rejectsPatientWithBlankLinkedPatientId() {
        ValidationException validation = assertThrows(ValidationException.class,
                () -> service.getOpenFollowUpSchedules(BLANK_LINKED_PATIENT));

        assertAll(
                () -> assertEquals(List.of(LINKED_PATIENT_ERROR), validation.getErrors()),
                () -> assertTrue(audit.entries().isEmpty()),
                () -> assertEquals(0, orders.findByPatientCalls),
                () -> assertEquals(0, needs.findByOrderIdCalls));
    }

    @Test
    @DisplayName("TC4P-08 returns empty list when linked patient has no clinical orders")
    void returnsEmptyListWhenPatientHasNoOrders() throws Exception {
        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertTrue(result.isEmpty()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-09 returns empty list when linked patient has only diagnostic orders")
    void returnsEmptyListWhenPatientHasOnlyDiagnosticOrders() throws Exception {
        orders.save(diagnosticOrder("ORD-0001", PATIENT_ID_1));
        needs.save(need("NEED-0001", "ORD-0001", TODAY, SchedulingNeedStatus.PENDING));

        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertTrue(result.isEmpty()),
                () -> assertEquals(0, needs.findByOrderIdCalls),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-10 returns follow-up order with empty openNeeds when order has no needs")
    void returnsFollowUpOrderWithEmptyOpenNeedsWhenOrderHasNoNeeds() throws Exception {
        FollowUpOrder order = followUpOrder("ORD-0001", PATIENT_ID_1);
        orders.save(order);

        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertEquals(1, result.size()),
                () -> assertEquals("ORD-0001", result.get(0).getOrder().getOrderId()),
                () -> assertNotNull(result.get(0).getOpenNeeds()),
                () -> assertTrue(result.get(0).getOpenNeeds().isEmpty()),
                () -> assertThrows(UnsupportedOperationException.class,
                        () -> result.get(0).getOpenNeeds().add(
                                need("NEED-9999", "ORD-0001", TODAY, SchedulingNeedStatus.PENDING))),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-11 returns follow-up order with empty openNeeds when all needs are overdue BOOKED")
    void returnsFollowUpOrderWithEmptyOpenNeedsWhenAllNeedsAreOverdueBooked() throws Exception {
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));
        needs.save(need("NEED-0001", "ORD-0001", TODAY.minusDays(1), SchedulingNeedStatus.BOOKED));

        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertEquals(1, result.size()),
                () -> assertEquals("ORD-0001", result.get(0).getOrder().getOrderId()),
                () -> assertTrue(result.get(0).getOpenNeeds().isEmpty()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-12 includes PENDING needs at past, today and future dates")
    void includesPendingNeedsAtPastTodayAndFutureDates() throws Exception {
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));
        needs.save(need("NEED-PAST", "ORD-0001", TODAY.minusDays(1), SchedulingNeedStatus.PENDING));
        needs.save(need("NEED-TODAY", "ORD-0001", TODAY, SchedulingNeedStatus.PENDING));
        needs.save(need("NEED-FUTURE", "ORD-0001", TODAY.plusDays(1), SchedulingNeedStatus.PENDING));

        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertEquals(1, result.size()),
                () -> assertEquals(List.of("NEED-PAST", "NEED-TODAY", "NEED-FUTURE"),
                        result.get(0).getOpenNeeds().stream().map(SchedulingNeed::getNeedId).toList()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-13 includes BOOKED needs due today or later and excludes overdue BOOKED needs")
    void includesBookedNeedsTodayAndFutureAndExcludesOverdueBooked() throws Exception {
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));
        needs.save(need("NEED-PAST", "ORD-0001", TODAY.minusDays(1), SchedulingNeedStatus.BOOKED));
        needs.save(need("NEED-TODAY", "ORD-0001", TODAY, SchedulingNeedStatus.BOOKED));
        needs.save(need("NEED-FUTURE", "ORD-0001", TODAY.plusDays(1), SchedulingNeedStatus.BOOKED));

        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertEquals(1, result.size()),
                () -> assertEquals(List.of("NEED-TODAY", "NEED-FUTURE"),
                        result.get(0).getOpenNeeds().stream().map(SchedulingNeed::getNeedId).toList()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-14 returns only the linked patient's follow-up orders")
    void returnsOnlyLinkedPatientsFollowUpOrders() throws Exception {
        orders.save(followUpOrder("ORD-P1", PATIENT_ID_1));
        orders.save(followUpOrder("ORD-P2", PATIENT_ID_2));
        orders.save(diagnosticOrder("ORD-DIAG-P1", PATIENT_ID_1));
        needs.save(need("NEED-P1", "ORD-P1", TODAY, SchedulingNeedStatus.PENDING));
        needs.save(need("NEED-P2", "ORD-P2", TODAY, SchedulingNeedStatus.PENDING));

        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertEquals(List.of("ORD-P1"),
                        result.stream().map(s -> s.getOrder().getOrderId()).toList()),
                () -> assertEquals(List.of("NEED-P1"),
                        result.get(0).getOpenNeeds().stream().map(SchedulingNeed::getNeedId).toList()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-15 preserves repository insertion order for orders and open needs")
    void preservesRepositoryInsertionOrderForOrdersAndOpenNeeds() throws Exception {
        orders.save(followUpOrder("ORD-0003", PATIENT_ID_1));
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));
        orders.save(followUpOrder("ORD-0002", PATIENT_ID_1));
        needs.save(need("NEED-0003", "ORD-0003", TODAY.plusDays(10), SchedulingNeedStatus.BOOKED));
        needs.save(need("NEED-0001", "ORD-0003", TODAY.minusDays(5), SchedulingNeedStatus.PENDING));
        needs.save(need("NEED-0002", "ORD-0003", TODAY, SchedulingNeedStatus.BOOKED));

        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertEquals(List.of("ORD-0003", "ORD-0001", "ORD-0002"),
                        result.stream().map(s -> s.getOrder().getOrderId()).toList()),
                () -> assertEquals(List.of("NEED-0003", "NEED-0001", "NEED-0002"),
                        result.get(0).getOpenNeeds().stream().map(SchedulingNeed::getNeedId).toList()),
                () -> assertThrows(UnsupportedOperationException.class,
                        () -> result.get(0).getOpenNeeds().add(
                                need("NEED-9999", "ORD-0003", TODAY, SchedulingNeedStatus.PENDING))),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-16 reads today once from the injected clock per invocation")
    void readsTodayOnceFromInjectedClockPerInvocation() throws Exception {
        AtomicInteger clockReads = new AtomicInteger();
        Clock countingClock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                clockReads.incrementAndGet();
                return FIXED_INSTANT;
            }
        };
        PatientFollowUpReadService timedService =
                new PatientFollowUpReadService(orders, needs, roles, audit, countingClock);
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));
        orders.save(followUpOrder("ORD-0002", PATIENT_ID_1));
        needs.save(need("NEED-0001", "ORD-0001", TODAY, SchedulingNeedStatus.BOOKED));
        needs.save(need("NEED-0002", "ORD-0002", TODAY.minusDays(1), SchedulingNeedStatus.PENDING));

        List<OpenFollowUpSchedule> result = timedService.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertEquals(1, clockReads.get()),
                () -> assertEquals(2, result.size()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4P-17 two-arg constructor uses empty in-memory repositories and system clock")
    void twoArgConstructorUsesEmptyRepositoriesAndSystemClock() throws Exception {
        PatientFollowUpReadService defaultService = new PatientFollowUpReadService(roles, audit);

        List<OpenFollowUpSchedule> result = defaultService.getOpenFollowUpSchedules(PATIENT_1);

        assertAll(
                () -> assertTrue(result.isEmpty()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    @Test
    @DisplayName("TC4Q-19 excludes CANCELLED needs at past, today and future dates")
    void excludesCancelledNeedsAtPastTodayAndFutureDates() throws Exception {
        // Arrange
        orders.save(followUpOrder("ORD-0001", PATIENT_ID_1));
        needs.save(need("NEED-PAST", "ORD-0001", TODAY.minusDays(1), SchedulingNeedStatus.CANCELLED));
        needs.save(need("NEED-TODAY", "ORD-0001", TODAY, SchedulingNeedStatus.CANCELLED));
        needs.save(need("NEED-FUTURE", "ORD-0001", TODAY.plusDays(1), SchedulingNeedStatus.CANCELLED));

        // Act
        List<OpenFollowUpSchedule> result = service.getOpenFollowUpSchedules(PATIENT_1);

        // Assert
        assertAll(
                () -> assertEquals(1, result.size()),
                () -> assertEquals("ORD-0001", result.get(0).getOrder().getOrderId()),
                () -> assertTrue(result.get(0).getOpenNeeds().isEmpty()),
                () -> assertTrue(audit.entries().isEmpty()));
    }

    /** In-memory order repository that counts reads by patient id. */
    private static final class TrackingOrderRepository extends InMemoryClinicalOrderRepository {
        private int findByPatientCalls;

        @Override
        public List<ClinicalOrder> findByPatient(String patientId) {
            findByPatientCalls++;
            return super.findByPatient(patientId);
        }
    }

    /** In-memory need repository that counts reads by order id. */
    private static final class TrackingNeedRepository extends InMemorySchedulingNeedRepository {
        private int findByOrderIdCalls;

        @Override
        public List<SchedulingNeed> findByOrderId(String orderId) {
            findByOrderIdCalls++;
            return super.findByOrderId(orderId);
        }
    }

    /**
     * Hand-written {@link IRoleManagementService} fake supporting permissions, roles and linked patients for C4 1.1.2.
     */
    private static final class FakePortalRoleManagementService implements IRoleManagementService {
        private static final Permission PORTAL_PERMISSION =
                new Permission(USE_PATIENT_PORTAL, "Use the patient portal");
        private static final Permission ORDER_PERMISSION =
                new Permission("ORDER_PROCEDURES", "Order procedures");
        private static final Role PATIENT_ROLE = new Role("PATIENT", "Patient", "Patient portal user");
        private static final Role PHYSICIAN_ROLE = new Role("PHYSICIAN", "Physician", "Ordering physician");

        private static final List<UserAccount> USERS = List.of(
                new UserAccount(PATIENT_1, "Ana López", "ana@sescam.test", true, List.of(PATIENT_ROLE), PATIENT_ID_1),
                new UserAccount(PHYSICIAN, "Miguel García", "mgarcia@sescam.test", true, List.of(PHYSICIAN_ROLE)),
                new UserAccount(PORTAL_INACTIVE, "Inactive Patient", "inactive@sescam.test", false,
                        List.of(PATIENT_ROLE), PATIENT_ID_1),
                new UserAccount(PORTAL_STAFF, "Portal Staff", "staff@sescam.test", true,
                        List.of(PHYSICIAN_ROLE), PATIENT_ID_1),
                new UserAccount(UNLINKED_PATIENT, "Unlinked Patient", "unlinked@sescam.test", true,
                        List.of(PATIENT_ROLE), null),
                new UserAccount(BLANK_LINKED_PATIENT, "Blank Linked", "blank@sescam.test", true,
                        List.of(PATIENT_ROLE), "   "));

        private static final Map<String, List<Permission>> PERMISSIONS = Map.of(
                PATIENT_1, List.of(PORTAL_PERMISSION),
                PHYSICIAN, List.of(ORDER_PERMISSION),
                PORTAL_INACTIVE, List.of(PORTAL_PERMISSION),
                PORTAL_STAFF, List.of(PORTAL_PERMISSION),
                UNLINKED_PATIENT, List.of(PORTAL_PERMISSION),
                BLANK_LINKED_PATIENT, List.of(PORTAL_PERMISSION));

        private int rolesCalls;
        private int linkedPatientCalls;

        @Override
        public List<UserAccount> getUsers() {
            return USERS;
        }

        @Override
        public List<Permission> getPermissions(String username) {
            return PERMISSIONS.getOrDefault(username, List.of());
        }

        @Override
        public List<Role> getRoles(String username) {
            rolesCalls++;
            return USERS.stream()
                    .filter(u -> u.getUsername().equals(username))
                    .findFirst()
                    .map(UserAccount::getRoles)
                    .orElse(List.of());
        }

        @Override
        public String getLinkedPatientId(String username) {
            linkedPatientCalls++;
            return IRoleManagementService.super.getLinkedPatientId(username);
        }

        @Override
        public List<Permission> getAvailablePermissions() {
            throw new UnsupportedOperationException("Not used by C4");
        }

        @Override
        public List<Role> getAvailableRoles() {
            throw new UnsupportedOperationException("Not used by C4");
        }

        @Override
        public void assignRole(String requester, Role role, UserAccount user) throws AccessDeniedException {
            throw new UnsupportedOperationException("Not used by C4");
        }

        @Override
        public void revokeRole(String requester, Role role, UserAccount user) throws AccessDeniedException {
            throw new UnsupportedOperationException("Not used by C4");
        }

        @Override
        public void assignPermission(String requester, Role role, Permission permission) throws AccessDeniedException {
            throw new UnsupportedOperationException("Not used by C4");
        }

        @Override
        public void revokePermission(String requester, Role role, Permission permission) throws AccessDeniedException {
            throw new UnsupportedOperationException("Not used by C4");
        }
    }
}
