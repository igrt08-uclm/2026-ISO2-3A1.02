package es.uclm.esi.iso2.server.reports.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.IIntegrationManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.Sex;
import es.uclm.esi.iso2.common.reports.contracts.IDiagnosticReportService;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ReportWorkspaceView;
import es.uclm.esi.iso2.common.reports.domain.ReportableExecutionView;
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
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** Exercises the UC09 server contract (TC09S-01 to TC09S-83) with a fixed clock and component fakes. */
class DiagnosticReportServiceTest {
    private static final String P1 = "p1";
    private static final String P2 = "p2";
    private static final String P3 = "p3";
    private static final String STAFF = "staff";
    private static final String PERMISSION = "WRITE_REPORTS";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T10:15:30Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 29, 10, 15, 30);
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 28, 9, 0, 0);
    private static final ImagingStudy S1 = new ImagingStudy("A1", "SIMULATED", LocalDate.of(2026, 11, 29),
            List.of("A1-IMG-1", "A1-IMG-2", "A1-IMG-3"));

    private final List<Audit> audit = new ArrayList<>();
    private final List<Read> permissionChecks = new ArrayList<>();
    private final List<Read> studyReads = new ArrayList<>();
    private final Map<String, Patient> patients = new LinkedHashMap<>(Map.of(
            "P1", patient("P1", "Patient One"),
            "P2", patient("P2", "Patient Two")));
    private final Map<String, TestType> testTypes = new LinkedHashMap<>(Map.of(
            "T1", testType("T1", "CT Chest"),
            "T2", testType("T2", "MRI Brain")));
    private final Map<String, ImagingStudy> studies = new LinkedHashMap<>(Map.of("A1", S1));
    private boolean risPacsAvailable = true;

    private final InMemoryProcedureExecutionRepository executions = new InMemoryProcedureExecutionRepository();
    private final InMemoryDiagnosticReportRepository reports = new InMemoryDiagnosticReportRepository();
    private final InMemoryAddendumRepository addenda = new InMemoryAddendumRepository();

    private final IRoleManagementService c1Roles = doubleOf(IRoleManagementService.class, (proxy, method, args) -> {
        if (!method.getName().equals("hasPermission")) {
            throw new AssertionError("Unexpected C1 role call: " + method.getName());
        }
        permissionChecks.add(new Read((String) args[0], (String) args[1]));
        return (P1.equals(args[0]) || P2.equals(args[0]) || P3.equals(args[0])) && PERMISSION.equals(args[1]);
    });

    private final IAuditRecorder c1Audit = (actor, action, target) -> audit.add(new Audit(actor, action, target));

    private final IPatientService c3Patients = doubleOf(IPatientService.class, (proxy, method, args) -> {
        if (!method.getName().equals("getPatient")) {
            throw new AssertionError("Unexpected C3 call: " + method.getName());
        }
        Patient patient = patients.get(args[1]);
        if (patient == null) {
            throw new ValidationException(List.of("There is no patient with the id " + args[1]));
        }
        return patient;
    });

    private final ISystemParameterService c2Params = doubleOf(ISystemParameterService.class, (proxy, method, args) -> {
        if (!method.getName().equals("getTestType")) {
            throw new AssertionError("Unexpected C2 parameter call: " + method.getName());
        }
        TestType testType = testTypes.get(args[1]);
        if (testType == null) {
            throw new ValidationException(List.of("There is no test type with the id " + args[1]));
        }
        return testType;
    });

    private final IIntegrationManagementService c2Integrations = doubleOf(IIntegrationManagementService.class,
            (proxy, method, args) -> {
                if (!method.getName().equals("getStudy")) {
                    throw new AssertionError("Unexpected C2 integration call: " + method.getName());
                }
                studyReads.add(new Read((String) args[0], (String) args[1]));
                if (!risPacsAvailable) {
                    throw new ValidationException(List.of("RIS/PACS is not available"));
                }
                ImagingStudy study = studies.get(args[1]);
                if (study == null) {
                    throw new ValidationException(List.of("There is no study with the id " + args[1]));
                }
                return study;
            });

    private final IDiagnosticReportService service = new DiagnosticReportService(reports, addenda, executions,
            c3Patients, c2Params, c2Integrations, c1Roles, c1Audit, CLOCK);

    // ==================== getMyReportableExecutions (TC09S-01 .. TC09S-05) ====================

    @Test
    @DisplayName("TC09S-01 returns own performed executions newest first and audits distinct patients in list order")
    void returnsOwnPerformedExecutionsNewestFirst() throws AccessDeniedException {
        ProcedureExecution e1 = execution("E1", "A1", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true);
        ProcedureExecution e2 = execution("E2", "A2", "P2", "T2", P1, LocalDateTime.of(2026, 11, 29, 9, 0), true);
        ProcedureExecution e3 = execution("E3", "A3", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 10, 0), true);
        ProcedureExecution e4 = execution("E4", "A4", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 11, 0), false);
        ProcedureExecution e5 = execution("E5", "A5", "P2", "T2", P2, LocalDateTime.of(2026, 11, 29, 12, 0), true);
        executions.save(e1);
        executions.save(e2);
        executions.save(e3);
        executions.save(e4);
        executions.save(e5);
        DiagnosticReport r2 = draft("R2", "E2", "P2", P1, T0);
        DiagnosticReport r3 = validated("R3", "E3", "P1", P1, P2, T0, NOW);
        reports.save(r2);
        reports.save(r3);

        List<ReportableExecutionView> rows = service.getMyReportableExecutions(P1);

        assertAll(
                () -> assertEquals(3, rows.size()),
                () -> assertEquals("E3", rows.get(0).getExecution().getExecutionId()),
                () -> assertEquals("Patient One", rows.get(0).getPatientName()),
                () -> assertEquals("CT Chest", rows.get(0).getTestTypeName()),
                () -> assertSame(r3, rows.get(0).getReport()),
                () -> assertEquals("E2", rows.get(1).getExecution().getExecutionId()),
                () -> assertEquals("Patient Two", rows.get(1).getPatientName()),
                () -> assertEquals("MRI Brain", rows.get(1).getTestTypeName()),
                () -> assertSame(r2, rows.get(1).getReport()),
                () -> assertEquals("E1", rows.get(2).getExecution().getExecutionId()),
                () -> assertEquals("Patient One", rows.get(2).getPatientName()),
                () -> assertEquals("CT Chest", rows.get(2).getTestTypeName()),
                () -> assertNull(rows.get(2).getReport()),
                () -> assertEquals(List.of(new Audit(P1, "REPORTS_ACCESSED", "PATIENTS:P1,P2")), audit),
                () -> assertEquals(2, reports.findAll().size()),
                () -> assertTrue(addenda.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-02 returns empty list when physician has no performed executions")
    void returnsEmptyReportableExecutionsList() throws AccessDeniedException {
        executions.save(execution("E4", "A4", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 11, 0), false));
        executions.save(execution("E5", "A5", "P2", "T2", P2, LocalDateTime.of(2026, 11, 29, 12, 0), true));

        List<ReportableExecutionView> rows = service.getMyReportableExecutions(P1);

        assertAll(
                () -> assertTrue(rows.isEmpty()),
                () -> assertTrue(reports.findAll().isEmpty()),
                () -> assertTrue(addenda.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-03 denies getMyReportableExecutions without WRITE_REPORTS permission")
    void deniesReportableExecutionsWithoutPermission() {
        IDiagnosticReportService defaultService = new DiagnosticReportService(executions, c3Patients, c2Params,
                c2Integrations, c1Roles, c1Audit);

        assertDenied(() -> defaultService.getMyReportableExecutions(STAFF));
    }

    @Test
    @DisplayName("TC09S-04 wraps missing patient ValidationException as IllegalStateException in getMyReportableExecutions")
    void wrapsMissingPatientInReportableExecutions() {
        executions.save(execution("E1", "A1", "P_MISSING", "T1", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.getMyReportableExecutions(P1));

        assertAll(
                () -> assertInstanceOf(ValidationException.class, ex.getCause()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(reports.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-05 wraps missing test type ValidationException as IllegalStateException in getMyReportableExecutions")
    void wrapsMissingTestTypeInReportableExecutions() {
        executions.save(execution("E1", "A1", "P1", "T_MISSING", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.getMyReportableExecutions(P1));

        assertAll(
                () -> assertInstanceOf(ValidationException.class, ex.getCause()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(reports.findAll().isEmpty()));
    }

    // ==================== openReport (TC09S-06 .. TC09S-18) ====================

    @Test
    @DisplayName("TC09S-06 opens own performed execution without report in author mode")
    void opensOwnExecutionWithoutReport() throws AccessDeniedException, ValidationException {
        ProcedureExecution e1 = performedE1();
        executions.save(e1);

        ReportWorkspaceView view = service.openReport(P1, "E1");

        assertAll(
                () -> assertSame(e1, view.getExecution()),
                () -> assertSame(S1, view.getStudy()),
                () -> assertNull(view.getReport()),
                () -> assertTrue(view.getAddenda().isEmpty()),
                () -> assertEquals(List.of(new Read(P1, "A1")), studyReads),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(reports.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-07 opens own performed execution with existing draft")
    void opensOwnExecutionWithDraft() throws AccessDeniedException, ValidationException {
        ProcedureExecution e1 = performedE1();
        DiagnosticReport r1 = draft("REP-0001", "E1", "P1", P1, T0);
        executions.save(e1);
        reports.save(r1);

        ReportWorkspaceView view = service.openReport(P1, "E1");

        assertAll(
                () -> assertSame(e1, view.getExecution()),
                () -> assertSame(S1, view.getStudy()),
                () -> assertSame(r1, view.getReport()),
                () -> assertTrue(view.getAddenda().isEmpty()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC09S-08 opens own validated report with addenda oldest first")
    void opensOwnValidatedReportWithAddenda() throws AccessDeniedException, ValidationException {
        ProcedureExecution e1 = performedE1();
        DiagnosticReport r1 = validated("REP-0001", "E1", "P1", P1, P2, T0, NOW);
        Addendum add1 = new Addendum("ADD-0001", "REP-0001", P1, NOW.plusMinutes(5), "First addendum");
        Addendum add2 = new Addendum("ADD-0002", "REP-0001", P1, NOW.plusMinutes(10), "Second addendum");
        executions.save(e1);
        reports.save(r1);
        addenda.save(add1);
        addenda.save(add2);

        ReportWorkspaceView view = service.openReport(P1, "E1");

        assertAll(
                () -> assertSame(e1, view.getExecution()),
                () -> assertSame(S1, view.getStudy()),
                () -> assertSame(r1, view.getReport()),
                () -> assertEquals(List.of(add1, add2), view.getAddenda()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC09S-09 opens another physician's draft in review mode")
    void opensOtherPhysiciansDraftInReviewMode() throws AccessDeniedException, ValidationException {
        ProcedureExecution e1 = performedE1();
        DiagnosticReport r1 = draft("REP-0001", "E1", "P1", P1, T0);
        executions.save(e1);
        reports.save(r1);

        ReportWorkspaceView view = service.openReport(P2, "E1");

        assertAll(
                () -> assertSame(e1, view.getExecution()),
                () -> assertSame(S1, view.getStudy()),
                () -> assertSame(r1, view.getReport()),
                () -> assertTrue(view.getAddenda().isEmpty()),
                () -> assertEquals(List.of(new Read(P2, "A1")), studyReads),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC09S-10 opens workspace with null study when RIS/PACS is unavailable")
    void opensWorkspaceWithNullStudyWhenRisPacsUnavailable() throws AccessDeniedException, ValidationException {
        ProcedureExecution e1 = performedE1();
        executions.save(e1);
        risPacsAvailable = false;

        ReportWorkspaceView view = service.openReport(P1, "E1");

        assertAll(
                () -> assertSame(e1, view.getExecution()),
                () -> assertNull(view.getStudy()),
                () -> assertNull(view.getReport()),
                () -> assertTrue(view.getAddenda().isEmpty()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC09S-11 denies openReport before validation without WRITE_REPORTS")
    void deniesOpenReportBeforeValidation() {
        assertDenied(() -> service.openReport(STAFF, null));
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-12 requires executionId to open report")
    void requiresExecutionIdToOpenReport() {
        assertValidationErrors(() -> service.openReport(P1, null), "The procedure is required");
        assertValidationErrors(() -> service.openReport(P1, ""), "The procedure is required");
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-13 rejects unknown executionId on openReport")
    void rejectsUnknownExecutionOnOpenReport() {
        assertValidationErrors(() -> service.openReport(P1, "EXE-9999"),
                "There is no procedure execution with the id EXE-9999");
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-14 rejects unperformed execution on openReport")
    void rejectsUnperformedExecutionOnOpenReport() {
        executions.save(unperformedE4());

        assertValidationErrors(() -> service.openReport(P1, "E4"),
                "The procedure E4 was not performed, so it cannot have a report");
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-15 rejects unassigned execution without report on openReport")
    void rejectsUnassignedExecutionWithoutReportOnOpen() {
        executions.save(performedE1());

        assertValidationErrors(() -> service.openReport(P2, "E1"),
                "The patient of procedure E1 is not assigned to you");
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-16 rejects another physician's validated report on openReport")
    void rejectsOtherPhysiciansValidatedReportOnOpen() {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P3, T0, NOW));

        assertValidationErrors(() -> service.openReport(P2, "E1"),
                "The patient of procedure E1 is not assigned to you");
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-17 rejects synthetic draft authored by requester on another physician's execution")
    void rejectsOwnDraftOnOtherPhysiciansExecutionOnOpen() {
        executions.save(performedE1());
        reports.save(draft("REP-0001", "E1", "P1", P2, T0));

        assertValidationErrors(() -> service.openReport(P2, "E1"),
                "The patient of procedure E1 is not assigned to you");
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-18 collects unperformed and unassigned errors on openReport")
    void collectsUnperformedAndUnassignedErrorsOnOpen() {
        executions.save(unperformedE4());

        assertValidationErrors(() -> service.openReport(P2, "E4"),
                "The procedure E4 was not performed, so it cannot have a report",
                "The patient of procedure E4 is not assigned to you");
        assertTrue(studyReads.isEmpty());
    }

    // ==================== saveDraft (TC09S-19 .. TC09S-37, TC09S-60 .. TC09S-62) ====================

    @Test
    @DisplayName("TC09S-19 creates first draft without images and skips getStudy")
    void createsFirstDraftWithoutImages() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        risPacsAvailable = false;

        DiagnosticReport saved = service.saveDraft(P1, "E1", "Normal chest", "No acute findings", List.of());

        assertSavedDraft(saved, "REP-0001", "E1", "P1", P1, NOW, "Normal chest", "No acute findings", List.of());
        assertTrue(studyReads.isEmpty());
    }

    @Test
    @DisplayName("TC09S-20 creates second draft with null images and retains first draft")
    void createsSecondDraftWithNullImages() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        executions.save(execution("E2", "A2", "P2", "T2", P1, LocalDateTime.of(2026, 11, 29, 9, 0), true));
        DiagnosticReport first = draft("REP-0001", "E1", "P1", P1, T0);
        reports.save(first);
        risPacsAvailable = false;

        DiagnosticReport saved = service.saveDraft(P1, "E2", "Clear", "Normal", null);

        assertSavedDraft(saved, "REP-0002", "E2", "P2", P1, NOW, "Clear", "Normal", List.of());
        assertAll(
                () -> assertSame(first, reports.findById("REP-0001")),
                () -> assertTrue(studyReads.isEmpty()));
    }

    @Test
    @DisplayName("TC09S-21 creates draft with valid study images after checking RIS/PACS")
    void createsDraftWithValidStudyImages() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        List<String> images = List.of("A1-IMG-1", "A1-IMG-2");

        DiagnosticReport saved = service.saveDraft(P1, "E1", "Normal chest", "No acute findings", images);

        assertSavedDraft(saved, "REP-0001", "E1", "P1", P1, NOW, "Normal chest", "No acute findings", images);
        assertEquals(List.of(new Read(P1, "A1")), studyReads);
    }

    @Test
    @DisplayName("TC09S-22 updates existing draft preserving id, author and createdAt")
    void updatesExistingDraftPreservingIdentity() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        reports.save(draft("REP-0001", "E1", "P1", P1, T0));

        DiagnosticReport updated = service.saveDraft(P1, "E1", "Updated findings", "Updated impression",
                List.of("A1-IMG-3"));

        assertSavedDraft(updated, "REP-0001", "E1", "P1", P1, T0, "Updated findings", "Updated impression",
                List.of("A1-IMG-3"));
        assertEquals(1, reports.findAll().size());
    }

    @Test
    @DisplayName("TC09S-23 accepts findings and impression at maximum 4000 characters")
    void acceptsFindingsAndImpressionAtMaximumLength() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        String maxFindings = "f".repeat(4000);
        String maxImpression = "i".repeat(4000);

        DiagnosticReport saved = service.saveDraft(P1, "E1", maxFindings, maxImpression, List.of());

        assertSavedDraft(saved, "REP-0001", "E1", "P1", P1, NOW, maxFindings, maxImpression, List.of());
    }

    @Test
    @DisplayName("TC09S-24 denies saveDraft before validation without WRITE_REPORTS")
    void deniesSaveDraftBeforeValidation() {
        assertDenied(() -> service.saveDraft(STAFF, null, null, null, null));
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-25 requires executionId to saveDraft and stops early")
    void requiresExecutionIdToSaveDraft() {
        assertValidationErrors(() -> service.saveDraft(P1, null, "", "", List.of()), "The procedure is required");
        assertValidationErrors(() -> service.saveDraft(P1, "", "", "", List.of()), "The procedure is required");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-26 rejects unknown executionId on saveDraft and stops early")
    void rejectsUnknownExecutionOnSaveDraft() {
        assertValidationErrors(() -> service.saveDraft(P1, "EXE-9999", "", "", List.of()),
                "There is no procedure execution with the id EXE-9999");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-27 rejects unperformed execution on saveDraft")
    void rejectsUnperformedExecutionOnSaveDraft() {
        executions.save(unperformedE4());

        assertValidationErrors(() -> service.saveDraft(P1, "E4", "Findings", "Impression", List.of()),
                "The procedure E4 was not performed, so it cannot have a report");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-28 rejects unassigned patient on saveDraft")
    void rejectsUnassignedPatientOnSaveDraft() {
        executions.save(performedE1());

        assertValidationErrors(() -> service.saveDraft(P2, "E1", "Findings", "Impression", List.of()),
                "The patient of procedure E1 is not assigned to you");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-29 rejects editing a validated report")
    void rejectsEditingValidatedReport() {
        executions.save(performedE1());
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P2, T0, NOW);
        reports.save(existing);

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "New", "New", List.of()),
                "The report is validated and cannot be edited; add an addendum instead");
        assertSame(existing, reports.findById("REP-0001"));
    }

    @Test
    @DisplayName("TC09S-30 requires findings to saveDraft")
    void requiresFindingsToSaveDraft() {
        executions.save(performedE1());

        assertValidationErrors(() -> service.saveDraft(P1, "E1", null, "Impression", List.of()),
                "The findings are required");
        assertValidationErrors(() -> service.saveDraft(P1, "E1", "", "Impression", List.of()),
                "The findings are required");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-31 rejects findings longer than 4000 characters")
    void rejectsLongFindings() {
        executions.save(performedE1());

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "f".repeat(4001), "Impression", List.of()),
                "The findings must be at most 4000 characters");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-32 requires impression to saveDraft")
    void requiresImpressionToSaveDraft() {
        executions.save(performedE1());

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "Findings", null, List.of()),
                "The impression is required");
        assertValidationErrors(() -> service.saveDraft(P1, "E1", "Findings", "", List.of()),
                "The impression is required");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-33 rejects impression longer than 4000 characters")
    void rejectsLongImpression() {
        executions.save(performedE1());

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "Findings", "i".repeat(4001), List.of()),
                "The impression must be at most 4000 characters");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-34 rejects images when RIS/PACS is unavailable")
    void rejectsImagesWhenRisPacsUnavailable() {
        executions.save(performedE1());
        risPacsAvailable = false;

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "Findings", "Impression", List.of("A1-IMG-1")),
                "The images could not be checked because RIS/PACS is not available; "
                        + "save the draft without images or try again later");
        assertAll(
                () -> assertEquals(List.of(new Read(P1, "A1")), studyReads),
                () -> assertTrue(reports.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-35 rejects image reference not belonging to study")
    void rejectsImageNotBelongingToStudy() {
        executions.save(performedE1());

        assertValidationErrors(
                () -> service.saveDraft(P1, "E1", "Findings", "Impression", List.of("A1-IMG-1", "OTHER-IMG-9")),
                "The image OTHER-IMG-9 does not belong to the study of this procedure");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-36 collects execution, assignment and field errors on saveDraft")
    void collectsExecutionAssignmentAndFieldErrorsOnSaveDraft() {
        executions.save(unperformedE4());

        assertValidationErrors(() -> service.saveDraft(P2, "E4", "", "i".repeat(4001), List.of()),
                "The procedure E4 was not performed, so it cannot have a report",
                "The patient of procedure E4 is not assigned to you",
                "The findings are required",
                "The impression must be at most 4000 characters");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-37 collects validated report and missing field errors on saveDraft")
    void collectsValidatedAndMissingFieldErrorsOnSaveDraft() {
        executions.save(performedE1());
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P2, T0, NOW);
        reports.save(existing);

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "", "", List.of()),
                "The report is validated and cannot be edited; add an addendum instead",
                "The findings are required",
                "The impression is required");
        assertSame(existing, reports.findById("REP-0001"));
    }

    // ==================== getReportsToValidate (TC09S-38 .. TC09S-42) ====================

    @Test
    @DisplayName("TC09S-38 returns other physicians' drafts oldest first and audits report ids")
    void returnsOtherPhysiciansDraftsOldestFirst() throws AccessDeniedException {
        ProcedureExecution e1 = execution("E1", "A1", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true);
        ProcedureExecution e2 = execution("E2", "A2", "P2", "T2", P1, LocalDateTime.of(2026, 11, 29, 9, 0), true);
        ProcedureExecution e3 = execution("E3", "A3", "P1", "T1", P2, LocalDateTime.of(2026, 11, 29, 7, 0), true);
        ProcedureExecution e4 = execution("E4", "A4", "P2", "T2", P1, LocalDateTime.of(2026, 11, 29, 6, 0), true);
        executions.save(e1);
        executions.save(e2);
        executions.save(e3);
        executions.save(e4);
        DiagnosticReport r2 = draft("REP-0002", "E2", "P2", P1, LocalDateTime.of(2026, 11, 29, 9, 0));
        DiagnosticReport r1 = draft("REP-0001", "E1", "P1", P1, LocalDateTime.of(2026, 11, 29, 8, 0));
        DiagnosticReport r3 = draft("REP-0003", "E3", "P1", P2, LocalDateTime.of(2026, 11, 29, 7, 0));
        DiagnosticReport r4 = validated("REP-0004", "E4", "P2", P1, P3, LocalDateTime.of(2026, 11, 29, 6, 0), NOW);
        reports.save(r2);
        reports.save(r1);
        reports.save(r3);
        reports.save(r4);

        List<ReportableExecutionView> rows = service.getReportsToValidate(P2);

        assertAll(
                () -> assertEquals(2, rows.size()),
                () -> assertSame(e1, rows.get(0).getExecution()),
                () -> assertEquals("Patient One", rows.get(0).getPatientName()),
                () -> assertEquals("CT Chest", rows.get(0).getTestTypeName()),
                () -> assertSame(r1, rows.get(0).getReport()),
                () -> assertSame(e2, rows.get(1).getExecution()),
                () -> assertEquals("Patient Two", rows.get(1).getPatientName()),
                () -> assertEquals("MRI Brain", rows.get(1).getTestTypeName()),
                () -> assertSame(r2, rows.get(1).getReport()),
                () -> assertEquals(List.of(new Audit(P2, "REPORTS_ACCESSED", "REPORTS:REP-0001,REP-0002")), audit));
    }

    @Test
    @DisplayName("TC09S-39 returns empty list when no drafts from other physicians exist")
    void returnsEmptyReportsToValidateList() throws AccessDeniedException {
        executions.save(execution("E1", "A1", "P1", "T1", P2, LocalDateTime.of(2026, 11, 29, 8, 0), true));
        executions.save(execution("E2", "A2", "P2", "T2", P1, LocalDateTime.of(2026, 11, 29, 9, 0), true));
        reports.save(draft("REP-0001", "E1", "P1", P2, T0));
        reports.save(validated("REP-0002", "E2", "P2", P1, P3, T0, NOW));

        List<ReportableExecutionView> rows = service.getReportsToValidate(P2);

        assertAll(
                () -> assertTrue(rows.isEmpty()),
                () -> assertEquals(2, reports.findAll().size()));
    }

    @Test
    @DisplayName("TC09S-40 denies getReportsToValidate without WRITE_REPORTS permission")
    void deniesReportsToValidateWithoutPermission() {
        assertDenied(() -> service.getReportsToValidate(STAFF));
    }

    @Test
    @DisplayName("TC09S-41 wraps missing patient ValidationException as IllegalStateException in getReportsToValidate")
    void wrapsMissingPatientInReportsToValidate() {
        executions.save(execution("E1", "A1", "P_MISSING", "T1", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true));
        reports.save(draft("REP-0001", "E1", "P_MISSING", P1, T0));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.getReportsToValidate(P2));

        assertAll(
                () -> assertInstanceOf(ValidationException.class, ex.getCause()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC09S-42 wraps missing test type ValidationException as IllegalStateException in getReportsToValidate")
    void wrapsMissingTestTypeInReportsToValidate() {
        executions.save(execution("E1", "A1", "P1", "T_MISSING", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true));
        reports.save(draft("REP-0001", "E1", "P1", P1, T0));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.getReportsToValidate(P2));

        assertAll(
                () -> assertInstanceOf(ValidationException.class, ex.getCause()),
                () -> assertTrue(audit.isEmpty()));
    }

    // ==================== validateReport (TC09S-43 .. TC09S-49) ====================

    @Test
    @DisplayName("TC09S-43 validates another physician's draft and audits REPORT_VALIDATED")
    void validatesOtherPhysiciansDraft() throws AccessDeniedException, ValidationException {
        DiagnosticReport original = new DiagnosticReport("REP-0001", "E1", "P1", P1, T0,
                "Findings", "Impression", List.of("A1-IMG-1"), ReportStatus.DRAFT, null, null);
        reports.save(original);

        DiagnosticReport result = service.validateReport(P2, "REP-0001");
        DiagnosticReport stored = reports.findById("REP-0001");

        assertAll(
                () -> assertEquals("REP-0001", result.getReportId()),
                () -> assertEquals("E1", result.getExecutionId()),
                () -> assertEquals("P1", result.getPatientId()),
                () -> assertEquals(P1, result.getAuthor()),
                () -> assertEquals(T0, result.getCreatedAt()),
                () -> assertEquals("Findings", result.getFindings()),
                () -> assertEquals("Impression", result.getImpression()),
                () -> assertEquals(List.of("A1-IMG-1"), result.getImageReferences()),
                () -> assertEquals(ReportStatus.VALIDATED, result.getStatus()),
                () -> assertEquals(P2, result.getValidator()),
                () -> assertEquals(NOW, result.getValidatedAt()),
                () -> assertSame(result, stored),
                () -> assertEquals(List.of(new Audit(P2, "REPORT_VALIDATED", "REPORT:REP-0001")), audit));
    }

    @Test
    @DisplayName("TC09S-44 denies validateReport before validation without WRITE_REPORTS")
    void deniesValidateReportBeforeValidation() {
        assertDenied(() -> service.validateReport(STAFF, null));
    }

    @Test
    @DisplayName("TC09S-45 requires reportId to validateReport")
    void requiresReportIdToValidate() {
        assertValidationErrors(() -> service.validateReport(P2, null), "The report is required");
        assertValidationErrors(() -> service.validateReport(P2, ""), "The report is required");
    }

    @Test
    @DisplayName("TC09S-46 rejects unknown reportId on validateReport")
    void rejectsUnknownReportOnValidate() {
        assertValidationErrors(() -> service.validateReport(P2, "REP-9999"),
                "There is no report with the id REP-9999");
    }

    @Test
    @DisplayName("TC09S-47 rejects validating an already validated report")
    void rejectsAlreadyValidatedReport() {
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P3, T0, T0.plusHours(1));
        reports.save(existing);

        assertValidationErrors(() -> service.validateReport(P2, "REP-0001"),
                "The report REP-0001 is already validated");
        assertSame(existing, reports.findById("REP-0001"));
    }

    @Test
    @DisplayName("TC09S-48 rejects validating own draft report")
    void rejectsValidatingOwnReport() {
        DiagnosticReport existing = draft("REP-0001", "E1", "P1", P1, T0);
        reports.save(existing);

        assertValidationErrors(() -> service.validateReport(P1, "REP-0001"),
                "You cannot validate your own report; another physician must review it");
        assertAll(
                () -> assertSame(existing, reports.findById("REP-0001")),
                () -> assertEquals(ReportStatus.DRAFT, reports.findById("REP-0001").getStatus()));
    }

    @Test
    @DisplayName("TC09S-49 collects already validated and own report errors on validateReport")
    void collectsAlreadyValidatedAndOwnReportErrors() {
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P2, T0, NOW);
        reports.save(existing);

        assertValidationErrors(() -> service.validateReport(P1, "REP-0001"),
                "The report REP-0001 is already validated",
                "You cannot validate your own report; another physician must review it");
        assertSame(existing, reports.findById("REP-0001"));
    }

    // ==================== addAddendum (TC09S-50 .. TC09S-59) ====================

    @Test
    @DisplayName("TC09S-50 adds first addendum to validated report without changing report")
    void addsFirstAddendumToValidatedReport() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P2, T0, T0.plusHours(1));
        reports.save(existing);

        Addendum added = service.addAddendum(P1, "REP-0001", "Follow-up CT recommended");
        Addendum stored = addenda.findById("ADD-0001");

        assertAll(
                () -> assertEquals("ADD-0001", added.getAddendumId()),
                () -> assertEquals("REP-0001", added.getReportId()),
                () -> assertEquals(P1, added.getAuthor()),
                () -> assertEquals(NOW, added.getAddedAt()),
                () -> assertEquals("Follow-up CT recommended", added.getText()),
                () -> assertSame(added, stored),
                () -> assertSame(existing, reports.findById("REP-0001")),
                () -> assertEquals(List.of(new Audit(P1, "ADDENDUM_ADDED", "REPORT:REP-0001")), audit));
    }

    @Test
    @DisplayName("TC09S-51 adds second addendum at maximum 2000 characters and retains first")
    void addsSecondAddendumAtMaximumLength() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P2, T0, T0.plusHours(1));
        Addendum first = new Addendum("ADD-0001", "REP-0001", P1, T0.plusHours(2), "First note");
        reports.save(existing);
        addenda.save(first);
        String maxText = "a".repeat(2000);

        Addendum added = service.addAddendum(P1, "REP-0001", maxText);

        assertAll(
                () -> assertEquals("ADD-0002", added.getAddendumId()),
                () -> assertEquals("REP-0001", added.getReportId()),
                () -> assertEquals(P1, added.getAuthor()),
                () -> assertEquals(NOW, added.getAddedAt()),
                () -> assertEquals(maxText, added.getText()),
                () -> assertSame(first, addenda.findById("ADD-0001")),
                () -> assertSame(added, addenda.findById("ADD-0002")),
                () -> assertSame(existing, reports.findById("REP-0001")),
                () -> assertEquals(List.of(new Audit(P1, "ADDENDUM_ADDED", "REPORT:REP-0001")), audit));
    }

    @Test
    @DisplayName("TC09S-52 denies addAddendum before validation without WRITE_REPORTS")
    void deniesAddAddendumBeforeValidation() {
        assertDenied(() -> service.addAddendum(STAFF, null, null));
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-53 requires reportId to addAddendum and stops early")
    void requiresReportIdToAddAddendum() {
        assertValidationErrors(() -> service.addAddendum(P1, null, ""), "The report is required");
        assertValidationErrors(() -> service.addAddendum(P1, "", ""), "The report is required");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-54 rejects unknown reportId on addAddendum and stops early")
    void rejectsUnknownReportOnAddAddendum() {
        assertValidationErrors(() -> service.addAddendum(P1, "REP-9999", ""),
                "There is no report with the id REP-9999");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-55 rejects adding an addendum to a draft report")
    void rejectsAddendumOnDraftReport() {
        executions.save(performedE1());
        reports.save(draft("REP-0001", "E1", "P1", P1, T0));

        assertValidationErrors(() -> service.addAddendum(P1, "REP-0001", "Note"),
                "The report is still a draft; edit the draft instead");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-56 rejects adding an addendum by an unassigned physician")
    void rejectsAddendumByUnassignedPhysician() {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P2, T0, NOW));

        assertValidationErrors(() -> service.addAddendum(P2, "REP-0001", "Note"),
                "The patient of report REP-0001 is not assigned to you");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-57 requires addendum text")
    void requiresAddendumText() {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P2, T0, NOW));

        assertValidationErrors(() -> service.addAddendum(P1, "REP-0001", null), "The addendum text is required");
        assertValidationErrors(() -> service.addAddendum(P1, "REP-0001", ""), "The addendum text is required");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-58 rejects addendum text longer than 2000 characters")
    void rejectsLongAddendumText() {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P2, T0, NOW));

        assertValidationErrors(() -> service.addAddendum(P1, "REP-0001", "a".repeat(2001)),
                "The addendum must be at most 2000 characters");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-59 collects draft, unassigned and blank text errors on addAddendum")
    void collectsDraftUnassignedAndBlankTextErrorsOnAddendum() {
        executions.save(performedE1());
        reports.save(draft("REP-0001", "E1", "P1", P1, T0));

        assertValidationErrors(() -> service.addAddendum(P2, "REP-0001", ""),
                "The report is still a draft; edit the draft instead",
                "The patient of report REP-0001 is not assigned to you",
                "The addendum text is required");
        assertTrue(addenda.findAll().isEmpty());
    }

    // ==================== Plan Q9 (TC09S-60 .. TC09S-62) ====================

    @Test
    @DisplayName("TC09S-60 skips getStudy when unassigned on saveDraft")
    void skipsGetStudyWhenUnassignedOnSaveDraft() {
        executions.save(performedE1());

        assertValidationErrors(
                () -> service.saveDraft(P2, "E1", "Normal chest", "No acute findings", List.of("A1-IMG-1")),
                "The patient of procedure E1 is not assigned to you");
        assertAll(
                () -> assertTrue(studyReads.isEmpty()),
                () -> assertTrue(reports.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-61 skips getStudy when findings are invalid on saveDraft")
    void skipsGetStudyWhenFindingsInvalidOnSaveDraft() {
        executions.save(performedE1());

        assertValidationErrors(
                () -> service.saveDraft(P1, "E1", "", "No acute findings", List.of("OTHER-IMG-9")),
                "The findings are required");
        assertAll(
                () -> assertTrue(studyReads.isEmpty()),
                () -> assertTrue(reports.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-62 skips getStudy when report is already validated on saveDraft")
    void skipsGetStudyWhenReportAlreadyValidatedOnSaveDraft() {
        executions.save(performedE1());
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P2, T0, NOW);
        reports.save(existing);

        assertValidationErrors(
                () -> service.saveDraft(P1, "E1", "New findings", "New impression", List.of("A1-IMG-1")),
                "The report is validated and cannot be edited; add an addendum instead");
        assertAll(
                () -> assertTrue(studyReads.isEmpty()),
                () -> assertSame(existing, reports.findById("REP-0001")));
    }

    // ==================== Confirmed behaviours: Plan Q10 & Q11 (TC09S-63 .. TC09S-83) ====================

    @Test
    @DisplayName("TC09S-63 orders saveDraft errors in check order")
    void ordersSaveDraftErrorsInCheckOrder() {
        executions.save(unperformedE4());
        DiagnosticReport existing = validated("REP-0001", "E4", "P1", P1, P2, T0, NOW);
        reports.save(existing);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.saveDraft(P2, "E4", "", "", List.of()));

        assertAll(
                () -> assertEquals(List.of(
                        "The procedure E4 was not performed, so it cannot have a report",
                        "The patient of procedure E4 is not assigned to you",
                        "The report is validated and cannot be edited; add an addendum instead",
                        "The findings are required",
                        "The impression is required"), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertSame(existing, reports.findById("REP-0001")));
    }

    @Test
    @DisplayName("TC09S-64 orders validateReport errors in check order")
    void ordersValidateReportErrorsInCheckOrder() {
        DiagnosticReport existing = validated("REP-0001", "E1", "P1", P1, P2, T0, NOW);
        reports.save(existing);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.validateReport(P1, "REP-0001"));

        assertAll(
                () -> assertEquals(List.of(
                        "The report REP-0001 is already validated",
                        "You cannot validate your own report; another physician must review it"), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertSame(existing, reports.findById("REP-0001")));
    }

    @Test
    @DisplayName("TC09S-65 orders addAddendum errors in check order")
    void ordersAddAddendumErrorsInCheckOrder() {
        executions.save(performedE1());
        reports.save(draft("REP-0001", "E1", "P1", P1, T0));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.addAddendum(P2, "REP-0001", ""));

        assertAll(
                () -> assertEquals(List.of(
                        "The report is still a draft; edit the draft instead",
                        "The patient of report REP-0001 is not assigned to you",
                        "The addendum text is required"), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(addenda.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-66 rejects spaces-only identifiers across operations")
    void rejectsSpacesOnlyIdentifiers() {
        assertValidationErrors(() -> service.openReport(P1, "   "), "The procedure is required");
        assertValidationErrors(() -> service.saveDraft(P1, "   ", "Findings", "Impression", List.of()),
                "The procedure is required");
        assertValidationErrors(() -> service.validateReport(P2, "   "), "The report is required");
        assertValidationErrors(() -> service.addAddendum(P1, "   ", "Note"), "The report is required");
        assertAll(
                () -> assertTrue(reports.findAll().isEmpty()),
                () -> assertTrue(addenda.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-67 rejects spaces-only findings and impression on saveDraft")
    void rejectsSpacesOnlyFindingsAndImpression() {
        executions.save(performedE1());

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "   ", "   ", List.of()),
                "The findings are required", "The impression is required");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-68 keeps surrounding spaces in draft findings and impression")
    void keepsSurroundingSpacesInDraftText() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());

        DiagnosticReport saved = service.saveDraft(P1, "E1", "  Normal chest  ", "  No acute findings  ", List.of());

        assertSavedDraft(saved, "REP-0001", "E1", "P1", P1, NOW, "  Normal chest  ", "  No acute findings  ",
                List.of());
    }

    @Test
    @DisplayName("TC09S-69 counts surrounding spaces toward draft text length limits")
    void countsSurroundingSpacesTowardDraftTextLimits() {
        executions.save(performedE1());
        String findings = " " + "f".repeat(3999) + " ";
        String impression = " " + "i".repeat(3999) + " ";

        assertValidationErrors(() -> service.saveDraft(P1, "E1", findings, impression, List.of()),
                "The findings must be at most 4000 characters",
                "The impression must be at most 4000 characters");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-70 rejects spaces-only addendum text")
    void rejectsSpacesOnlyAddendumText() {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P2, T0, NOW));

        assertValidationErrors(() -> service.addAddendum(P1, "REP-0001", "   "), "The addendum text is required");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-71 keeps surrounding spaces in addendum text")
    void keepsSurroundingSpacesInAddendumText() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P2, T0, NOW));

        Addendum added = service.addAddendum(P1, "REP-0001", "  Follow-up CT  ");

        assertAll(
                () -> assertEquals("ADD-0001", added.getAddendumId()),
                () -> assertEquals("  Follow-up CT  ", added.getText()),
                () -> assertSame(added, addenda.findById("ADD-0001")));
    }

    @Test
    @DisplayName("TC09S-72 counts surrounding spaces toward addendum length limit")
    void countsSurroundingSpacesTowardAddendumLimit() {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P2, T0, NOW));
        String text = " " + "a".repeat(1999) + " ";

        assertValidationErrors(() -> service.addAddendum(P1, "REP-0001", text),
                "The addendum must be at most 2000 characters");
        assertTrue(addenda.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-73 rejects null image reference in saveDraft")
    void rejectsNullImageReferenceInSaveDraft() {
        executions.save(performedE1());
        List<String> imagesWithNull = Arrays.asList("A1-IMG-1", null);

        assertValidationErrors(() -> service.saveDraft(P1, "E1", "Findings", "Impression", imagesWithNull),
                "The image null does not belong to the study of this procedure");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC09S-74 reports duplicate invalid image references in saveDraft")
    void reportsDuplicateInvalidImageReferences() {
        executions.save(performedE1());

        ValidationException ex = assertThrows(ValidationException.class, () -> service.saveDraft(
                P1, "E1", "Findings", "Impression", List.of("OTHER-IMG-9", "OTHER-IMG-9")));

        assertAll(
                () -> assertEquals(List.of(
                        "The image OTHER-IMG-9 does not belong to the study of this procedure",
                        "The image OTHER-IMG-9 does not belong to the study of this procedure"), ex.getErrors()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(reports.findAll().isEmpty()));
    }

    @Test
    @DisplayName("TC09S-75 keeps duplicate valid image references in saveDraft")
    void keepsDuplicateValidImageReferences() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());

        DiagnosticReport saved = service.saveDraft(
                P1, "E1", "Findings", "Impression", List.of("A1-IMG-1", "A1-IMG-1"));

        assertSavedDraft(saved, "REP-0001", "E1", "P1", P1, NOW, "Findings", "Impression",
                List.of("A1-IMG-1", "A1-IMG-1"));
    }

    @Test
    @DisplayName("TC09S-76 returns pre-seeded addenda in stored order on openReport")
    void returnsPreSeededAddendaInStoredOrder() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        DiagnosticReport report = validated("REP-0001", "E1", "P1", P1, P2, T0, T0.plusHours(1));
        reports.save(report);
        Addendum later = new Addendum("ADD-0002", "REP-0001", P1, LocalDateTime.of(2026, 11, 29, 10, 0), "Later");
        Addendum earlier = new Addendum("ADD-0001", "REP-0001", P1, LocalDateTime.of(2026, 11, 29, 9, 0), "Earlier");
        addenda.save(later);
        addenda.save(earlier);

        ReportWorkspaceView view = service.openReport(P1, "E1");

        assertEquals(List.of(later, earlier), view.getAddenda());
    }

    @Test
    @DisplayName("TC09S-77 keeps stored order on executedAt tie in getMyReportableExecutions")
    void keepsStoredOrderOnExecutedAtTie() throws AccessDeniedException {
        LocalDateTime sameTime = LocalDateTime.of(2026, 11, 29, 9, 0);
        executions.save(execution("E1", "A1", "P1", "T1", P1, sameTime, true));
        executions.save(execution("E2", "A2", "P2", "T2", P1, sameTime, true));

        List<ReportableExecutionView> rows = service.getMyReportableExecutions(P1);

        assertEquals(List.of("E1", "E2"), rows.stream().map(r -> r.getExecution().getExecutionId()).toList());
    }

    @Test
    @DisplayName("TC09S-78 keeps stored order on createdAt tie in getReportsToValidate")
    void keepsStoredOrderOnCreatedAtTie() throws AccessDeniedException {
        executions.save(execution("E1", "A1", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true));
        executions.save(execution("E2", "A2", "P2", "T2", P1, LocalDateTime.of(2026, 11, 29, 9, 0), true));
        reports.save(draft("REP-0002", "E2", "P2", P1, T0));
        reports.save(draft("REP-0001", "E1", "P1", P1, T0));

        List<ReportableExecutionView> rows = service.getReportsToValidate(P2);

        assertEquals(List.of("REP-0002", "REP-0001"), rows.stream().map(r -> r.getReport().getReportId()).toList());
    }

    @Test
    @DisplayName("TC09S-79 audits empty PATIENTS target when no reportable executions exist")
    void auditsEmptyPatientsTargetWhenNoReportableExecutions() throws AccessDeniedException {
        executions.save(unperformedE4());

        List<ReportableExecutionView> rows = service.getMyReportableExecutions(P1);

        assertAll(
                () -> assertTrue(rows.isEmpty()),
                () -> assertEquals(List.of(new Audit(P1, "REPORTS_ACCESSED", "PATIENTS:")), audit));
    }

    @Test
    @DisplayName("TC09S-80 audits empty REPORTS target when no reports to validate exist")
    void auditsEmptyReportsTargetWhenNoReportsToValidate() throws AccessDeniedException {
        reports.save(draft("REP-0001", "E1", "P1", P2, T0));

        List<ReportableExecutionView> rows = service.getReportsToValidate(P2);

        assertAll(
                () -> assertTrue(rows.isEmpty()),
                () -> assertEquals(List.of(new Audit(P2, "REPORTS_ACCESSED", "REPORTS:")), audit));
    }

    @Test
    @DisplayName("TC09S-81 generates report ids from 1 skipping stored ids")
    void generatesReportIdsFromOneSkippingStoredIds() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        executions.save(execution("E2", "A2", "P2", "T2", P1, LocalDateTime.of(2026, 11, 29, 9, 0), true));
        reports.save(draft("REP-0001", "E3", "P1", P1, T0));
        reports.save(draft("REP-0003", "E4", "P1", P1, T0));

        DiagnosticReport first = service.saveDraft(P1, "E1", "Findings 1", "Impression 1", List.of());
        DiagnosticReport second = service.saveDraft(P1, "E2", "Findings 2", "Impression 2", List.of());

        assertAll(
                () -> assertEquals("REP-0002", first.getReportId()),
                () -> assertEquals("REP-0004", second.getReportId()));
    }

    @Test
    @DisplayName("TC09S-82 expands report id width to five digits after REP-9999")
    void expandsReportIdWidthToFiveDigitsAfter9999() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        for (int i = 1; i <= 9999; i++) {
            String id = String.format("REP-%04d", i);
            reports.save(draft(id, "EX-" + i, "P1", P1, T0));
        }

        DiagnosticReport saved = service.saveDraft(P1, "E1", "Findings", "Impression", List.of());

        assertEquals("REP-10000", saved.getReportId());
    }

    @Test
    @DisplayName("TC09S-83 generates addendum ids from 1 skipping stored ids")
    void generatesAddendumIdsFromOneSkippingStoredIds() throws AccessDeniedException, ValidationException {
        executions.save(performedE1());
        reports.save(validated("REP-0001", "E1", "P1", P1, P2, T0, NOW));
        addenda.save(new Addendum("ADD-0001", "REP-0001", P1, T0, "First"));
        addenda.save(new Addendum("ADD-0003", "REP-0001", P1, T0, "Third"));

        Addendum first = service.addAddendum(P1, "REP-0001", "Second");
        Addendum second = service.addAddendum(P1, "REP-0001", "Fourth");

        assertAll(
                () -> assertEquals("ADD-0002", first.getAddendumId()),
                () -> assertEquals("ADD-0004", second.getAddendumId()));
    }

    // ==================== Helpers ====================

    private void assertDenied(Executable call) {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class, call);
        assertAll(
                () -> assertEquals(STAFF, ex.getRequester()),
                () -> assertEquals("Access denied to " + STAFF, ex.getMessage()),
                () -> assertEquals(List.of(new Read(STAFF, PERMISSION)), permissionChecks),
                () -> assertEquals(List.of(new Audit(STAFF, "ACCESS_DENIED", PERMISSION)), audit));
    }

    private void assertValidationErrors(Executable call, String... expectedMessages) {
        int auditBefore = audit.size();
        ValidationException ex = assertThrows(ValidationException.class, call);
        assertAll(
                () -> assertEquals(expectedMessages.length, ex.getErrors().size()),
                () -> assertEquals(Set.of(expectedMessages), Set.copyOf(ex.getErrors())),
                () -> assertEquals(auditBefore, audit.size()));
    }

    private void assertSavedDraft(DiagnosticReport saved, String reportId, String executionId, String patientId,
            String author, LocalDateTime createdAt, String findings, String impression, List<String> images) {
        DiagnosticReport byId = reports.findById(reportId);
        DiagnosticReport byExecution = reports.findByExecution(executionId);
        assertAll(
                () -> assertEquals(reportId, saved.getReportId()),
                () -> assertEquals(executionId, saved.getExecutionId()),
                () -> assertEquals(patientId, saved.getPatientId()),
                () -> assertEquals(author, saved.getAuthor()),
                () -> assertEquals(createdAt, saved.getCreatedAt()),
                () -> assertEquals(findings, saved.getFindings()),
                () -> assertEquals(impression, saved.getImpression()),
                () -> assertEquals(images, saved.getImageReferences()),
                () -> assertEquals(ReportStatus.DRAFT, saved.getStatus()),
                () -> assertNull(saved.getValidator()),
                () -> assertNull(saved.getValidatedAt()),
                () -> assertSame(saved, byId),
                () -> assertSame(saved, byExecution),
                () -> assertEquals(List.of(new Audit(author, "REPORT_SAVED", "REPORT:" + reportId)), audit));
    }

    private static ProcedureExecution performedE1() {
        return execution("E1", "A1", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 8, 0), true);
    }

    private static ProcedureExecution unperformedE4() {
        return execution("E4", "A4", "P1", "T1", P1, LocalDateTime.of(2026, 11, 29, 11, 0), false);
    }

    private static ProcedureExecution execution(String id, String appointmentId, String patientId, String testTypeId,
            String physician, LocalDateTime executedAt, boolean performed) {
        return new ProcedureExecution(id, appointmentId, patientId, testTypeId, physician, executedAt,
                performed, performed, performed, "", "", !performed, performed ? "" : "Patient did not attend");
    }

    private static DiagnosticReport draft(String reportId, String executionId, String patientId, String author,
            LocalDateTime createdAt) {
        return new DiagnosticReport(reportId, executionId, patientId, author, createdAt,
                "Findings", "Impression", List.of(), ReportStatus.DRAFT, null, null);
    }

    private static DiagnosticReport validated(String reportId, String executionId, String patientId, String author,
            String validator, LocalDateTime createdAt, LocalDateTime validatedAt) {
        return new DiagnosticReport(reportId, executionId, patientId, author, createdAt,
                "Findings", "Impression", List.of(), ReportStatus.VALIDATED, validator, validatedAt);
    }

    private static Patient patient(String id, String fullName) {
        return new Patient(id, "HC-" + id, "", fullName, LocalDate.of(1980, 1, 1), Sex.FEMALE,
                "Address", "600000000", "patient@example.com", true);
    }

    private static TestType testType(String id, String name) {
        return new TestType(id, name, "Imaging", "Room 1", 30, "Preparation", false, false, "",
                "ROUTINE", false, true);
    }

    @SuppressWarnings("unchecked")
    private static <T> T doubleOf(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler);
    }

    private record Audit(String actor, String action, String target) {
    }

    private record Read(String requester, String argument) {
    }
}
