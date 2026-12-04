package es.uclm.esi.iso2.server.portal.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureDetail;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureHistoryEntry;
import es.uclm.esi.iso2.common.reports.contracts.IPatientProcedureReadService;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.PerformedProcedureSummary;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ValidatedProcedureReport;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Verifies {@link PatientProcedureHistoryService} against the UC03 server test design (TC03S-01..20).
 * The tests were written by the agent at the request of David. The disabled tests mark where the code does not
 * match the test design table; they must not be adapted to the code.
 */
class PatientProcedureHistoryServiceTest {
    private static final String PATIENT_1 = "patient1";
    private static final String NO_PORTAL = "patientNoPortal";
    private static final String PORTAL_STAFF = "portalStaff";
    private static final String PHYSICIAN_1 = "physician1";
    private static final String PHYSICIAN_2 = "physician2";
    private static final String UNLINKED = "unlinkedPatient";
    private static final String PATIENT_ID = "PAT-1";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String ACCESS_DENIED = "ACCESS_DENIED";
    private static final String HISTORY_ACCESSED = "PROCEDURE_HISTORY_ACCESSED";
    private static final String PROCEDURE_ACCESSED = "PROCEDURE_ACCESSED";
    private static final String NO_LINKED_PATIENT = "No patient record is linked to this user account";
    private static final String REQUIRED = "The procedure is required";
    private static final String UNAVAILABLE = "Procedure unavailable.";

    private static final Role PATIENT_ROLE = new Role("PATIENT", "Patient", "Patient portal role");
    private static final Role PHYSICIAN_ROLE = new Role("PHYSICIAN", "Physician", "Clinical physician role");

    private static final Set<String> PERMISSION_HOLDERS = Set.of(PATIENT_1, UNLINKED);

    private final List<AuditEvent> auditEvents = new ArrayList<>();
    private final List<String> c7Calls = new ArrayList<>();

    private List<PerformedProcedureSummary> performedRows = new ArrayList<>(List.of(
            new PerformedProcedureSummary("E1", LocalDateTime.of(2026, 11, 20, 10, 0), "TT-01", PHYSICIAN_1, true),
            new PerformedProcedureSummary("E2", LocalDateTime.of(2026, 11, 25, 9, 0), "TT-02", PHYSICIAN_1, false),
            new PerformedProcedureSummary("E3", LocalDateTime.of(2026, 10, 2, 8, 30), "TT-02", PHYSICIAN_1, false)));
    private List<Addendum> e1Addenda = new ArrayList<>(List.of(
            new Addendum("A-1", "R-1", PHYSICIAN_1, LocalDateTime.of(2026, 11, 21, 9, 0), "First addendum")));
    private RuntimeException c7Failure;
    private boolean risDown;

    private final IRoleManagementService roleManagementService = doubleOf(IRoleManagementService.class,
            (proxy, method, args) -> switch (method.getName()) {
                case "hasPermission" -> {
                    String requester = (String) args[0];
                    String permission = (String) args[1];
                    yield requester != null && USE_PATIENT_PORTAL.equals(permission)
                            && PERMISSION_HOLDERS.contains(requester);
                }
                case "getRoles" -> rolesOf((String) args[0]);
                case "getLinkedPatientId" -> linkedPatientOf((String) args[0]);
                default -> throw new AssertionError("Unexpected C1 call: " + method.getName());
            });

    private final IPatientProcedureReadService procedureReadService = doubleOf(IPatientProcedureReadService.class,
            (proxy, method, args) -> {
                c7Calls.add(method.getName());
                if (c7Failure != null) {
                    throw c7Failure;
                }
                return switch (method.getName()) {
                    case "listPerformedProcedures" -> performedRows;
                    case "readValidatedReport" -> validatedReportOf((String) args[1]);
                    case "readProcedureStudy" -> studyOf((String) args[1]);
                    default -> throw new AssertionError("Unexpected C7 call: " + method.getName());
                };
            });

    private final ISystemParameterService systemParameterService = doubleOf(ISystemParameterService.class,
            (proxy, method, args) -> {
                if (!"getTestType".equals(method.getName())) {
                    throw new AssertionError("Unexpected C2 parameter call: " + method.getName());
                }
                String testTypeId = (String) args[1];
                return switch (testTypeId) {
                    case "TT-01" -> testType("TT-01", "Chest X-Ray");
                    case "TT-02" -> testType("TT-02", "MRI Brain");
                    default -> throw new ValidationException(
                            List.of("There is no test type with the id " + testTypeId));
                };
            });

    private final PatientProcedureHistoryService service = new PatientProcedureHistoryService(
            procedureReadService, systemParameterService, roleManagementService, this::recordAudit);

    @Test
    @DisplayName("TC03S-01 lists three procedures newest first with the report flag")
    void listsThreeProceduresNewestFirst() throws Exception {
        List<PatientProcedureHistoryEntry> entries = service.getCompletedProcedureHistory(PATIENT_1);

        assertEquals(List.of("E2", "E1", "E3"),
                entries.stream().map(PatientProcedureHistoryEntry::getExecutionId).toList());
        assertAll(
                () -> assertEquals(LocalDateTime.of(2026, 11, 25, 9, 0), entries.get(0).getExecutedAt()),
                () -> assertEquals("MRI Brain", entries.get(0).getTestTypeName()),
                () -> assertEquals(PHYSICIAN_1, entries.get(0).getPhysician()),
                () -> assertFalse(entries.get(0).isReportAvailable()),
                () -> assertEquals("Chest X-Ray", entries.get(1).getTestTypeName()),
                () -> assertEquals(LocalDateTime.of(2026, 11, 20, 10, 0), entries.get(1).getExecutedAt()),
                () -> assertEquals(PHYSICIAN_1, entries.get(1).getPhysician()),
                () -> assertTrue(entries.get(1).isReportAvailable()),
                () -> assertEquals(LocalDateTime.of(2026, 10, 2, 8, 30), entries.get(2).getExecutedAt()),
                () -> assertEquals("MRI Brain", entries.get(2).getTestTypeName()),
                () -> assertEquals(PHYSICIAN_1, entries.get(2).getPhysician()),
                () -> assertFalse(entries.get(2).isReportAvailable()));
    }

    @Test
    @DisplayName("TC03S-02 returns an empty list and still records the history access")
    void returnsEmptyListAndRecordsAccess() throws Exception {
        performedRows.clear();

        List<PatientProcedureHistoryEntry> entries = service.getCompletedProcedureHistory(PATIENT_1);

        assertTrue(entries.isEmpty());
        assertEquals(List.of(new AuditEvent(PATIENT_1, HISTORY_ACCESSED, "PATIENT:" + PATIENT_ID)), auditEvents);
    }

    @Test
    @DisplayName("TC03S-03 records one history access for three rows")
    void recordsOneHistoryAccessForThreeRows() throws Exception {
        List<PatientProcedureHistoryEntry> entries = service.getCompletedProcedureHistory(PATIENT_1);

        assertEquals(3, entries.size());
        assertEquals(List.of(new AuditEvent(PATIENT_1, HISTORY_ACCESSED, "PATIENT:" + PATIENT_ID)), auditEvents);
        // The history only reads the summaries of C7, never a report: no report content can reach the entries.
        assertEquals(List.of("listPerformedProcedures"), c7Calls);
    }

    @Test
    @DisplayName("TC03S-04 denies history without USE_PATIENT_PORTAL")
    void deniesHistoryWithoutPortalPermission() {
        assertDenied(NO_PORTAL, () -> service.getCompletedProcedureHistory(NO_PORTAL));
    }

    @Test
    @DisplayName("TC03S-05 denies history without PATIENT role")
    void deniesHistoryWithoutPatientRole() {
        assertDenied(PORTAL_STAFF, () -> service.getCompletedProcedureHistory(PORTAL_STAFF));
    }

    @Test
    @Disabled("Tabla: requester null o vacío da ValidationException. Código: C1 responde false y el servicio lanza AccessDeniedException")
    @DisplayName("TC03S-06 rejects null and blank requester before reading C7")
    void rejectsNullAndBlankRequester() {
        assertThrows(ValidationException.class, () -> service.getCompletedProcedureHistory(null));
        assertThrows(ValidationException.class, () -> service.getCompletedProcedureHistory(""));
        assertTrue(c7Calls.isEmpty());
    }

    @Test
    @DisplayName("TC03S-07 rejects an unlinked user without auditing the access")
    void rejectsUnlinkedUserWithoutAudit() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getCompletedProcedureHistory(UNLINKED));

        assertEquals(List.of(NO_LINKED_PATIENT), exception.getErrors());
        assertTrue(auditEvents.isEmpty());
        assertTrue(c7Calls.isEmpty());
    }

    @Test
    @DisplayName("TC03S-08 does not hide an unexpected C7 failure as an empty list")
    void doesNotHideUnexpectedC7Failure() {
        c7Failure = new IllegalStateException("C7 unavailable");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.getCompletedProcedureHistory(PATIENT_1));

        assertEquals("C7 unavailable", exception.getMessage());
    }

    @Test
    @DisplayName("TC03S-09 returns findings, addenda and image references of a validated report")
    void returnsValidatedReportWithAddendaAndImages() throws Exception {
        PatientProcedureDetail detail = service.openProcedure(PATIENT_1, "E1").orElseThrow();

        assertAll(
                () -> assertEquals("E1", detail.getExecutionId()),
                () -> assertEquals("Findings text", detail.getFindings()),
                () -> assertEquals("Impression text", detail.getImpression()),
                () -> assertEquals(List.of("First addendum"), detail.getAddenda()),
                () -> assertEquals(List.of("IMG-1", "IMG-2"), detail.getImageReferences()),
                () -> assertFalse(detail.isImagesUnavailable()));
        assertEquals(List.of(new AuditEvent(PATIENT_1, PROCEDURE_ACCESSED, "E1")), auditEvents);
    }

    @Test
    @DisplayName("TC03S-10 returns an empty addenda list when the validated report has no addenda")
    void returnsEmptyAddendaListWithoutAddenda() throws Exception {
        e1Addenda = List.of();

        PatientProcedureDetail detail = service.openProcedure(PATIENT_1, "E1").orElseThrow();

        assertTrue(detail.getAddenda().isEmpty());
    }

    @Test
    @Disabled("Tabla: informe no validado da detalle vacío. Código: openProcedure devuelve Optional.empty()")
    @DisplayName("TC03S-11 shows an empty detail for a procedure whose report is not validated")
    void showsEmptyDetailForNotValidatedReport() throws Exception {
        assertEmptyDetail("E2");
    }

    @Test
    @Disabled("Tabla: informe no validado da detalle vacío. Código: openProcedure devuelve Optional.empty()")
    @DisplayName("TC03S-12 shows an empty detail for a procedure without any report yet")
    void showsEmptyDetailForProcedureWithoutReport() throws Exception {
        assertEmptyDetail("E3");
    }

    @Test
    @DisplayName("TC03S-13 keeps the validated report visible when RIS/PACS is down")
    void keepsValidatedReportVisibleWhenImagesAreDown() throws Exception {
        // C7 catches the RIS/PACS failure and answers an empty study (PatientProcedureReadService, lines 98-99).
        risDown = true;

        PatientProcedureDetail detail = service.openProcedure(PATIENT_1, "E1").orElseThrow();

        assertAll(
                () -> assertEquals("Findings text", detail.getFindings()),
                () -> assertTrue(detail.isImagesUnavailable()),
                () -> assertTrue(detail.getImageReferences().isEmpty()));
        assertEquals(List.of(new AuditEvent(PATIENT_1, PROCEDURE_ACCESSED, "E1")), auditEvents);
    }

    @Test
    @DisplayName("TC03S-14 rejects blank and null execution id")
    void rejectsBlankOrNullExecutionId() {
        ValidationException blank = assertThrows(ValidationException.class,
                () -> service.openProcedure(PATIENT_1, ""));
        ValidationException nothing = assertThrows(ValidationException.class,
                () -> service.openProcedure(PATIENT_1, null));

        assertEquals(List.of(REQUIRED), blank.getErrors());
        assertEquals(List.of(REQUIRED), nothing.getErrors());
    }

    @Test
    @DisplayName("TC03S-15 hides a procedure of another patient as unavailable")
    void hidesProcedureOfAnotherPatient() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.openProcedure(PATIENT_1, "E9"));

        assertEquals(List.of(UNAVAILABLE), exception.getErrors());
    }

    @Test
    @DisplayName("TC03S-16 hides a non-existent procedure as unavailable")
    void hidesNonExistentProcedure() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.openProcedure(PATIENT_1, "E-404"));

        assertEquals(List.of(UNAVAILABLE), exception.getErrors());
    }

    @Test
    @DisplayName("TC03S-17 hides a procedure not performed yet as unavailable")
    void hidesProcedureNotPerformedYet() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.openProcedure(PATIENT_1, "E4"));

        assertEquals(List.of(UNAVAILABLE), exception.getErrors());
    }

    @Test
    @DisplayName("TC03S-18 denies detail without permission or without PATIENT role")
    void deniesDetailWithoutPermissionOrRole() {
        assertDenied(PHYSICIAN_1, () -> service.openProcedure(PHYSICIAN_1, "E1"));
        assertDenied(PORTAL_STAFF, () -> service.openProcedure(PORTAL_STAFF, "E1"));
    }

    @Test
    @DisplayName("TC03S-19 never puts report text or image data in the audit")
    void auditNeverContainsReportText() throws Exception {
        service.getCompletedProcedureHistory(PATIENT_1);
        service.openProcedure(PATIENT_1, "E1");

        String audit = auditEvents.toString();
        assertFalse(audit.contains("Findings text"));
        assertFalse(audit.contains("Impression text"));
        assertFalse(audit.contains("IMG-1"));
    }

    @Test
    @DisplayName("TC03S-20 records two accesses when the same procedure is opened twice")
    void recordsEachOpeningOfSameProcedure() throws Exception {
        service.openProcedure(PATIENT_1, "E1");
        service.openProcedure(PATIENT_1, "E1");

        assertEquals(List.of(new AuditEvent(PATIENT_1, PROCEDURE_ACCESSED, "E1"),
                new AuditEvent(PATIENT_1, PROCEDURE_ACCESSED, "E1")), auditEvents);
    }

    private void assertEmptyDetail(String executionId) throws Exception {
        PatientProcedureDetail detail = service.openProcedure(PATIENT_1, executionId).orElseThrow();

        assertAll(
                () -> assertTrue(detail.getAddenda().isEmpty()),
                () -> assertTrue(detail.getImageReferences().isEmpty()));
        assertFalse(c7Calls.contains("readProcedureStudy"));
        assertEquals(List.of(new AuditEvent(PATIENT_1, PROCEDURE_ACCESSED, executionId)), auditEvents);
    }

    private void assertDenied(String requester, Executable action) {
        AccessDeniedException exception = assertThrows(AccessDeniedException.class, action);

        assertEquals(requester, exception.getRequester());
        assertEquals(List.of(new AuditEvent(requester, ACCESS_DENIED, USE_PATIENT_PORTAL)), auditEvents);
        assertTrue(c7Calls.isEmpty());
        auditEvents.clear();
        c7Calls.clear();
    }

    private Optional<ValidatedProcedureReport> validatedReportOf(String executionId) throws ValidationException {
        if (executionId == null || executionId.isBlank()) {
            throw new ValidationException(List.of(REQUIRED));
        }
        return switch (executionId) {
            case "E1" -> Optional.of(new ValidatedProcedureReport(validatedReport(), e1Addenda));
            case "E2", "E3" -> Optional.empty();
            default -> throw new ValidationException(List.of(UNAVAILABLE));
        };
    }

    private Optional<ImagingStudy> studyOf(String executionId) {
        if (risDown || !"E1".equals(executionId)) {
            return Optional.empty();
        }
        return Optional.of(new ImagingStudy("ST-1", "CR", LocalDate.of(2026, 11, 20), List.of("IMG-1", "IMG-2")));
    }

    private static DiagnosticReport validatedReport() {
        return new DiagnosticReport("R-1", "E1", PATIENT_ID, PHYSICIAN_1, LocalDateTime.of(2026, 11, 20, 10, 30),
                "Findings text", "Impression text", List.of("IMG-1", "IMG-2"), ReportStatus.VALIDATED,
                PHYSICIAN_2, LocalDateTime.of(2026, 11, 20, 12, 0));
    }

    private static List<Role> rolesOf(String requester) {
        if (requester == null) {
            return List.of();
        }
        return switch (requester) {
            case PATIENT_1, NO_PORTAL, UNLINKED -> List.of(PATIENT_ROLE);
            case PHYSICIAN_1, PORTAL_STAFF -> List.of(PHYSICIAN_ROLE);
            default -> List.of();
        };
    }

    private static String linkedPatientOf(String requester) {
        return PATIENT_1.equals(requester) || NO_PORTAL.equals(requester) ? PATIENT_ID : null;
    }

    private static TestType testType(String id, String name) {
        return new TestType(id, name, "XR", "Room 1", 20, "Standard preparation",
                false, false, "Standard safety", "NORMAL", true, true);
    }

    private void recordAudit(String user, String action, String resource) {
        auditEvents.add(new AuditEvent(user, action, resource));
    }

    private static <T> T doubleOf(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private record AuditEvent(String user, String action, String resource) {
    }
}
