package es.uclm.esi.iso2.server.statistics.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.domain.AuditActivitySummary;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.patients.domain.PatientCounts;
import es.uclm.esi.iso2.common.reports.domain.ExecutionStatistics;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.GlobalStatisticsReport;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.Audit;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.AuditLog;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeAppointments;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeAuditReads;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeExecution;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeOrders;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakePatients;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link GlobalStatisticsService}, from the cases TC21S of UC21-server-test-design.md. */
class GlobalStatisticsServiceTest {
    private static final String ADMIN = "admin";
    private static final String PERMISSION = "GENERATE_STATISTICS";
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);
    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 11, 10, 9, 0);

    private AuditLog audit;
    private FakePatients patients;
    private FakeOrders orders;
    private FakeAppointments appointments;
    private FakeExecution executions;
    private FakeAuditReads auditReads;
    private GlobalStatisticsService service;

    @BeforeEach
    void setUp() {
        audit = new AuditLog();
        patients = new FakePatients();
        orders = new FakeOrders();
        appointments = new FakeAppointments();
        executions = new FakeExecution();
        auditReads = new FakeAuditReads();
        service = new GlobalStatisticsService(TestSupport.roles(ADMIN + ":" + PERMISSION), audit, patients, orders,
                appointments, executions, auditReads);
        patients.counts = new PatientCounts(7, 3);
        orders.count = 12;
        appointments.statusCounts = Map.of(AppointmentStatus.BOOKED, 5, AppointmentStatus.EXECUTED, 3,
                AppointmentStatus.CANCELLED, 2);
        executions.statistics = new ExecutionStatistics(4, 3);
        auditReads.entries = standardEntries();
    }

    private static AuditActivitySummary entry(String action, String... roles) {
        return new AuditActivitySummary(WHEN, action, List.of(roles));
    }

    /** 5 LOGIN_OK [ADMIN], 2 LOGIN_FAILED without roles, 3 ORDER_CREATED [PHYSICIAN], 1 ORDER_CREATED [ADMIN, PHYSICIAN]. */
    private static List<AuditActivitySummary> standardEntries() {
        List<AuditActivitySummary> entries = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            entries.add(entry("LOGIN_OK", "ADMIN"));
        }
        for (int i = 0; i < 2; i++) {
            entries.add(entry("LOGIN_FAILED"));
        }
        for (int i = 0; i < 3; i++) {
            entries.add(entry("ORDER_CREATED", "PHYSICIAN"));
        }
        entries.add(entry("ORDER_CREATED", "ADMIN", "PHYSICIAN"));
        return entries;
    }

    @Test
    @DisplayName("TC21S-01 builds the report with the numbers of the other components")
    void buildsTheReport() throws Exception {
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertEquals(FROM, report.getFromDate()),
                () -> assertEquals(TO, report.getToDate()),
                () -> assertEquals(7, report.getActivePatients()),
                () -> assertEquals(3, report.getInactivePatients()),
                () -> assertEquals(12, report.getOrdersCreated()),
                () -> assertEquals(5, report.getAppointmentsByStatus().get(AppointmentStatus.BOOKED)),
                () -> assertEquals(3, report.getAppointmentsByStatus().get(AppointmentStatus.EXECUTED)),
                () -> assertEquals(2, report.getAppointmentsByStatus().get(AppointmentStatus.CANCELLED)),
                () -> assertEquals(4, report.getPerformedProcedures()),
                () -> assertEquals(3, report.getValidatedReports()));
    }

    @Test
    @DisplayName("TC21S-02 denies a user without permission, audits it and reads nothing")
    void deniesWithoutPermission() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.generateGlobalStatistics("staff", FROM, TO));
        assertAll(
                () -> assertEquals("staff", ex.getRequester()),
                () -> assertEquals(List.of(new Audit("staff", "ACCESS_DENIED", PERMISSION)), audit.entries),
                () -> assertTrue(patients.calls.isEmpty()),
                () -> assertTrue(orders.calls.isEmpty()),
                () -> assertTrue(appointments.calls.isEmpty()),
                () -> assertTrue(executions.calls.isEmpty()),
                () -> assertTrue(auditReads.calls.isEmpty()));
    }

    @Test
    @DisplayName("TC21S-03 denies a null or blank requester and checks the permission before the dates")
    void deniesNullBlankAndChecksPermissionFirst() {
        assertThrows(AccessDeniedException.class, () -> service.generateGlobalStatistics(null, FROM, TO));
        assertThrows(AccessDeniedException.class, () -> service.generateGlobalStatistics("  ", FROM, TO));
        assertThrows(AccessDeniedException.class, () -> service.generateGlobalStatistics("staff", null, null));
    }

    @Test
    @DisplayName("TC21S-04 rejects a missing date with 'The period is required.' and reads nothing")
    void rejectsMissingDate() {
        ValidationException noFrom = assertThrows(ValidationException.class,
                () -> service.generateGlobalStatistics(ADMIN, null, TO));
        ValidationException noTo = assertThrows(ValidationException.class,
                () -> service.generateGlobalStatistics(ADMIN, FROM, null));
        assertAll(
                () -> assertEquals(List.of("The period is required."), noFrom.getErrors()),
                () -> assertEquals(List.of("The period is required."), noTo.getErrors()),
                () -> assertTrue(patients.calls.isEmpty()),
                () -> assertTrue(audit.entries.isEmpty()));
    }

    @Test
    @DisplayName("TC21S-05 rejects an end date before the start date")
    void rejectsReversedPeriod() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.generateGlobalStatistics(ADMIN, TO, FROM));
        assertEquals(List.of("The end date cannot be before the start date."), ex.getErrors());
    }

    @Test
    @DisplayName("TC21S-06 accepts a period of one day")
    void acceptsOneDayPeriod() throws Exception {
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, FROM);
        assertAll(
                () -> assertEquals(FROM, report.getFromDate()),
                () -> assertEquals(FROM, report.getToDate()));
    }

    @Test
    @DisplayName("TC21S-07 calls each of the five reads once with the requester and the period received")
    void callsEachReadOnce() throws Exception {
        service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertEquals(List.of("countPatients:admin"), patients.calls),
                () -> assertEquals(List.of("countOrdersInPeriod:admin:2026-11-01:2026-11-30"), orders.calls),
                () -> assertEquals(List.of("countAppointmentsByStatus:admin:2026-11-01:2026-11-30"),
                        appointments.calls),
                () -> assertEquals(List.of("getExecutionStatistics:admin:2026-11-01:2026-11-30"), executions.calls),
                () -> assertEquals(List.of("getAuditEntriesForStatistics:admin:2026-11-01:2026-11-30"),
                        auditReads.calls));
    }

    @Test
    @DisplayName("TC21S-08 counts the successful and the failed logins")
    void countsLogins() throws Exception {
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertEquals(5, report.getLogins()),
                () -> assertEquals(2, report.getFailedLogins()));
    }

    @Test
    @DisplayName("TC21S-09 counts every entry by its action, logins included")
    void countsActionsByType() throws Exception {
        Map<String, Integer> byType = service.generateGlobalStatistics(ADMIN, FROM, TO).getActionsByType();
        assertEquals(Map.of("LOGIN_OK", 5, "ORDER_CREATED", 4, "LOGIN_FAILED", 2), byType);
    }

    @Test
    @DisplayName("TC21S-10 an author with two roles counts once under each role")
    void authorWithTwoRolesCountsUnderBoth() throws Exception {
        Map<String, Integer> byRole = service.generateGlobalStatistics(ADMIN, FROM, TO).getActionsByRole();
        assertAll(
                () -> assertEquals(6, byRole.get("ADMIN")),
                () -> assertEquals(4, byRole.get("PHYSICIAN")));
    }

    @Test
    @DisplayName("TC21S-11 an author without roles counts under UNKNOWN")
    void authorWithoutRolesIsUnknown() throws Exception {
        assertEquals(2, service.generateGlobalStatistics(ADMIN, FROM, TO).getActionsByRole().get("UNKNOWN"));
    }

    @Test
    @DisplayName("TC21S-12 the maps are sorted by count (highest first) and then by name")
    void mapsAreSorted() throws Exception {
        List<AuditActivitySummary> entries = new ArrayList<>(standardEntries());
        entries.add(entry("ORDER_UPDATED", "ADMIN"));
        entries.add(entry("ORDER_UPDATED", "ADMIN"));
        entries.add(entry("ACCESS_DENIED", "ADMIN"));
        entries.add(entry("ACCESS_DENIED", "ADMIN"));
        auditReads.entries = entries;
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertEquals(List.of("LOGIN_OK", "ORDER_CREATED", "ACCESS_DENIED", "LOGIN_FAILED",
                        "ORDER_UPDATED"), new ArrayList<>(report.getActionsByType().keySet())),
                () -> assertEquals(List.of("ADMIN", "PHYSICIAN", "UNKNOWN"),
                        new ArrayList<>(report.getActionsByRole().keySet())));
    }

    @Test
    @DisplayName("TC21S-13 without audit entries the maps are empty and the logins are 0")
    void noAuditEntries() throws Exception {
        auditReads.entries = List.of();
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertTrue(report.getActionsByRole().isEmpty()),
                () -> assertTrue(report.getActionsByType().isEmpty()),
                () -> assertEquals(0, report.getLogins()),
                () -> assertEquals(0, report.getFailedLogins()));
    }

    @Test
    @DisplayName("TC21S-14 a status without appointments does not break the report")
    void missingStatusIsNotAnError() throws Exception {
        appointments.statusCounts = Map.of(AppointmentStatus.BOOKED, 5);
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertEquals(5, report.getAppointmentsByStatus().get(AppointmentStatus.BOOKED)),
                () -> assertEquals(0, report.getAppointmentsByStatus().getOrDefault(AppointmentStatus.EXECUTED, 0)));
    }

    private void everythingToZero() {
        patients.counts = new PatientCounts(0, 0);
        orders.count = 0;
        appointments.statusCounts = Map.of();
        executions.statistics = new ExecutionStatistics(0, 0);
        auditReads.entries = List.of();
    }

    @Test
    @DisplayName("TC21S-15 with everything at zero there is no activity, and the generation is still audited")
    void noActivity() throws Exception {
        everythingToZero();
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertFalse(report.hasActivity()),
                () -> assertEquals(1, audit.entries.size()));
    }

    @Test
    @DisplayName("TC21S-16 patients alone are not activity")
    void patientsAreNotActivity() throws Exception {
        everythingToZero();
        patients.counts = new PatientCounts(7, 3);
        assertFalse(service.generateGlobalStatistics(ADMIN, FROM, TO).hasActivity());
    }

    @Test
    @DisplayName("TC21S-17 a single failed login is activity")
    void failedLoginIsActivity() throws Exception {
        everythingToZero();
        auditReads.entries = List.of(entry("LOGIN_FAILED"));
        assertTrue(service.generateGlobalStatistics(ADMIN, FROM, TO).hasActivity());
    }

    @Test
    @DisplayName("TC21S-18 audits GLOBAL_STATISTICS_GENERATED with the period, after the reads")
    void auditsTheGeneration() throws Exception {
        GlobalStatisticsReport report = service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertEquals(List.of(new Audit(ADMIN, "GLOBAL_STATISTICS_GENERATED",
                        "PERIOD:2026-11-01..2026-11-30")), audit.entries),
                () -> assertFalse(report.getActionsByType().containsKey("GLOBAL_STATISTICS_GENERATED")));
    }

    @Test
    @DisplayName("TC21S-19 an unexpected error of a read propagates and nothing is audited as generated")
    void unexpectedErrorPropagates() {
        patients.failure = new IllegalStateException("C3 is down");
        assertThrows(IllegalStateException.class, () -> service.generateGlobalStatistics(ADMIN, FROM, TO));
        assertTrue(audit.entries.isEmpty());
    }

    @Test
    @DisplayName("TC21S-20 does not read waiting time or occupancy data (no schedules, no order lookups)")
    void doesNotUseWaitingTimeOrOccupancy() throws Exception {
        service.generateGlobalStatistics(ADMIN, FROM, TO);
        assertAll(
                () -> assertEquals(1, orders.calls.size()),
                () -> assertTrue(orders.calls.get(0).startsWith("countOrdersInPeriod")),
                () -> assertEquals(1, appointments.calls.size()),
                () -> assertTrue(appointments.calls.get(0).startsWith("countAppointmentsByStatus")));
    }
}
