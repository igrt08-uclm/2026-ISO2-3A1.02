package es.uclm.esi.iso2.server.reports.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.reports.contracts.IReportNoticeReader;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ExecutionStatistics;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ValidatedReportRef;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryAddendumRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryDiagnosticReportRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryProcedureExecutionRepository;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Exercises the reads of patch C7 1.1.2 (#351): status for UC08, statistics for UC21 and notices for UC02. */
class DiagnosticReportReadsServiceTest {
    private static final String P1 = "p1";
    private static final String P2 = "p2";
    private static final String STAFF = "staff";
    private static final String NOBODY = "nobody";
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String GENERATE_STATISTICS = "GENERATE_STATISTICS";
    private static final String WRITE_REPORTS = "WRITE_REPORTS";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T10:15:30Z"), ZoneOffset.UTC);
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);

    private final List<Audit> audit = new ArrayList<>();
    private final List<Check> permissionChecks = new ArrayList<>();

    private final InMemoryProcedureExecutionRepository executions = new InMemoryProcedureExecutionRepository();
    private final InMemoryDiagnosticReportRepository reports = new InMemoryDiagnosticReportRepository();

    private final IRoleManagementService c1Roles = doubleOf(IRoleManagementService.class, (proxy, method, args) -> {
        if (!method.getName().equals("hasPermission")) {
            throw new AssertionError("Unexpected C1 role call: " + method.getName());
        }
        String requester = (String) args[0];
        String permission = (String) args[1];
        permissionChecks.add(new Check(requester, permission));
        return switch (permission) {
            case ORDER_PROCEDURES -> P1.equals(requester) || P2.equals(requester);
            case GENERATE_STATISTICS -> P1.equals(requester);
            case WRITE_REPORTS -> STAFF.equals(requester);
            default -> false;
        };
    });

    private final IAuditRecorder c1Audit = (actor, action, target) -> audit.add(new Audit(actor, action, target));

    // Other collaborators are not used by these reads, so they are passed as null.
    private final DiagnosticReportService service = new DiagnosticReportService(reports,
            new InMemoryAddendumRepository(), executions, null, null, null, c1Roles, c1Audit, CLOCK);

    // ==================== getReportStatusByAppointment (TC-C7P2-01 .. TC-C7P2-12) ====================

    @Test
    @DisplayName("TC-C7P2-01 denies the status read to a user with only WRITE_REPORTS and audits ACCESS_DENIED")
    void deniesStatusReadToUserWithOnlyWriteReports() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.getReportStatusByAppointment(STAFF, "A1"));
        assertAll(
                () -> assertEquals(STAFF, ex.getRequester()),
                () -> assertEquals(List.of(new Audit(STAFF, "ACCESS_DENIED", ORDER_PROCEDURES)), audit));
    }

    @Test
    @DisplayName("TC-C7P2-02 denies the status read to an unknown user and audits one ACCESS_DENIED")
    void deniesStatusReadToUnknownUser() {
        savePhysicianExecutionWithDraft();
        assertThrows(AccessDeniedException.class, () -> service.getReportStatusByAppointment(NOBODY, "A1"));
        assertEquals(List.of(new Audit(NOBODY, "ACCESS_DENIED", ORDER_PROCEDURES)), audit);
    }

    @Test
    @DisplayName("TC-C7P2-03 rejects a null appointment with 'The appointment is required'")
    void rejectsStatusReadWithNullAppointment() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.getReportStatusByAppointment(P1, null));
        assertAll(
                () -> assertEquals(List.of("The appointment is required"), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-04 rejects an empty appointment with 'The appointment is required'")
    void rejectsStatusReadWithEmptyAppointment() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.getReportStatusByAppointment(P1, ""));
        assertAll(
                () -> assertEquals(List.of("The appointment is required"), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-05 rejects a blank appointment with 'The appointment is required'")
    void rejectsStatusReadWithBlankAppointment() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.getReportStatusByAppointment(P1, "   "));
        assertAll(
                () -> assertEquals(List.of("The appointment is required"), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-06 checks the permission before the appointment and denies a user without ORDER_PROCEDURES")
    void checksPermissionBeforeAppointmentValidation() {
        assertThrows(AccessDeniedException.class, () -> service.getReportStatusByAppointment(STAFF, null));
        assertEquals(List.of(new Audit(STAFF, "ACCESS_DENIED", ORDER_PROCEDURES)), audit);
    }

    @Test
    @DisplayName("TC-C7P2-07 returns DRAFT for the physician of the execution")
    void returnsDraftStatusForPhysicianOfExecution() throws Exception {
        savePhysicianExecutionWithDraft();
        Optional<ReportStatus> status = service.getReportStatusByAppointment(P1, "A1");
        assertEquals(Optional.of(ReportStatus.DRAFT), status);
    }

    @Test
    @DisplayName("TC-C7P2-08 returns VALIDATED for the physician of the execution")
    void returnsValidatedStatusForPhysicianOfExecution() throws Exception {
        executions.save(execution("E1", "A1", P1, true));
        reports.save(validated("REP-1", "E1", P1, P2, LocalDateTime.of(2026, 11, 20, 9, 0),
                LocalDateTime.of(2026, 11, 21, 9, 0)));
        Optional<ReportStatus> status = service.getReportStatusByAppointment(P1, "A1");
        assertEquals(Optional.of(ReportStatus.VALIDATED), status);
    }

    @Test
    @DisplayName("TC-C7P2-09 returns empty when the execution has no report")
    void returnsEmptyWhenExecutionHasNoReport() throws Exception {
        executions.save(execution("E1", "A1", P1, true));
        assertTrue(service.getReportStatusByAppointment(P1, "A1").isEmpty());
    }

    @Test
    @DisplayName("TC-C7P2-10 returns empty when there is no execution for the appointment")
    void returnsEmptyWhenNoExecutionForAppointment() throws Exception {
        assertTrue(service.getReportStatusByAppointment(P1, "A9").isEmpty());
    }

    @Test
    @DisplayName("TC-C7P2-11 returns empty for a requester that is not the physician of the execution")
    void returnsEmptyWhenRequesterIsNotPhysicianOfExecution() throws Exception {
        savePhysicianExecutionWithDraft();
        assertTrue(service.getReportStatusByAppointment(P2, "A1").isEmpty());
    }

    @Test
    @DisplayName("TC-C7P2-12 registers nothing in the audit on a successful status read")
    void statusReadRegistersNothingOnSuccess() throws Exception {
        savePhysicianExecutionWithDraft();
        service.getReportStatusByAppointment(P1, "A1");
        assertTrue(audit.isEmpty());
    }

    // ==================== getExecutionStatistics (TC-C7P2-13 .. TC-C7P2-17) ====================

    @Test
    @DisplayName("TC-C7P2-13 denies statistics to a user without GENERATE_STATISTICS and audits ACCESS_DENIED")
    void deniesStatisticsWithoutGenerateStatistics() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.getExecutionStatistics(STAFF, FROM, TO));
        assertAll(
                () -> assertEquals(STAFF, ex.getRequester()),
                () -> assertEquals(List.of(new Audit(STAFF, "ACCESS_DENIED", GENERATE_STATISTICS)), audit));
    }

    @Test
    @DisplayName("TC-C7P2-14 counts performed executions and validated reports in the period, both limits included")
    void countsPerformedAndValidatedWithBothLimitsIncluded() throws Exception {
        executions.save(execution("E1", "A1", P1, true, LocalDateTime.of(2026, 11, 1, 8, 0)));
        executions.save(execution("E2", "A2", P1, true, LocalDateTime.of(2026, 11, 30, 17, 0)));
        executions.save(execution("E3", "A3", P1, true, LocalDateTime.of(2026, 12, 1, 9, 0)));
        executions.save(execution("E4", "A4", P1, false, LocalDateTime.of(2026, 11, 15, 10, 0)));
        reports.save(validated("REP-1", "E1", P1, P2, LocalDateTime.of(2026, 11, 14, 9, 0),
                LocalDateTime.of(2026, 11, 15, 10, 0)));
        reports.save(validated("REP-2", "E3", P1, P2, LocalDateTime.of(2026, 10, 30, 9, 0),
                LocalDateTime.of(2026, 10, 31, 23, 0)));
        reports.save(draft("REP-3", "E4", P1, LocalDateTime.of(2026, 11, 15, 11, 0)));
        reports.save(validated("REP-4", "E1", P1, P2, LocalDateTime.of(2026, 10, 31, 9, 0),
                LocalDateTime.of(2026, 11, 1, 0, 0)));
        reports.save(validated("REP-5", "E2", P1, P2, LocalDateTime.of(2026, 11, 29, 9, 0),
                LocalDateTime.of(2026, 11, 30, 23, 59)));
        reports.save(validated("REP-6", "E3", P1, P2, LocalDateTime.of(2026, 11, 30, 9, 0),
                LocalDateTime.of(2026, 12, 1, 0, 0)));

        ExecutionStatistics stats = service.getExecutionStatistics(P1, FROM, TO);
        assertAll(
                () -> assertEquals(2, stats.getPerformedProcedures()),
                () -> assertEquals(3, stats.getValidatedReports()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-15 rejects a statistics request without period with 'The period is required.'")
    void rejectsStatisticsWithMissingPeriod() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.getExecutionStatistics(P1, null, TO));
        assertAll(
                () -> assertEquals(List.of("The period is required."), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-21 rejects a statistics request without end date with 'The period is required.'")
    void rejectsStatisticsWithMissingEndDate() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.getExecutionStatistics(P1, FROM, null));
        assertAll(
                () -> assertEquals(List.of("The period is required."), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-22 checks the permission before the period")
    void checksStatisticsPermissionBeforePeriod() {
        assertThrows(AccessDeniedException.class, () -> service.getExecutionStatistics(STAFF, null, null));
        assertEquals(List.of(new Audit(STAFF, "ACCESS_DENIED", GENERATE_STATISTICS)), audit);
    }

    @Test
    @DisplayName("TC-C7P2-16 rejects a period whose end is before its start")
    void rejectsStatisticsWhenEndBeforeStart() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.getExecutionStatistics(P1, TO, FROM));
        assertAll(
                () -> assertEquals(List.of("The end date cannot be before the start date."), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-17 registers nothing in the audit on successful statistics")
    void statisticsRegistersNothingOnSuccess() throws Exception {
        service.getExecutionStatistics(P1, FROM, TO);
        assertTrue(audit.isEmpty());
    }

    // ==================== findValidatedReports (TC-C7P2-18 .. TC-C7P2-20) ====================

    @Test
    @DisplayName("TC-C7P2-18 returns only VALIDATED reports, oldest validation first, without content")
    void noticeReaderReturnsOnlyValidatedReportsOldestFirst() {
        reports.save(validated("REP-2", "E2", P1, P2, LocalDateTime.of(2026, 11, 19, 9, 0),
                LocalDateTime.of(2026, 11, 20, 9, 0)));
        reports.save(validated("REP-1", "E1", P1, P2, LocalDateTime.of(2026, 11, 9, 9, 0),
                LocalDateTime.of(2026, 11, 10, 9, 0)));
        reports.save(draft("REP-3", "E3", P1, LocalDateTime.of(2026, 11, 25, 9, 0)));
        reports.save(validated("REP-4", "E4", P2, P2, LocalDateTime.of(2026, 11, 9, 9, 0),
                LocalDateTime.of(2026, 11, 10, 9, 0)));

        IReportNoticeReader reader = service;
        List<ValidatedReportRef> notices = reader.findValidatedReports();
        assertAll(
                () -> assertEquals(3, notices.size()),
                () -> assertEquals("REP-1", notices.get(0).getReportId()),
                () -> assertEquals("REP-4", notices.get(1).getReportId()),
                () -> assertEquals("REP-2", notices.get(2).getReportId()),
                () -> assertEquals(P1, notices.get(0).getPatientId()),
                () -> assertEquals(LocalDateTime.of(2026, 11, 10, 9, 0), notices.get(0).getValidatedAt()));
    }

    @Test
    @DisplayName("TC-C7P2-19 reads notices without permission check and without audit")
    void noticeReaderHasNoPermissionCheckOrAudit() {
        reports.save(validated("REP-1", "E1", P1, P2, LocalDateTime.of(2026, 11, 9, 9, 0),
                LocalDateTime.of(2026, 11, 10, 9, 0)));
        IReportNoticeReader reader = service;
        assertAll(
                () -> assertEquals(1, reader.findValidatedReports().size()),
                () -> assertTrue(permissionChecks.isEmpty()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC-C7P2-20 returns an empty list when there are no VALIDATED reports")
    void noticeReaderReturnsEmptyListWhenNoValidatedReports() {
        reports.save(draft("REP-1", "E1", P1, LocalDateTime.of(2026, 11, 25, 9, 0)));
        IReportNoticeReader reader = service;
        assertTrue(reader.findValidatedReports().isEmpty());
    }

    // ==================== Helpers ====================

    private void savePhysicianExecutionWithDraft() {
        executions.save(execution("E1", "A1", P1, true));
        reports.save(draft("REP-1", "E1", P1, LocalDateTime.of(2026, 11, 20, 9, 0)));
    }

    private static ProcedureExecution execution(String id, String appointmentId, String physician,
            boolean performed) {
        return execution(id, appointmentId, physician, performed, LocalDateTime.of(2026, 11, 29, 8, 0));
    }

    private static ProcedureExecution execution(String id, String appointmentId, String physician,
            boolean performed, LocalDateTime executedAt) {
        return new ProcedureExecution(id, appointmentId, P1, "T1", physician, executedAt,
                performed, performed, performed, "", "", !performed, performed ? "" : "Patient did not attend");
    }

    private static DiagnosticReport draft(String reportId, String executionId, String author,
            LocalDateTime createdAt) {
        return new DiagnosticReport(reportId, executionId, P1, author, createdAt,
                "Findings", "Impression", List.of(), ReportStatus.DRAFT, null, null);
    }

    private static DiagnosticReport validated(String reportId, String executionId, String patientId, String author,
            LocalDateTime createdAt, LocalDateTime validatedAt) {
        return new DiagnosticReport(reportId, executionId, patientId, author, createdAt,
                "Findings", "Impression", List.of(), ReportStatus.VALIDATED, P2, validatedAt);
    }

    @SuppressWarnings("unchecked")
    private static <T> T doubleOf(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler);
    }

    private record Audit(String actor, String action, String target) {
    }

    private record Check(String requester, String permission) {
    }
}
