package es.uclm.esi.iso2.server.portal.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineReadService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.contracts.IPatientFollowUpReadService;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OpenFollowUpSchedule;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpNeedView;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Verifies {@link PatientFollowUpService} against the UC05 server T.04 test design.
 */
class PatientFollowUpServiceTest {
    private static final String PATIENT_1 = "patient1";
    private static final String PHYSICIAN_1 = "physician1";
    private static final String PORTAL_STAFF = "portalStaff";
    private static final String INACTIVE_PATIENT = "inactivePatient";
    private static final String UNLINKED_PATIENT = "unlinkedPatient";
    private static final String BLANK_LINKED_PATIENT = "blankLinkedPatient";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String ACCESS_DENIED = "ACCESS_DENIED";
    private static final String FOLLOW_UPS_ACCESSED = "FOLLOW_UPS_ACCESSED";
    private static final String NO_LINKED_PATIENT = "No patient record is linked to this user account";
    private static final LocalDate REFERENCE_DATE = LocalDate.of(2026, 12, 1);

    private static final Role PATIENT_ROLE = new Role("PATIENT", "Patient", "Patient portal role");
    private static final Role PHYSICIAN_ROLE = new Role("PHYSICIAN", "Physician", "Clinical physician role");

    private static final Set<String> USERS_WITH_PORTAL_PERMISSION = Set.of(
            PATIENT_1, PORTAL_STAFF, UNLINKED_PATIENT, BLANK_LINKED_PATIENT);

    private final List<String> linkedPatientCalls = new ArrayList<>();
    private final List<String> followUpReadCalls = new ArrayList<>();
    private final List<TestTypeCall> testTypeCalls = new ArrayList<>();
    private final List<GuidelineCall> guidelineCalls = new ArrayList<>();
    private final List<AuditEvent> auditEvents = new ArrayList<>();

    private List<OpenFollowUpSchedule> c4Schedules = List.of();
    private Exception c4Failure;
    private Exception testTypeFailure;
    private final Map<String, Optional<String>> guidelinesByType = new HashMap<>(Map.of(
            "TT-01", Optional.of("Annual follow-up per SESCAM protocol."),
            "TT-02", Optional.empty(),
            "TT-03", Optional.of("Protocol for TT-03"),
            "TT-BLANK", Optional.of("   ")));

    private final IRoleManagementService roleManagementService = doubleOf(IRoleManagementService.class,
            (proxy, method, args) -> switch (method.getName()) {
                case "hasPermission" -> {
                    String requester = (String) args[0];
                    String permission = (String) args[1];
                    yield requester != null && USE_PATIENT_PORTAL.equals(permission)
                            && USERS_WITH_PORTAL_PERMISSION.contains(requester);
                }
                case "getRoles" -> rolesOf((String) args[0]);
                case "getLinkedPatientId" -> {
                    String requester = (String) args[0];
                    linkedPatientCalls.add(requester);
                    yield linkedPatientOf(requester);
                }
                default -> throw new AssertionError("Unexpected C1 call: " + method.getName());
            });

    private final IPatientFollowUpReadService followUpReadService = requester -> {
        followUpReadCalls.add(requester);
        if (c4Failure instanceof AccessDeniedException accessDenied) {
            throw accessDenied;
        }
        if (c4Failure instanceof ValidationException validationException) {
            throw validationException;
        }
        return c4Schedules;
    };

    private final ISystemParameterService systemParameterService = doubleOf(ISystemParameterService.class,
            (proxy, method, args) -> {
                if (!"getTestType".equals(method.getName())) {
                    throw new AssertionError("Unexpected C2 parameter call: " + method.getName());
                }
                String requester = (String) args[0];
                String testTypeId = (String) args[1];
                testTypeCalls.add(new TestTypeCall(requester, testTypeId));
                if (testTypeFailure instanceof AccessDeniedException accessDenied) {
                    throw accessDenied;
                }
                if (testTypeFailure instanceof ValidationException validationException) {
                    throw validationException;
                }
                return switch (testTypeId) {
                    case "TT-01" -> testType("TT-01", "Chest X-Ray");
                    case "TT-02" -> testType("TT-02", "MRI Brain");
                    case "TT-MISSING" -> throw new ValidationException(
                            List.of("There is no test type with the id TT-MISSING"));
                    default -> throw new AssertionError("Unexpected testTypeId in C2 double: " + testTypeId);
                };
            });

    private final IClinicalGuidelineReadService guidelineReadService = (requester, testTypeId) -> {
        guidelineCalls.add(new GuidelineCall(requester, testTypeId));
        if (testTypeId == null || testTypeId.isBlank()) {
            throw new ValidationException(List.of("The test type is required"));
        }
        Optional<String> guideline = guidelinesByType.get(testTypeId);
        if (guideline == null) {
            throw new ValidationException(List.of("There is no test type with the id " + testTypeId));
        }
        return guideline;
    };

    private final PatientFollowUpService service = new PatientFollowUpService(
            followUpReadService, guidelineReadService, systemParameterService, roleManagementService,
            this::recordAudit);

    @Test
    @DisplayName("TC05S-01 denies follow-ups without USE_PATIENT_PORTAL permission")
    void deniesFollowUpsWithoutPortalPermission() {
        assertDenied(PHYSICIAN_1, () -> service.getMyFollowUps(PHYSICIAN_1));
    }

    @Test
    @DisplayName("TC05S-02 denies follow-ups without PATIENT role")
    void deniesFollowUpsWithoutPatientRole() {
        assertDenied(PORTAL_STAFF, () -> service.getMyFollowUps(PORTAL_STAFF));
    }

    @Test
    @DisplayName("TC05S-03 denies follow-ups for inactive patient")
    void deniesFollowUpsForInactivePatient() {
        assertDenied(INACTIVE_PATIENT, () -> service.getMyFollowUps(INACTIVE_PATIENT));
    }

    @Test
    @DisplayName("TC05S-04 denies follow-ups for null requester")
    void deniesFollowUpsForNullRequester() {
        assertDenied(null, () -> service.getMyFollowUps(null));
    }

    @Test
    @DisplayName("TC05S-05 rejects follow-ups when linked patient is null")
    void rejectsFollowUpsWhenLinkedPatientIsNull() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getMyFollowUps(UNLINKED_PATIENT));

        assertEquals(List.of(NO_LINKED_PATIENT), exception.getErrors());
        assertTrue(auditEvents.isEmpty());
        assertTrue(followUpReadCalls.isEmpty());
        assertTrue(testTypeCalls.isEmpty());
    }

    @Test
    @DisplayName("TC05S-06 rejects follow-ups when linked patient is blank")
    void rejectsFollowUpsWhenLinkedPatientIsBlank() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getMyFollowUps(BLANK_LINKED_PATIENT));

        assertEquals(List.of(NO_LINKED_PATIENT), exception.getErrors());
        assertTrue(auditEvents.isEmpty());
        assertTrue(followUpReadCalls.isEmpty());
        assertTrue(testTypeCalls.isEmpty());
    }

    @Test
    @DisplayName("TC05S-07 returns empty list and audits when patient has no follow-ups")
    void returnsEmptyListAndAuditsWhenPatientHasNoFollowUps() throws Exception {
        c4Schedules = List.of();

        List<PatientFollowUpView> result = service.getMyFollowUps(PATIENT_1);

        assertTrue(result.isEmpty());
        assertEquals(List.of(PATIENT_1), followUpReadCalls);
        assertTrue(testTypeCalls.isEmpty());
        assertFollowUpAccessAudit(PATIENT_1, "P-0001");
    }

    @Test
    @DisplayName("TC05S-08 retains follow-up order with no open needs")
    void retainsFollowUpOrderWithNoOpenNeeds() throws Exception {
        c4Schedules = List.of(new OpenFollowUpSchedule(followUpOrder("ORD-0001", "TT-01", 6), List.of()));

        List<PatientFollowUpView> result = service.getMyFollowUps(PATIENT_1);

        assertEquals(1, result.size());
        PatientFollowUpView view = result.get(0);
        assertAll(
                () -> assertEquals("ORD-0001", view.getOrderId()),
                () -> assertEquals("TT-01", view.getTestTypeId()),
                () -> assertEquals("Chest X-Ray", view.getTestTypeName()),
                () -> assertEquals(6, view.getRecurrenceIntervalMonths()),
                () -> assertTrue(view.getOpenNeeds().isEmpty()));
        assertFollowUpAccessAudit(PATIENT_1, "P-0001");
    }

    @Test
    @DisplayName("TC05S-09 maps follow-up order and open needs with booked state in C4 order")
    void mapsFollowUpOrderAndOpenNeedsWithBookedState() throws Exception {
        List<SchedulingNeed> openNeeds = List.of(
                new SchedulingNeed("NEED-0001", "ORD-0001", LocalDate.of(2026, 11, 30), SchedulingNeedStatus.PENDING),
                new SchedulingNeed("NEED-0002", "ORD-0001", LocalDate.of(2026, 12, 1), SchedulingNeedStatus.BOOKED),
                new SchedulingNeed("NEED-0003", "ORD-0001", LocalDate.of(2026, 12, 15), SchedulingNeedStatus.PENDING));
        c4Schedules = List.of(new OpenFollowUpSchedule(followUpOrder("ORD-0001", "TT-01", 3), openNeeds));

        List<PatientFollowUpView> result = service.getMyFollowUps(PATIENT_1);

        assertEquals(1, result.size());
        PatientFollowUpView view = result.get(0);
        assertAll(
                () -> assertEquals("ORD-0001", view.getOrderId()),
                () -> assertEquals("TT-01", view.getTestTypeId()),
                () -> assertEquals("Chest X-Ray", view.getTestTypeName()),
                () -> assertEquals(3, view.getRecurrenceIntervalMonths()),
                () -> assertEquals(3, view.getOpenNeeds().size()));
        PatientFollowUpNeedView first = view.getOpenNeeds().get(0);
        PatientFollowUpNeedView second = view.getOpenNeeds().get(1);
        PatientFollowUpNeedView third = view.getOpenNeeds().get(2);
        assertAll(
                () -> assertEquals(LocalDate.of(2026, 11, 30), first.getDueDate()),
                () -> assertFalse(first.isBooked()),
                () -> assertEquals(LocalDate.of(2026, 12, 1), second.getDueDate()),
                () -> assertTrue(second.isBooked()),
                () -> assertEquals(LocalDate.of(2026, 12, 15), third.getDueDate()),
                () -> assertFalse(third.isBooked()));
        assertEquals(List.of(new TestTypeCall(PATIENT_1, "TT-01")), testTypeCalls);
        assertFollowUpAccessAudit(PATIENT_1, "P-0001");
    }

    @Test
    @DisplayName("TC05S-10 maps multiple follow-up orders in C4 order and enriches each test type name")
    void mapsMultipleFollowUpOrdersAndEnrichesEachTestTypeName() throws Exception {
        SchedulingNeed bookedNeed = new SchedulingNeed(
                "NEED-0001", "ORD-0001", LocalDate.of(2026, 12, 10), SchedulingNeedStatus.BOOKED);
        c4Schedules = List.of(
                new OpenFollowUpSchedule(followUpOrder("ORD-0001", "TT-01", 1), List.of(bookedNeed)),
                new OpenFollowUpSchedule(followUpOrder("ORD-0002", "TT-02", 12), List.of()));

        List<PatientFollowUpView> result = service.getMyFollowUps(PATIENT_1);

        assertEquals(2, result.size());
        PatientFollowUpView first = result.get(0);
        PatientFollowUpView second = result.get(1);
        assertAll(
                () -> assertEquals("ORD-0001", first.getOrderId()),
                () -> assertEquals("TT-01", first.getTestTypeId()),
                () -> assertEquals("Chest X-Ray", first.getTestTypeName()),
                () -> assertEquals(1, first.getRecurrenceIntervalMonths()),
                () -> assertEquals(1, first.getOpenNeeds().size()),
                () -> assertEquals(LocalDate.of(2026, 12, 10), first.getOpenNeeds().get(0).getDueDate()),
                () -> assertTrue(first.getOpenNeeds().get(0).isBooked()),
                () -> assertEquals("ORD-0002", second.getOrderId()),
                () -> assertEquals("TT-02", second.getTestTypeId()),
                () -> assertEquals("MRI Brain", second.getTestTypeName()),
                () -> assertEquals(12, second.getRecurrenceIntervalMonths()),
                () -> assertTrue(second.getOpenNeeds().isEmpty()));
        assertEquals(List.of(new TestTypeCall(PATIENT_1, "TT-01"), new TestTypeCall(PATIENT_1, "TT-02")),
                testTypeCalls);
        assertFollowUpAccessAudit(PATIENT_1, "P-0001");
    }

    @Test
    @DisplayName("TC05S-11 propagates AccessDeniedException from follow-up read service without auditing access")
    void propagatesAccessDeniedFromFollowUpReadServiceWithoutAuditingAccess() {
        c4Failure = new AccessDeniedException(PATIENT_1);

        AccessDeniedException exception = assertThrows(AccessDeniedException.class,
                () -> service.getMyFollowUps(PATIENT_1));

        assertEquals(PATIENT_1, exception.getRequester());
        assertTrue(testTypeCalls.isEmpty());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-12 propagates ValidationException from follow-up read service without auditing access")
    void propagatesValidationExceptionFromFollowUpReadServiceWithoutAuditingAccess() {
        c4Failure = new ValidationException(List.of(NO_LINKED_PATIENT));

        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getMyFollowUps(PATIENT_1));

        assertEquals(List.of(NO_LINKED_PATIENT), exception.getErrors());
        assertTrue(testTypeCalls.isEmpty());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-13 denies guidelines without USE_PATIENT_PORTAL permission")
    void deniesGuidelinesWithoutPortalPermission() {
        assertDenied(PHYSICIAN_1, () -> service.getClinicalGuidelines(PHYSICIAN_1, "TT-01"));
    }

    @Test
    @DisplayName("TC05S-14 denies guidelines without PATIENT role")
    void deniesGuidelinesWithoutPatientRole() {
        assertDenied(PORTAL_STAFF, () -> service.getClinicalGuidelines(PORTAL_STAFF, "TT-01"));
    }

    @Test
    @DisplayName("TC05S-15 denies guidelines for inactive patient")
    void deniesGuidelinesForInactivePatient() {
        assertDenied(INACTIVE_PATIENT, () -> service.getClinicalGuidelines(INACTIVE_PATIENT, "TT-01"));
    }

    @Test
    @DisplayName("TC05S-16 denies guidelines before validating testTypeId")
    void deniesGuidelinesBeforeValidatingTestTypeId() {
        assertDenied(PHYSICIAN_1, () -> service.getClinicalGuidelines(PHYSICIAN_1, null));
    }

    @Test
    @DisplayName("TC05S-17 returns clinical guidelines for known test type without duplicate C6 audit")
    void returnsClinicalGuidelinesForKnownTestType() throws Exception {
        Optional<String> result = service.getClinicalGuidelines(PATIENT_1, "TT-01");

        assertEquals(Optional.of("Annual follow-up per SESCAM protocol."), result);
        assertEquals(List.of(new GuidelineCall(PATIENT_1, "TT-01")), guidelineCalls);
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-18 returns empty optional when test type has no guidelines")
    void returnsEmptyOptionalWhenTestTypeHasNoGuidelines() throws Exception {
        Optional<String> result = service.getClinicalGuidelines(PATIENT_1, "TT-02");

        assertEquals(Optional.empty(), result);
        assertEquals(List.of(new GuidelineCall(PATIENT_1, "TT-02")), guidelineCalls);
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-19 allows guidelines without linked patient or follow-ups")
    void allowsGuidelinesWithoutLinkedPatientOrFollowUps() throws Exception {
        guidelinesByType.put("TT-01", Optional.of("General protocol"));

        Optional<String> result = service.getClinicalGuidelines(UNLINKED_PATIENT, "TT-01");

        assertEquals(Optional.of("General protocol"), result);
        assertTrue(linkedPatientCalls.isEmpty());
        assertTrue(followUpReadCalls.isEmpty());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-20 allows guidelines for test type not in patient follow-ups")
    void allowsGuidelinesForTestTypeNotInPatientsFollowUps() throws Exception {
        c4Schedules = List.of(new OpenFollowUpSchedule(followUpOrder("ORD-0001", "TT-01", 6), List.of()));

        Optional<String> result = service.getClinicalGuidelines(PATIENT_1, "TT-03");

        assertEquals(Optional.of("Protocol for TT-03"), result);
        assertTrue(followUpReadCalls.isEmpty());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-21 rejects null testTypeId for guidelines")
    void rejectsNullTestTypeIdForGuidelines() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getClinicalGuidelines(PATIENT_1, null));

        assertEquals(List.of("The test type is required"), exception.getErrors());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-22 rejects blank testTypeId for guidelines")
    void rejectsBlankTestTypeIdForGuidelines() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getClinicalGuidelines(PATIENT_1, "   "));

        assertEquals(List.of("The test type is required"), exception.getErrors());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-23 rejects unknown testTypeId for guidelines")
    void rejectsUnknownTestTypeIdForGuidelines() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getClinicalGuidelines(PATIENT_1, "TT-9999"));

        assertEquals(List.of("There is no test type with the id TT-9999"), exception.getErrors());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-28 uses empty test type name when catalogue cannot resolve type")
    void usesEmptyTestTypeNameWhenCatalogueCannotResolveType() throws Exception {
        c4Schedules = List.of(new OpenFollowUpSchedule(followUpOrder("ORD-0001", "TT-MISSING", 6), List.of()));

        List<PatientFollowUpView> result = service.getMyFollowUps(PATIENT_1);

        assertEquals(1, result.size());
        PatientFollowUpView view = result.get(0);
        assertAll(
                () -> assertEquals("ORD-0001", view.getOrderId()),
                () -> assertEquals("TT-MISSING", view.getTestTypeId()),
                () -> assertEquals("", view.getTestTypeName()),
                () -> assertEquals(6, view.getRecurrenceIntervalMonths()),
                () -> assertTrue(view.getOpenNeeds().isEmpty()));
        assertFollowUpAccessAudit(PATIENT_1, "P-0001");
    }

    @Test
    @DisplayName("TC05S-29 propagates AccessDeniedException from catalogue during follow-up enrichment")
    void propagatesAccessDeniedFromCatalogueDuringFollowUpEnrichment() {
        c4Schedules = List.of(new OpenFollowUpSchedule(followUpOrder("ORD-0001", "TT-01", 6), List.of()));
        testTypeFailure = new AccessDeniedException(PATIENT_1);

        AccessDeniedException exception = assertThrows(AccessDeniedException.class,
                () -> service.getMyFollowUps(PATIENT_1));

        assertEquals(PATIENT_1, exception.getRequester());
        assertTrue(auditEvents.isEmpty());
    }

    @Test
    @DisplayName("TC05S-33 returns blank clinical guidelines unchanged")
    void returnsBlankClinicalGuidelinesUnchanged() throws Exception {
        Optional<String> result = service.getClinicalGuidelines(PATIENT_1, "TT-BLANK");

        assertEquals(Optional.of("   "), result);
        assertEquals(List.of(new GuidelineCall(PATIENT_1, "TT-BLANK")), guidelineCalls);
        assertTrue(auditEvents.isEmpty());
    }

    private void assertDenied(String requester, Executable action) {
        AccessDeniedException exception = assertThrows(AccessDeniedException.class, action);

        assertEquals(requester, exception.getRequester());
        assertEquals(List.of(new AuditEvent(requester, ACCESS_DENIED, USE_PATIENT_PORTAL)), auditEvents);
        assertTrue(linkedPatientCalls.isEmpty());
        assertTrue(followUpReadCalls.isEmpty());
        assertTrue(testTypeCalls.isEmpty());
        assertTrue(guidelineCalls.isEmpty());
    }

    private void assertFollowUpAccessAudit(String requester, String patientId) {
        assertEquals(List.of(new AuditEvent(requester, FOLLOW_UPS_ACCESSED, "PATIENT:" + patientId)), auditEvents);
    }

    private static List<Role> rolesOf(String requester) {
        if (requester == null) {
            return List.of();
        }
        return switch (requester) {
            case PATIENT_1, INACTIVE_PATIENT, UNLINKED_PATIENT, BLANK_LINKED_PATIENT -> List.of(PATIENT_ROLE);
            case PHYSICIAN_1, PORTAL_STAFF -> List.of(PHYSICIAN_ROLE);
            default -> List.of();
        };
    }

    private static String linkedPatientOf(String requester) {
        return switch (requester) {
            case PATIENT_1, INACTIVE_PATIENT -> "P-0001";
            case UNLINKED_PATIENT -> null;
            case BLANK_LINKED_PATIENT -> "   ";
            default -> null;
        };
    }

    private static FollowUpOrder followUpOrder(String orderId, String testTypeId, int intervalMonths) {
        return new FollowUpOrder(orderId, "P-0001", testTypeId, PHYSICIAN_1,
                "Chronic control", "Scheduled surveillance", REFERENCE_DATE, intervalMonths);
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

    private record TestTypeCall(String requester, String testTypeId) {
    }

    private record GuidelineCall(String requester, String testTypeId) {
    }
}
