package es.uclm.esi.iso2.server.portal.service;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.CANCELLED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.EXECUTED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.RESCHEDULED;
import static es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus.HANDLED;
import static es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus.PENDING;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequest;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.portal.persistence.InMemoryRescheduleRequestRepository;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** Exercises the six UC01 server operations against the T.04 test design. */
class PatientAppointmentServiceTest {
    private static final String PATIENT = "patient";
    private static final String STAFF = "staff";
    private static final String PORTAL = "USE_PATIENT_PORTAL";
    private static final String ADMISSIONS = "MANAGE_APPOINTMENTS";
    private static final String DATES = "Tuesday morning";
    private static final String REASON = "Unavailable at the scheduled time";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    private final InMemoryRescheduleRequestRepository requests = new InMemoryRescheduleRequestRepository();
    private final Map<String, Appointment> appointments = new LinkedHashMap<>();
    private final List<AppointmentCall> appointmentCalls = new ArrayList<>();
    private final List<AuditEvent> audit = new ArrayList<>();
    private String linkedPatient = "P1";
    private int linkReads;
    private Exception testTypeFailure;

    private final IRoleManagementService c1 = doubleOf(IRoleManagementService.class, (proxy, method, args) ->
            switch (method.getName()) {
                case "hasPermission" -> (PATIENT.equals(args[0]) && PORTAL.equals(args[1]))
                        || (STAFF.equals(args[0]) && ADMISSIONS.equals(args[1]));
                case "getLinkedPatientId" -> {
                    assertEquals(PATIENT, args[0]);
                    linkReads++;
                    yield linkedPatient;
                }
                default -> throw new AssertionError("Unexpected C1 call: " + method.getName());
            });

    private final IAppointmentService c5 = doubleOf(IAppointmentService.class, (proxy, method, args) ->
            switch (method.getName()) {
                case "getAppointmentsOfPatient" -> {
                    appointmentCalls.add(new AppointmentCall("list", (String) args[0], (String) args[1]));
                    yield appointments.values().stream().filter(value -> value.getPatientId().equals(args[1])).toList();
                }
                case "confirmAppointment" -> updateAppointment("confirm", (String) args[0], (String) args[1]);
                case "cancelAppointment" -> updateAppointment("cancel", (String) args[0], (String) args[1]);
                default -> throw new AssertionError("Unexpected C5 call: " + method.getName());
            });

    private final ISystemParameterService c2 = doubleOf(ISystemParameterService.class, (proxy, method, args) -> {
        if (!method.getName().equals("getTestType")) {
            throw new AssertionError("Unexpected C2 call: " + method.getName());
        }
        assertEquals(PATIENT, args[0]);
        return switch ((String) args[1]) {
            case "T1" -> {
                if (testTypeFailure != null) {
                    throw testTypeFailure;
                }
                yield testType("T1", "Radiograph", "Remove jewellery");
            }
            case "T2" -> testType("T2", "Ultrasound", "Drink water");
            default -> throw new AssertionError("Unexpected test type: " + args[1]);
        };
    });

    private final PatientAppointmentService service =
            new PatientAppointmentService(requests, c5, c2, c1, this::recordAudit, CLOCK);

    @Test
    @DisplayName("TC01S-01 lists empty worklist")
    void listsEmptyWorklist() throws Exception {
        List<PatientAppointmentView> result = service.getMyUpcomingAppointments(PATIENT);

        assertTrue(result.isEmpty());
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC01S-02 filters orders and enriches own upcoming appointments")
    void filtersOrdersAndEnrichesOwnUpcomingAppointments() throws Exception {
        Appointment later = appointment("A1", "P1", "T1", 2, BOOKED, false);
        Appointment earlier = appointment("A3", "P1", "T2", 1, RESCHEDULED, false);
        add(later, earlier, appointment("A4", "P1", "T1", 1, CANCELLED, false),
                appointment("A5", "P1", "T1", 1, EXECUTED, false), own(BOOKED, -1, false, "A6"),
                own(BOOKED, 0, false, "A7"), anotherPatientsAppointment());
        requests.save(request("REQ-0001", "A3", PENDING));
        requests.save(request("REQ-0002", "A1", HANDLED));

        List<PatientAppointmentView> result = service.getMyUpcomingAppointments(PATIENT);

        assertEquals(2, result.size());
        assertView(result.get(0), earlier, "Ultrasound", "Drink water", true);
        assertView(result.get(1), later, "Radiograph", "Remove jewellery", false);
        assertEquals(List.of(new AppointmentCall("list", PATIENT, "P1")), appointmentCalls);
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC01S-03 lists appointment when test type access is denied")
    void listsAppointmentWhenTestTypeAccessIsDenied() throws Exception {
        Appointment first = own(BOOKED, 1);
        Appointment second = appointment("A3", "P1", "T2", 2, RESCHEDULED, false);
        add(second, first);
        testTypeFailure = new AccessDeniedException(PATIENT);

        List<PatientAppointmentView> result = service.getMyUpcomingAppointments(PATIENT);

        assertEquals(2, result.size());
        assertView(result.get(0), first, "", "", false);
        assertView(result.get(1), second, "Ultrasound", "Drink water", false);
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC01S-04 lists appointment when test type is invalid")
    void listsAppointmentWhenTestTypeIsInvalid() throws Exception {
        Appointment first = own(BOOKED, 1);
        add(first);
        testTypeFailure = new ValidationException(List.of("C2 test fixture error"));

        List<PatientAppointmentView> result = service.getMyUpcomingAppointments(PATIENT);

        assertEquals(1, result.size());
        assertView(result.getFirst(), first, "", "", false);
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC01S-05 denies list without portal permission")
    void deniesListWithoutPortalPermission() {
        assertDenied(STAFF, PORTAL, () -> service.getMyUpcomingAppointments(STAFF));
    }

    @Test
    @DisplayName("TC01S-06 requires linked patient for list")
    void requiresLinkedPatientForList() {
        linkedPatient = null;

        assertValidation(() -> service.getMyUpcomingAppointments(PATIENT), "No patient record is linked to this user account");
        assertTrue(appointmentCalls.isEmpty());
    }

    @Test
    @DisplayName("TC01S-07 confirms own appointment")
    void confirmsOwnAppointment() throws Exception {
        add(own(BOOKED, 1));

        Appointment result = service.confirmAppointment(PATIENT, "A1");

        assertEquals("A1", result.getAppointmentId());
        assertEquals(BOOKED, result.getStatus());
        assertTrue(result.isConfirmedByPatient());
        assertAppointmentMutation("confirm");
        assertAudit(PATIENT, "APPOINTMENT_CONFIRMED", "APPOINTMENT:A1");
    }

    @Test
    @DisplayName("TC01S-08 does not audit repeated confirmation")
    void doesNotAuditRepeatedConfirmation() throws Exception {
        add(own(RESCHEDULED, 1, true, "A1"));

        Appointment result = service.confirmAppointment(PATIENT, "A1");

        assertTrue(result.isConfirmedByPatient());
        assertEquals(RESCHEDULED, result.getStatus());
        assertAppointmentMutation("confirm");
        assertTrue(audit.isEmpty());
    }

    @Test
    @DisplayName("TC01S-09 denies confirmation before validation")
    void deniesConfirmationBeforeValidation() {
        assertDenied(STAFF, PORTAL, () -> service.confirmAppointment(STAFF, null));
    }

    @Test
    @DisplayName("TC01S-10 requires linked patient before checking appointment id")
    void requiresLinkedPatientBeforeCheckingAppointmentId() {
        linkedPatient = "   ";

        assertValidation(() -> service.confirmAppointment(PATIENT, null), "No patient record is linked to this user account");
        assertTrue(appointmentCalls.isEmpty());
    }

    @Test
    @DisplayName("TC01S-11 requires appointment id for confirmation")
    void requiresAppointmentIdForConfirmation() {
        assertValidation(() -> service.confirmAppointment(PATIENT, null), "The appointment is required");
        assertTrue(appointmentCalls.isEmpty());
    }

    @Test
    @DisplayName("TC01S-12 rejects blank confirmation id")
    void rejectsBlankConfirmationId() {
        assertValidation(() -> service.confirmAppointment(PATIENT, "   "), "The appointment is required");
        assertTrue(appointmentCalls.isEmpty());
    }

    @Test
    @DisplayName("TC01S-13 rejects unknown confirmation id")
    void rejectsUnknownConfirmationId() {
        assertValidation(() -> service.confirmAppointment(PATIENT, "AX"),
                "The appointment AX was not found for your account");
    }

    @Test
    @DisplayName("TC01S-14 rejects another patients confirmation")
    void rejectsAnotherPatientsConfirmation() {
        add(anotherPatientsAppointment());

        assertValidation(() -> service.confirmAppointment(PATIENT, "A2"),
                "The appointment A2 was not found for your account");
        assertEquals(List.of(new AppointmentCall("list", PATIENT, "P1")), appointmentCalls);
    }

    @Test
    @DisplayName("TC01S-15 rejects cancelled before past")
    void rejectsCancelledBeforePast() {
        add(own(CANCELLED, -1));

        assertValidation(() -> service.confirmAppointment(PATIENT, "A1"), "Cancelled appointments cannot be modified");
    }

    @Test
    @DisplayName("TC01S-16 rejects confirmation at start time")
    void rejectsConfirmationAtStartTime() {
        add(own(BOOKED, 0));

        assertValidation(() -> service.confirmAppointment(PATIENT, "A1"), "Past appointments cannot be modified");
    }

    @Test
    @DisplayName("TC01S-17 rejects future executed confirmation")
    void rejectsFutureExecutedConfirmation() {
        add(own(EXECUTED, 1));

        assertValidation(() -> service.confirmAppointment(PATIENT, "A1"), "Executed appointments cannot be modified");
    }

    @Test
    @DisplayName("TC01S-18 saves pending request without moving appointment")
    void savesPendingRequestWithoutMovingAppointment() throws Exception {
        Appointment before = own(BOOKED, 1);
        add(before);

        RescheduleRequest result = service.requestReschedule(PATIENT, "A1", DATES, REASON);

        assertSavedRequest(result, "REQ-0001", DATES, REASON);
        assertSame(before, appointments.get("A1"));
        assertEquals(List.of(new AppointmentCall("list", PATIENT, "P1")), appointmentCalls);
    }

    @Test
    @DisplayName("TC01S-19 accepts texts at limit")
    void acceptsTextsAtLimit() throws Exception {
        add(own(RESCHEDULED, 1));
        String dates = "d".repeat(500);
        String reason = "r".repeat(500);

        RescheduleRequest result = service.requestReschedule(PATIENT, "A1", dates, reason);

        assertSavedRequest(result, "REQ-0001", dates, reason);
    }

    @Test
    @DisplayName("TC01S-20 rejects null preferred dates")
    void rejectsNullPreferredDates() {
        add(own(BOOKED, 1));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", null, REASON), "Preferred dates are required");
    }

    @Test
    @DisplayName("TC01S-21 rejects blank preferred dates")
    void rejectsBlankPreferredDates() {
        add(own(BOOKED, 1));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", "   ", REASON), "Preferred dates are required");
    }

    @Test
    @DisplayName("TC01S-22 rejects null reason")
    void rejectsNullReason() {
        add(own(BOOKED, 1));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", DATES, null), "The reason is required");
    }

    @Test
    @DisplayName("TC01S-23 rejects blank reason")
    void rejectsBlankReason() {
        add(own(BOOKED, 1));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", DATES, "   "), "The reason is required");
    }

    @Test
    @DisplayName("TC01S-24 rejects long preferred dates")
    void rejectsLongPreferredDates() {
        add(own(BOOKED, 1));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", "d".repeat(501), REASON),
                "Preferred dates must be at most 500 characters");
    }

    @Test
    @DisplayName("TC01S-25 rejects long reason")
    void rejectsLongReason() {
        add(own(BOOKED, 1));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", DATES, "r".repeat(501)),
                "The reason must be at most 500 characters");
    }

    @Test
    @DisplayName("TC01S-26 collects field errors before checking duplicate")
    void collectsFieldErrorsBeforeCheckingDuplicate() {
        add(own(BOOKED, 1));
        requests.save(request("REQ-0001", "A1", PENDING));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", "", "r".repeat(501)),
                "Preferred dates are required", "The reason must be at most 500 characters");
    }

    @Test
    @DisplayName("TC01S-27 rejects duplicate pending request")
    void rejectsDuplicatePendingRequest() {
        add(own(BOOKED, 1));
        requests.save(request("REQ-0001", "A1", PENDING));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", DATES, REASON),
                "There is already a pending reschedule request for this appointment");
    }

    @Test
    @DisplayName("TC01S-28 allows new request after handling")
    void allowsNewRequestAfterHandling() throws Exception {
        add(own(BOOKED, 1));
        RescheduleRequest first = request("REQ-0001", "A1", HANDLED);
        requests.save(first);

        RescheduleRequest result = service.requestReschedule(PATIENT, "A1", DATES, REASON);

        assertSavedRequest(result, "REQ-0002", DATES, REASON);
        assertSame(first, requests.findById("REQ-0001"));
    }

    @Test
    @DisplayName("TC01S-29 denies reschedule without portal permission")
    void deniesRescheduleWithoutPortalPermission() {
        assertDenied(STAFF, PORTAL, () -> service.requestReschedule(STAFF, null, null, null));
    }

    @Test
    @DisplayName("TC01S-30 checks ownership before reschedule fields")
    void checksOwnershipBeforeRescheduleFields() {
        add(anotherPatientsAppointment());

        assertValidation(() -> service.requestReschedule(PATIENT, "A2", null, null),
                "The appointment A2 was not found for your account");
    }

    @Test
    @DisplayName("TC01S-31 rejects past reschedule")
    void rejectsPastReschedule() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.requestReschedule(PATIENT, "A1", DATES, REASON),
                "Past appointments cannot be modified");
    }

    @Test
    @DisplayName("TC01S-32 cancels without deleting appointment")
    void cancelsWithoutDeletingAppointment() throws Exception {
        add(own(RESCHEDULED, 1));

        Appointment result = service.cancelAppointment(PATIENT, "A1");

        assertEquals("A1", result.getAppointmentId());
        assertEquals(CANCELLED, result.getStatus());
        assertEquals(CANCELLED, appointments.get("A1").getStatus());
        assertAppointmentMutation("cancel");
        assertAudit(PATIENT, "APPOINTMENT_CANCELLED", "APPOINTMENT:A1");
    }

    @Test
    @DisplayName("TC01S-33 denies cancellation without portal permission")
    void deniesCancellationWithoutPortalPermission() {
        assertDenied(STAFF, PORTAL, () -> service.cancelAppointment(STAFF, "A1"));
    }

    @Test
    @DisplayName("TC01S-34 rejects another patients cancellation")
    void rejectsAnotherPatientsCancellation() {
        add(anotherPatientsAppointment());

        assertValidation(() -> service.cancelAppointment(PATIENT, "A2"),
                "The appointment A2 was not found for your account");
    }

    @Test
    @DisplayName("TC01S-35 rejects already cancelled appointment")
    void rejectsAlreadyCancelledAppointment() {
        add(own(CANCELLED, 1));

        assertValidation(() -> service.cancelAppointment(PATIENT, "A1"), "Cancelled appointments cannot be modified");
    }

    @Test
    @DisplayName("TC01S-36 lists empty pending requests with default repository")
    void listsEmptyPendingRequestsWithDefaultRepository() throws Exception {
        PatientAppointmentService defaultService =
                new PatientAppointmentService(c5, c2, c1, this::recordAudit);

        List<RescheduleRequest> result = defaultService.getPendingRescheduleRequests(STAFF);

        assertTrue(result.isEmpty());
        assertEquals(0, linkReads);
        assertTrue(audit.isEmpty());
    }

    @Test
    @DisplayName("TC01S-37 returns only pending requests")
    void returnsOnlyPendingRequests() throws Exception {
        RescheduleRequest first = request("REQ-0002", "A1", PENDING);
        RescheduleRequest second = request("REQ-0003", "A3", PENDING);
        requests.save(request("REQ-0001", "A1", HANDLED));
        requests.save(first);
        requests.save(second);

        List<RescheduleRequest> result = service.getPendingRescheduleRequests(STAFF);

        assertEquals(2, result.size());
        assertTrue(result.containsAll(List.of(first, second)));
        assertEquals(0, linkReads);
        assertTrue(audit.isEmpty());
    }

    @Test
    @DisplayName("TC01S-38 denies pending list without admissions permission")
    void deniesPendingListWithoutAdmissionsPermission() {
        assertDenied(PATIENT, ADMISSIONS, () -> service.getPendingRescheduleRequests(PATIENT));
    }

    @Test
    @DisplayName("TC01S-39 handles and keeps request")
    void handlesAndKeepsRequest() throws Exception {
        RescheduleRequest original = request("REQ-0001", "A1", PENDING);
        requests.save(original);

        RescheduleRequest result = service.markRescheduleRequestHandled(STAFF, "REQ-0001");

        assertAll(
                () -> assertEquals(HANDLED, result.getStatus()),
                () -> assertEquals(PENDING, original.getStatus()),
                () -> assertEquals(original.getRequestId(), result.getRequestId()),
                () -> assertEquals(original.getAppointmentId(), result.getAppointmentId()),
                () -> assertEquals(original.getPatientId(), result.getPatientId()),
                () -> assertEquals(original.getRequestedAt(), result.getRequestedAt()),
                () -> assertEquals(original.getPreferredDates(), result.getPreferredDates()),
                () -> assertEquals(original.getReason(), result.getReason()));
        assertEquals(List.of(result), requests.findAll());
        assertTrue(requests.findPending().isEmpty());
        assertAudit(STAFF, "RESCHEDULE_REQUEST_HANDLED", "RESCHEDULE_REQUEST:REQ-0001");
    }

    @Test
    @DisplayName("TC01S-40 denies handling before validation")
    void deniesHandlingBeforeValidation() {
        assertDenied(PATIENT, ADMISSIONS, () -> service.markRescheduleRequestHandled(PATIENT, null));
    }

    @Test
    @DisplayName("TC01S-41 rejects null request id")
    void rejectsNullRequestId() {
        assertValidation(() -> service.markRescheduleRequestHandled(STAFF, null), "The reschedule request is required");
    }

    @Test
    @DisplayName("TC01S-42 rejects blank request id")
    void rejectsBlankRequestId() {
        assertValidation(() -> service.markRescheduleRequestHandled(STAFF, "   "), "The reschedule request is required");
    }

    @Test
    @DisplayName("TC01S-43 rejects unknown request id")
    void rejectsUnknownRequestId() {
        assertValidation(() -> service.markRescheduleRequestHandled(STAFF, "REQ-9999"),
                "There is no reschedule request with the id REQ-9999");
    }

    @Test
    @DisplayName("TC01S-44 rejects already handled request")
    void rejectsAlreadyHandledRequest() {
        requests.save(request("REQ-0001", "A1", HANDLED));

        assertValidation(() -> service.markRescheduleRequestHandled(STAFF, "REQ-0001"),
                "The reschedule request REQ-0001 is already handled");
    }

    @Test
    @DisplayName("TC01S-45 allows a request when another appointment already has a pending request")
    void allowsRequestWhenAnotherAppointmentHasPendingRequest() throws Exception {
        add(own(BOOKED, 1), own(BOOKED, 2, false, "A3"));
        RescheduleRequest otherRequest = request("REQ-0001", "A3", PENDING);
        requests.save(otherRequest);

        RescheduleRequest result = service.requestReschedule(PATIENT, "A1", DATES, REASON);

        assertSavedRequest(result, "REQ-0002", DATES, REASON);
        assertSame(otherRequest, requests.findById("REQ-0001"));
        assertEquals(PENDING, otherRequest.getStatus());
    }

    @Test
    @DisplayName("TC01S-46 stores trimmed reschedule texts")
    void storesTrimmedRescheduleTexts() throws Exception {
        add(own(BOOKED, 1));

        RescheduleRequest result = service.requestReschedule(PATIENT, "A1", " " + DATES + " ", " " + REASON + " ");

        assertSavedRequest(result, "REQ-0001", DATES, REASON);
    }

    private void assertValidation(Executable action, String... messages) {
        List<RescheduleRequest> priorRequests = requests.findAll();

        ValidationException failure = assertThrows(ValidationException.class, action);

        assertEquals(List.of(messages).stream().sorted().toList(), failure.getErrors().stream().sorted().toList());
        assertEquals(priorRequests, requests.findAll());
        assertTrue(audit.isEmpty());
        assertTrue(appointmentCalls.stream().allMatch(call -> call.operation().equals("list")));
    }

    private void assertDenied(String requester, String permission, Executable action) {
        AccessDeniedException failure = assertThrows(AccessDeniedException.class, action);

        assertEquals(requester, failure.getRequester());
        assertEquals("Access denied to " + requester, failure.getMessage());
        assertAudit(requester, "ACCESS_DENIED", permission);
        assertEquals(0, linkReads);
        assertTrue(appointmentCalls.isEmpty());
        assertTrue(requests.findAll().isEmpty());
    }

    private void assertSavedRequest(RescheduleRequest result, String id, String dates, String reason) {
        assertAll(
                () -> assertEquals(id, result.getRequestId()),
                () -> assertEquals("A1", result.getAppointmentId()),
                () -> assertEquals("P1", result.getPatientId()),
                () -> assertEquals(NOW, result.getRequestedAt()),
                () -> assertEquals(dates, result.getPreferredDates()),
                () -> assertEquals(reason, result.getReason()),
                () -> assertEquals(PENDING, result.getStatus()));
        assertSame(result, requests.findById(id));
        assertAudit(PATIENT, "RESCHEDULE_REQUESTED", "RESCHEDULE_REQUEST:" + id);
    }

    private static void assertView(PatientAppointmentView view, Appointment appointment, String name,
            String preparation, boolean pending) {
        assertAll(
                () -> assertSame(appointment, view.getAppointment()),
                () -> assertEquals(name, view.getTestTypeName()),
                () -> assertEquals(preparation, view.getPreparation()),
                () -> assertEquals(pending, view.isPendingRescheduleRequest()));
    }

    private void assertAppointmentMutation(String operation) {
        assertEquals(List.of(new AppointmentCall("list", PATIENT, "P1"),
                new AppointmentCall(operation, PATIENT, "A1")), appointmentCalls);
    }

    private void assertAccessAudit() {
        assertAudit(PATIENT, "APPOINTMENTS_ACCESSED", "PATIENT:P1");
    }

    private void recordAudit(String requester, String action, String resource) {
        audit.add(new AuditEvent(requester, action, resource));
    }

    private void assertAudit(String requester, String action, String resource) {
        assertEquals(List.of(new AuditEvent(requester, action, resource)), audit);
    }

    private void add(Appointment... values) {
        for (Appointment value : values) {
            appointments.put(value.getAppointmentId(), value);
        }
    }

    private Appointment updateAppointment(String operation, String requester, String id) {
        appointmentCalls.add(new AppointmentCall(operation, requester, id));
        Appointment previous = appointments.get(id);
        boolean confirm = operation.equals("confirm");
        Appointment updated = new Appointment(id, previous.getNeedId(), previous.getPatientId(),
                previous.getTestTypeId(), previous.getRoom(), previous.getPhysician(), previous.getStart(),
                previous.getEnd(), confirm ? previous.getStatus() : CANCELLED,
                confirm || previous.isConfirmedByPatient());
        appointments.put(id, updated);
        return updated;
    }

    private static Appointment own(AppointmentStatus status, int minutes) {
        return own(status, minutes, false, "A1");
    }

    private static Appointment own(AppointmentStatus status, int minutes, boolean confirmed, String id) {
        return appointment(id, "P1", "T1", minutes, status, confirmed);
    }

    private static Appointment anotherPatientsAppointment() {
        return appointment("A2", "P2", "T1", 1, BOOKED, false);
    }

    private static Appointment appointment(String id, String patientId, String testTypeId, int minutes,
            AppointmentStatus status, boolean confirmed) {
        LocalDateTime start = NOW.plusMinutes(minutes);
        return new Appointment(id, "NEED-" + id, patientId, testTypeId, "Room 1", "physician", start,
                start.plusMinutes(30), status, confirmed);
    }

    private static RescheduleRequest request(String id, String appointmentId, RescheduleRequestStatus status) {
        return new RescheduleRequest(id, appointmentId, "P1", NOW, DATES, REASON, status);
    }

    private static TestType testType(String id, String name, String preparation) {
        return new TestType(id, name, "Imaging", "Room 1", 30, preparation, false, false, "", "ROUTINE",
                false, true);
    }

    private static <T> T doubleOf(Class<T> contract, InvocationHandler handler) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[] { contract }, handler));
    }

    private record AppointmentCall(String operation, String requester, String target) { }

    private record AuditEvent(String requester, String action, String resource) { }
}
