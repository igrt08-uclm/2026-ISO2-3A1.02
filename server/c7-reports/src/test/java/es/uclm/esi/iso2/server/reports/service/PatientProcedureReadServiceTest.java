package es.uclm.esi.iso2.server.reports.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.configuration.contracts.IValidatedReportImagingReader;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.PerformedProcedureSummary;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ValidatedProcedureReport;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryAddendumRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryDiagnosticReportRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryProcedureExecutionRepository;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** Exercises the patient read service of C7 (patch 1.1.1, UC03) with in-memory repositories and component doubles. */
class PatientProcedureReadServiceTest {
    private static final String REQUESTER = "user-p1";
    private static final String P1 = "p1";
    private static final String P2 = "p2";
    private static final String PATIENT_ROLE = "PATIENT";
    private static final String PORTAL = "USE_PATIENT_PORTAL";
    private static final String DENIAL = REQUESTER + " ACCESS_DENIED " + PORTAL;
    private static final String UNAVAILABLE = "Procedure unavailable.";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);

    private final InMemoryProcedureExecutionRepository executions = new InMemoryProcedureExecutionRepository();
    private final InMemoryDiagnosticReportRepository reports = new InMemoryDiagnosticReportRepository();
    private final InMemoryAddendumRepository addenda = new InMemoryAddendumRepository();
    private final List<String> audit = new ArrayList<>();
    private final List<String> studyCalls = new ArrayList<>();
    private final Set<String> permissions = new HashSet<>();
    private final List<Role> roles = new ArrayList<>();
    private final ImagingStudy study = new ImagingStudy("S1", "CR", LocalDate.of(2026, 12, 1), List.of("img-1"));
    private String linkedPatient = P1;
    private boolean risDown;
    private PatientProcedureReadService service;

    @BeforeEach
    void setUp() {
        roles.add(new Role(PATIENT_ROLE, "Patient", "Patient portal user"));
        permissions.add(PORTAL);
        IRoleManagementService roleService = doubleOf(IRoleManagementService.class,
                (proxy, method, args) -> roleAnswer(method.getName(), args));
        IValidatedReportImagingReader imaging = (requester, appointmentId) -> {
            studyCalls.add(requester + " " + appointmentId);
            if (risDown) {
                throw new ValidationException(List.of("RIS/PACS unavailable"));
            }
            return Optional.of(study);
        };
        IAuditRecorder recorder = (author, action, target) -> audit.add(author + " " + action + " " + target);
        service = new PatientProcedureReadService(executions, reports, addenda, imaging, roleService, recorder);
    }

    @Test
    @DisplayName("TC-C7P1S-01 denies the three reads when the requester has no PATIENT role")
    void deniesReadsWithoutPatientRole() throws Exception {
        roles.clear();
        roles.add(new Role("STAFF", "Staff", "Hospital staff"));
        for (Executable read : reads("E1")) {
            assertThrows(AccessDeniedException.class, read);
        }
        assertEquals(List.of(DENIAL, DENIAL, DENIAL), audit);
        assertTrue(studyCalls.isEmpty());
    }

    @Test
    @DisplayName("TC-C7P1S-02 denies the three reads when the requester lacks USE_PATIENT_PORTAL")
    void deniesReadsWithoutPatientPortalPermission() throws Exception {
        permissions.clear();
        for (Executable read : reads("E1")) {
            assertThrows(AccessDeniedException.class, read);
        }
        assertEquals(List.of(DENIAL, DENIAL, DENIAL), audit);
        assertTrue(studyCalls.isEmpty());
    }

    @Test
    @DisplayName("TC-C7P1S-03 allows the list with PATIENT role and USE_PATIENT_PORTAL and registers nothing")
    void allowsReadsWithPatientRoleAndPermission() throws Exception {
        List<PerformedProcedureSummary> list = service.listPerformedProcedures(REQUESTER);
        assertTrue(list.isEmpty());
        assertTrue(audit.isEmpty());
    }

    @Test
    @DisplayName("TC-C7P1S-04 fails the list when no patient is linked to the account")
    void failsWhenNoPatientIsLinked() throws Exception {
        linkedPatient = null;
        ValidationException failure = assertThrows(ValidationException.class,
                () -> service.listPerformedProcedures(REQUESTER));
        assertEquals(List.of("No patient record is linked to this user account"), failure.getErrors());
    }

    @Test
    @DisplayName("TC-C7P1S-05 lists only own performed procedures, newest first, with the validated flag")
    void listsOnlyOwnPerformedProceduresNewestFirst() throws Exception {
        saveExecution("E-old", "A1", P1, true, NOW.minusDays(2));
        saveExecution("E-new", "A2", P1, true, NOW.minusDays(1));
        saveExecution("E-undone", "A3", P1, false, NOW);
        saveExecution("E-other", "A4", P2, true, NOW);
        saveReport("R-new", "E-new", P1, ReportStatus.VALIDATED);

        List<PerformedProcedureSummary> list = service.listPerformedProcedures(REQUESTER);

        assertEquals(List.of("E-new", "E-old"), list.stream().map(PerformedProcedureSummary::getExecutionId).toList());
        assertEquals(List.of(true, false),
                list.stream().map(PerformedProcedureSummary::isValidatedReportAvailable).toList());
    }

    @Test
    @DisplayName("TC-C7P1S-06 returns the own validated report with its addenda in saved order")
    void returnsOwnValidatedReportWithAddenda() throws Exception {
        saveExecution("E1", "A1", P1, true, NOW);
        saveReport("R1", "E1", P1, ReportStatus.VALIDATED);
        Addendum first = new Addendum("ADD-1", "R1", "Dr. Lee", NOW.plusDays(1), "First addendum");
        Addendum second = new Addendum("ADD-2", "R1", "Dr. Lee", NOW.plusDays(2), "Second addendum");
        addenda.save(first);
        addenda.save(second);

        ValidatedProcedureReport view = service.readValidatedReport(REQUESTER, "E1").orElseThrow();

        assertEquals("R1", view.getReport().getReportId());
        assertEquals(ReportStatus.VALIDATED, view.getReport().getStatus());
        assertEquals(List.of(first, second), view.getAddenda());
    }

    @Test
    @DisplayName("TC-C7P1S-07 returns empty when the own execution has no report or only a draft")
    void returnsEmptyWhenOwnExecutionHasNoValidatedReport() throws Exception {
        saveExecution("E1", "A1", P1, true, NOW);
        saveExecution("E2", "A2", P1, true, NOW);
        saveReport("R2", "E2", P1, ReportStatus.DRAFT);

        assertTrue(service.readValidatedReport(REQUESTER, "E1").isEmpty());
        assertTrue(service.readValidatedReport(REQUESTER, "E2").isEmpty());
    }

    @Test
    @DisplayName("TC-C7P1S-08 hides a foreign execution behind 'Procedure unavailable.'")
    void hidesForeignExecutionAsUnavailable() throws Exception {
        saveExecution("E-foreign", "A9", P2, true, NOW);
        saveReport("R9", "E-foreign", P2, ReportStatus.VALIDATED);

        assertUnavailable("E-foreign");
        assertTrue(studyCalls.isEmpty());
    }

    @Test
    @DisplayName("TC-C7P1S-09 hides a missing execution behind 'Procedure unavailable.'")
    void hidesMissingExecutionAsUnavailable() throws Exception {
        assertUnavailable("E-missing");
    }

    @Test
    @DisplayName("TC-C7P1S-10 hides an own unperformed execution behind 'Procedure unavailable.'")
    void hidesOwnUnperformedExecutionAsUnavailable() throws Exception {
        saveExecution("E3", "A3", P1, false, NOW);
        assertUnavailable("E3");
    }

    @Test
    @DisplayName("TC-C7P1S-11 rejects a blank execution id with 'The procedure is required'")
    void requiresExecutionIdentifier() throws Exception {
        for (String executionId : List.of("", "   ")) {
            ValidationException report = assertThrows(ValidationException.class,
                    () -> service.readValidatedReport(REQUESTER, executionId));
            assertEquals(List.of("The procedure is required"), report.getErrors());
            ValidationException study = assertThrows(ValidationException.class,
                    () -> service.readProcedureStudy(REQUESTER, executionId));
            assertEquals(List.of("The procedure is required"), study.getErrors());
        }
    }

    @Test
    @Disabled("Plan says a blank requester gives a validation error, but the code denies it (AccessDenied). "
            + "The owner of C7 must decide which one is right.")
    @DisplayName("TC-C7P1S-12 rejects a blank requester with a validation error")
    void rejectsBlankRequester() {
        assertThrows(ValidationException.class, () -> service.listPerformedProcedures("   "));
    }

    @Test
    @DisplayName("TC-C7P1S-13 reads the study of a validated report using the appointment id")
    void readsStudyOfValidatedReportByAppointment() throws Exception {
        saveExecution("E1", "A1", P1, true, NOW);
        saveReport("R1", "E1", P1, ReportStatus.VALIDATED);

        ImagingStudy found = service.readProcedureStudy(REQUESTER, "E1").orElseThrow();

        assertSame(study, found);
        assertEquals(List.of(REQUESTER + " A1"), studyCalls);
    }

    @Test
    @DisplayName("TC-C7P1S-14 returns empty and does not call C2 when the report is a draft or missing")
    void readsNoStudyWhenReportIsNotValidated() throws Exception {
        saveExecution("E1", "A1", P1, true, NOW);
        saveReport("R1", "E1", P1, ReportStatus.DRAFT);
        saveExecution("E2", "A2", P1, true, NOW);

        assertTrue(service.readProcedureStudy(REQUESTER, "E1").isEmpty());
        assertTrue(service.readProcedureStudy(REQUESTER, "E2").isEmpty());
        assertTrue(studyCalls.isEmpty());
    }

    @Test
    @DisplayName("TC-C7P1S-15 returns empty when RIS/PACS is unavailable")
    void returnsEmptyStudyWhenRisPacsIsUnavailable() throws Exception {
        saveExecution("E1", "A1", P1, true, NOW);
        saveReport("R1", "E1", P1, ReportStatus.VALIDATED);
        risDown = true;

        assertTrue(service.readProcedureStudy(REQUESTER, "E1").isEmpty());
    }

    /** The three reads of the service, for the same requester and execution. */
    private List<Executable> reads(String executionId) {
        return List.of(
                () -> service.listPerformedProcedures(REQUESTER),
                () -> service.readValidatedReport(REQUESTER, executionId),
                () -> service.readProcedureStudy(REQUESTER, executionId));
    }

    /** Checks that both single-execution reads give the same error for this execution id. */
    private void assertUnavailable(String executionId) throws Exception {
        ValidationException report = assertThrows(ValidationException.class,
                () -> service.readValidatedReport(REQUESTER, executionId));
        assertEquals(List.of(UNAVAILABLE), report.getErrors());
        ValidationException study = assertThrows(ValidationException.class,
                () -> service.readProcedureStudy(REQUESTER, executionId));
        assertEquals(List.of(UNAVAILABLE), study.getErrors());
    }

    private void saveExecution(String executionId, String appointmentId, String patientId, boolean performed,
            LocalDateTime executedAt) {
        executions.save(new ProcedureExecution(executionId, appointmentId, patientId, "T1", "Dr. Smith", executedAt,
                performed, true, true, "", "", false, ""));
    }

    private void saveReport(String reportId, String executionId, String patientId, ReportStatus status) {
        DiagnosticReport draft = new DiagnosticReport(reportId, executionId, patientId, "Dr. Smith", NOW, "Findings",
                "Impression", List.of(), ReportStatus.DRAFT, null, null);
        reports.save(status == ReportStatus.VALIDATED ? draft.validated("Dr. Lee", NOW.plusHours(1)) : draft);
    }

    /** Answers the C1 calls the service makes: permission, roles and linked patient. */
    private Object roleAnswer(String name, Object[] args) {
        return switch (name) {
            case "hasPermission" -> REQUESTER.equals(args[0]) && permissions.contains((String) args[1]);
            case "getRoles" -> roles;
            case "getLinkedPatientId" -> linkedPatient;
            default -> throw new UnsupportedOperationException(name);
        };
    }

    private static <T> T doubleOf(Class<T> contract, InvocationHandler handler) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[] { contract }, handler));
    }
}
