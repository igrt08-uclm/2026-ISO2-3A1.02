package es.uclm.esi.iso2.server.reports.service;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.CANCELLED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.EXECUTED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.RESCHEDULED;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.contracts.IDailyScheduleService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.ScheduleEntry;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.Sex;
import es.uclm.esi.iso2.common.reports.domain.ExecutionFormView;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryProcedureExecutionRepository;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** Exercises the UC10 server contract with a fixed clock and component doubles. */
class ProcedureExecutionServiceTest {
    private static final String P1 = "p1";
    private static final String P2 = "p2";
    private static final String STAFF = "staff";
    private static final String PERMISSION = "RECORD_EXECUTIONS";
    private static final String SUBSTANCE = "Contrast A";
    private static final String DOSE = "10 mL";
    private static final String ABSENCE = "Patient did not attend";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T10:15:30Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 29, 10, 15, 30);
    private static final LocalDate DAY = NOW.toLocalDate();
    private static final Clinical VALID = new Clinical(true, true, true, SUBSTANCE, DOSE, false, "");
    private static final Clinical UNCHECKED_SAFETY = new Clinical(true, false, true, SUBSTANCE, DOSE, false, "");
    private static final Clinical UNCHECKED_CONSENT = new Clinical(true, true, false, SUBSTANCE, DOSE, false, "");

    private final List<String> effects = new ArrayList<>();
    private final List<Audit> audit = new ArrayList<>();
    private final List<Read> permissionChecks = new ArrayList<>();
    private final List<Read> appointmentReads = new ArrayList<>();
    private final List<Read> patientReads = new ArrayList<>();
    private final List<Read> testTypeReads = new ArrayList<>();
    private final List<WorklistRead> worklistReads = new ArrayList<>();
    private final List<ScheduleEntry> schedule = new ArrayList<>();
    private final Map<String, Appointment> appointments = new LinkedHashMap<>();
    private final Map<String, TestType> testTypes = new LinkedHashMap<>(Map.of(
            "T1", testType("T1", "Check safety", true, true), "T2", testType("T2", "Check safety", true, true)));
    private final Patient patient = new Patient("P1", "HC-01", "", "Test Patient", LocalDate.of(1980, 1, 1),
            Sex.FEMALE, "Address", "600000000", "patient@example.com", true);
    private final RecordingRepository executions = new RecordingRepository();

    private final IRoleManagementService c1 = doubleOf(IRoleManagementService.class, (proxy, method, args) -> {
        if (!method.getName().equals("hasPermission")) {
            throw new AssertionError("Unexpected C1 call: " + method.getName());
        }
        permissionChecks.add(new Read((String) args[0], (String) args[1]));
        return (P1.equals(args[0]) || P2.equals(args[0])) && PERMISSION.equals(args[1]);
    });

    private final IDailyScheduleService c5Schedule = doubleOf(IDailyScheduleService.class, (proxy, method, args) -> {
        if (!method.getName().equals("getPhysicianWorklist")) {
            throw new AssertionError("Unexpected C5 schedule call: " + method.getName());
        }
        worklistReads.add(new WorklistRead((String) args[0], (LocalDate) args[1], (String) args[2]));
        return schedule.stream()
                .filter(entry -> entry.getAppointment().getStart().toLocalDate().equals(args[1]))
                .filter(entry -> entry.getAppointment().getPhysician().equals(args[2]))
                .toList();
    });

    private final IAppointmentService c5Appointments = doubleOf(IAppointmentService.class,
            (proxy, method, args) -> switch (method.getName()) {
                case "getAppointment" -> {
                    appointmentReads.add(new Read((String) args[0], (String) args[1]));
                    Appointment appointment = appointments.get(args[1]);
                    if (appointment == null) {
                        throw new ValidationException(List.of("There is no appointment with the id " + args[1]));
                    }
                    yield appointment;
                }
                case "markAppointmentExecuted" -> markExecuted((String) args[0], (String) args[1]);
                default -> throw new AssertionError("Unexpected C5 appointment call: " + method.getName());
            });

    private final IPatientService c3 = doubleOf(IPatientService.class, (proxy, method, args) -> {
        if (!method.getName().equals("getPatient")) {
            throw new AssertionError("Unexpected C3 call: " + method.getName());
        }
        patientReads.add(new Read((String) args[0], (String) args[1]));
        assertEquals(patient.getPatientId(), args[1]);
        return patient;
    });

    private final ISystemParameterService c2 = doubleOf(ISystemParameterService.class, (proxy, method, args) -> {
        if (!method.getName().equals("getTestType")) {
            throw new AssertionError("Unexpected C2 call: " + method.getName());
        }
        testTypeReads.add(new Read((String) args[0], (String) args[1]));
        TestType type = testTypes.get(args[1]);
        if (type == null) {
            throw new AssertionError("Unexpected test type: " + args[1]);
        }
        return type;
    });

    private final ProcedureExecutionService service = new ProcedureExecutionService(
            executions, c5Schedule, c5Appointments, c3, c2, c1, this::recordAudit, CLOCK);

    @Test
    @DisplayName("TC10S-01 returns own eligible entries in start order")
    void returnsOwnEligibleEntriesInStartOrder() throws Exception {
        ScheduleEntry first = entry(appointment("A1", "P1", "T1", P1, BOOKED, DAY.atTime(11, 0)));
        ScheduleEntry second = entry(appointment("A2", "P1", "T1", P1, RESCHEDULED, DAY.atTime(9, 0)));
        schedule.addAll(List.of(first, second, entry(own(CANCELLED, "A3")), entry(own(EXECUTED, "A4")),
                entry(appointment("A5", "P1", "T1", P2, BOOKED, DAY.atTime(8, 0))),
                entry(appointment("A6", "P1", "T1", P1, BOOKED, DAY.plusDays(1).atTime(9, 0)))));

        List<ScheduleEntry> result = service.getMyWorklist(P1, DAY);

        assertEquals(List.of(second, first), result);
        assertEquals(List.of(new WorklistRead(P1, DAY, P1)), worklistReads);
        assertWorklistAudit();
    }

    @Test
    @DisplayName("TC10S-02 returns empty worklist")
    void returnsEmptyWorklist() throws Exception {
        List<ScheduleEntry> result = service.getMyWorklist(P1, DAY);

        assertTrue(result.isEmpty());
        assertWorklistAudit();
    }

    @Test
    @DisplayName("TC10S-03 denies worklist before date validation")
    void deniesWorklistBeforeDateValidation() {
        assertDenied(() -> service.getMyWorklist(STAFF, null));
    }

    @Test
    @DisplayName("TC10S-04 requires worklist date")
    void requiresWorklistDate() {
        assertValidation(() -> service.getMyWorklist(P1, null), "The date is required");
        assertTrue(worklistReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-05 opens booked appointment form")
    void opensBookedAppointmentForm() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));

        ExecutionFormView result = service.startExecution(P1, "A1");

        assertForm(result, appointment);
    }

    @Test
    @DisplayName("TC10S-06 opens rescheduled appointment form")
    void opensRescheduledAppointmentForm() throws Exception {
        Appointment appointment = add(own(RESCHEDULED, "A1"));

        ExecutionFormView result = service.startExecution(P1, "A1");

        assertForm(result, appointment);
    }

    @Test
    @DisplayName("TC10S-07 denies start before appointment validation")
    void deniesStartBeforeAppointmentValidation() {
        assertDenied(() -> service.startExecution(STAFF, null));
    }

    @Test
    @DisplayName("TC10S-08 requires appointment id to start")
    void requiresAppointmentIdToStart() {
        assertValidation(() -> service.startExecution(P1, null), "The appointment is required");
        assertValidation(() -> service.startExecution(P1, ""), "The appointment is required");
        assertTrue(appointmentReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-09 rejects unknown appointment on start")
    void rejectsUnknownAppointmentOnStart() {
        assertValidation(() -> service.startExecution(P1, "AX"), "There is no appointment with the id AX");
        assertEquals(List.of(new Read(P1, "AX")), appointmentReads);
        assertTrue(patientReads.isEmpty());
        assertTrue(testTypeReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-10 rejects other physicians appointment on start")
    void rejectsOtherPhysiciansAppointmentOnStart() {
        add(appointment("A1", "P1", "T1", P2, BOOKED, NOW));

        assertValidation(() -> service.startExecution(P1, "A1"), "The appointment A1 is not in your worklist");
    }

    @Test
    @DisplayName("TC10S-11 rejects cancelled appointment on start")
    void rejectsCancelledAppointmentOnStart() {
        add(own(CANCELLED, "A1"));

        assertValidation(() -> service.startExecution(P1, "A1"), "The appointment A1 is cancelled");
    }

    @Test
    @DisplayName("TC10S-12 rejects executed status on start")
    void rejectsExecutedStatusOnStart() {
        add(own(EXECUTED, "A1"));

        assertValidation(() -> service.startExecution(P1, "A1"), "The appointment A1 has already been executed");
    }

    @Test
    @DisplayName("TC10S-13 rejects stored execution on start")
    void rejectsStoredExecutionOnStart() {
        Appointment appointment = add(own(BOOKED, "A1"));
        executions.seed(expected("EXE-0001", appointment, VALID));

        assertValidation(() -> service.startExecution(P1, "A1"), "The appointment A1 has already been executed");
    }

    @Test
    @DisplayName("TC10S-14 collects appointment errors on start")
    void collectsAppointmentErrorsOnStart() {
        add(appointment("A1", "P1", "T1", P2, CANCELLED, NOW));

        assertValidation(() -> service.startExecution(P1, "A1"),
                "The appointment A1 is not in your worklist", "The appointment A1 is cancelled");
    }

    @Test
    @DisplayName("TC10S-15 records first execution with server fields")
    void recordsFirstExecutionWithServerFields() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));

        ProcedureExecution result = service.recordExecution(P1, input("A1", VALID));

        assertSaved(result, "EXE-0001", appointment, VALID);
    }

    @Test
    @DisplayName("TC10S-16 records rescheduled appointment with next id")
    void recordsRescheduledAppointmentWithNextId() throws Exception {
        Appointment firstAppointment = add(own(BOOKED, "A1"));
        Appointment secondAppointment = add(appointment("A2", "P2", "T2", P1, RESCHEDULED, NOW));
        service.recordExecution(P1, input("A1", VALID));
        audit.clear();
        effects.clear();
        testTypeReads.clear();

        ProcedureExecution result = service.recordExecution(P1, input("A2", VALID));

        assertEquals(List.of(new Read(P1, "T2")), testTypeReads);
        assertSaved(result, "EXE-0002", secondAppointment, VALID);
        assertExecution(expected("EXE-0001", firstAppointment, VALID), executions.findByAppointment("A1"));
    }

    @Test
    @DisplayName("TC10S-17 denies record before payload validation")
    void deniesRecordBeforePayloadValidation() {
        assertDenied(() -> service.recordExecution(STAFF, null));
    }

    @Test
    @DisplayName("TC10S-18 requires execution data")
    void requiresExecutionData() {
        assertValidation(() -> service.recordExecution(P1, null), "The execution data is required");
        assertTrue(appointmentReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-19 requires appointment id to record")
    void requiresAppointmentIdToRecord() {
        assertValidation(() -> service.recordExecution(P1, input(null, VALID)), "The appointment is required");
        assertValidation(() -> service.recordExecution(P1, input("", VALID)), "The appointment is required");
        assertTrue(appointmentReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-20 rejects unknown appointment on record")
    void rejectsUnknownAppointmentOnRecord() {
        assertValidation(() -> service.recordExecution(P1, input("AX", VALID)), "There is no appointment with the id AX");
        assertEquals(List.of(new Read(P1, "AX")), appointmentReads);
        assertTrue(testTypeReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-21 rejects other physicians appointment on record")
    void rejectsOtherPhysiciansAppointmentOnRecord() {
        add(appointment("A1", "P1", "T1", P2, BOOKED, NOW));

        assertRecordValidation(VALID, "The appointment A1 is not in your worklist");
    }

    @Test
    @DisplayName("TC10S-22 rejects cancelled appointment on record")
    void rejectsCancelledAppointmentOnRecord() {
        add(own(CANCELLED, "A1"));

        assertRecordValidation(VALID, "The appointment A1 is cancelled");
    }

    @Test
    @DisplayName("TC10S-23 rejects executed status on record")
    void rejectsExecutedStatusOnRecord() {
        add(own(EXECUTED, "A1"));

        assertRecordValidation(VALID, "The appointment A1 has already been executed");
    }

    @Test
    @DisplayName("TC10S-24 rejects stored execution on record")
    void rejectsStoredExecutionOnRecord() {
        Appointment appointment = add(own(BOOKED, "A1"));
        executions.seed(expected("EXE-0001", appointment, VALID));

        assertRecordValidation(VALID, "The appointment A1 has already been executed");
    }

    @Test
    @DisplayName("TC10S-25 collects appointment errors on record")
    void collectsAppointmentErrorsOnRecord() {
        add(appointment("A1", "P1", "T1", P2, CANCELLED, NOW));

        assertRecordValidation(VALID, "The appointment A1 is not in your worklist", "The appointment A1 is cancelled");
    }

    @Test
    @DisplayName("TC10S-26 requires safety confirmation")
    void requiresSafetyConfirmation() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(UNCHECKED_SAFETY, "The safety checks must be confirmed");
    }

    @Test
    @DisplayName("TC10S-27 accepts unchecked safety without requirement")
    void acceptsUncheckedSafetyWithoutRequirement() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        testTypes.put("T1", testType("T1", "", true, true));

        ProcedureExecution result = service.recordExecution(P1, input("A1", UNCHECKED_SAFETY));

        assertSaved(result, "EXE-0001", appointment, UNCHECKED_SAFETY);
    }

    @Test
    @DisplayName("TC10S-28 requires consent confirmation")
    void requiresConsentConfirmation() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(UNCHECKED_CONSENT, "The patient's consent must be confirmed");
    }

    @Test
    @DisplayName("TC10S-29 accepts unchecked consent without requirement")
    void acceptsUncheckedConsentWithoutRequirement() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        testTypes.put("T1", testType("T1", "Check safety", false, true));

        ProcedureExecution result = service.recordExecution(P1, input("A1", UNCHECKED_CONSENT));

        assertSaved(result, "EXE-0001", appointment, UNCHECKED_CONSENT);
    }

    @Test
    @DisplayName("TC10S-30 clears contrast for test without contrast")
    void clearsContrastForTestWithoutContrast() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        testTypes.put("T1", testType("T1", "Check safety", true, false));

        ProcedureExecution result = service.recordExecution(P1, input("A1", VALID));

        assertSaved(result, "EXE-0001", appointment, performedWithContrast("", ""));
    }

    @Test
    @DisplayName("TC10S-31 requires contrast substance")
    void requiresContrastSubstance() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(performedWithContrast(null, DOSE), "The contrast substance is required");
        assertRecordValidation(performedWithContrast("", DOSE), "The contrast substance is required");
    }

    @Test
    @DisplayName("TC10S-32 accepts maximum contrast substance")
    void acceptsMaximumContrastSubstance() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        Clinical clinical = performedWithContrast("s".repeat(100), "d");

        ProcedureExecution result = service.recordExecution(P1, input("A1", clinical));

        assertSaved(result, "EXE-0001", appointment, clinical);
    }

    @Test
    @DisplayName("TC10S-33 rejects long contrast substance")
    void rejectsLongContrastSubstance() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(performedWithContrast("s".repeat(101), DOSE),
                "The contrast substance must be at most 100 characters");
    }

    @Test
    @DisplayName("TC10S-34 requires contrast dose")
    void requiresContrastDose() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(performedWithContrast(SUBSTANCE, null), "The contrast dose is required");
        assertRecordValidation(performedWithContrast(SUBSTANCE, ""), "The contrast dose is required");
    }

    @Test
    @DisplayName("TC10S-35 accepts maximum contrast dose")
    void acceptsMaximumContrastDose() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        Clinical clinical = performedWithContrast("s", "d".repeat(100));

        ProcedureExecution result = service.recordExecution(P1, input("A1", clinical));

        assertSaved(result, "EXE-0001", appointment, clinical);
    }

    @Test
    @DisplayName("TC10S-36 rejects long contrast dose")
    void rejectsLongContrastDose() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(performedWithContrast(SUBSTANCE, "d".repeat(101)),
                "The contrast dose must be at most 100 characters");
    }

    @Test
    @DisplayName("TC10S-37 clears description without incident")
    void clearsDescriptionWithoutIncident() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        Clinical submitted = new Clinical(true, true, true, SUBSTANCE, DOSE, false, ABSENCE);

        ProcedureExecution result = service.recordExecution(P1, input("A1", submitted));

        assertSaved(result, "EXE-0001", appointment, VALID);
    }

    @Test
    @DisplayName("TC10S-38 collects all clinical field errors")
    void collectsAllClinicalFieldErrors() {
        add(own(BOOKED, "A1"));
        Clinical submitted = new Clinical(true, false, false, "", "", true, "");

        assertRecordValidation(submitted, "The safety checks must be confirmed", "The patient's consent must be confirmed",
                "The contrast substance is required", "The contrast dose is required", "The incident description is required");
    }

    @Test
    @DisplayName("TC10S-39 closes unperformed appointment with incident")
    void closesUnperformedAppointmentWithIncident() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));

        ProcedureExecution result = service.recordExecution(P1, input("A1", notPerformed(true, ABSENCE)));

        assertSaved(result, "EXE-0001", appointment, savedNotPerformed(ABSENCE));
    }

    @Test
    @DisplayName("TC10S-40 requires incident when not performed")
    void requiresIncidentWhenNotPerformed() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(notPerformed(false, ABSENCE), "A procedure that was not performed needs an incident with the reason");
    }

    @Test
    @DisplayName("TC10S-41 requires reason when not performed")
    void requiresReasonWhenNotPerformed() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(notPerformed(true, null), "The incident description is required");
        assertRecordValidation(notPerformed(true, ""), "The incident description is required");
    }

    @Test
    @DisplayName("TC10S-42 records performed incident at maximum length")
    void recordsPerformedIncidentAtMaximumLength() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        Clinical clinical = performedWithIncident("i".repeat(1000));

        ProcedureExecution result = service.recordExecution(P1, input("A1", clinical));

        assertSaved(result, "EXE-0001", appointment, clinical);
    }

    @Test
    @DisplayName("TC10S-43 rejects long incident description")
    void rejectsLongIncidentDescription() {
        add(own(BOOKED, "A1"));

        assertRecordValidation(performedWithIncident("i".repeat(1001)), "The incident description must be at most 1000 characters");
    }

    @Test
    @DisplayName("TC10S-44 rejects second record and keeps original immutable")
    void rejectsSecondRecordAndKeepsOriginalImmutable() throws AccessDeniedException, ValidationException {
        Appointment appointment = add(own(BOOKED, "A1"));
        ProcedureExecution first = service.recordExecution(P1, input("A1", VALID));
        audit.clear();
        effects.clear();

        assertRecordValidation(performedWithIncident("i"), "The appointment A1 has already been executed");
        assertEquals(EXECUTED, appointments.get("A1").getStatus());
        assertEquals(1, executions.findAll().size());
        ProcedureExecution expected = expected("EXE-0001", appointment, VALID);
        assertExecution(expected, first);
        assertExecution(expected, executions.findByAppointment("A1"));
    }

    @Test
    @DisplayName("TC10S-45 checks performed requirements with an incident")
    void checksPerformedRequirementsWithAnIncident() {
        add(own(BOOKED, "A1"));
        Clinical submitted = new Clinical(true, false, false, "", "", true, "i");

        assertRecordValidation(submitted, "The safety checks must be confirmed", "The patient's consent must be confirmed",
                "The contrast substance is required", "The contrast dose is required");
    }

    @Test
    @DisplayName("TC10S-46 accepts unperformed with only incident reason")
    void acceptsUnperformedWithOnlyIncidentReason() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        Clinical submitted = new Clinical(false, false, false, "", "", true, "i");

        ProcedureExecution result = service.recordExecution(P1, input("A1", submitted));

        assertSaved(result, "EXE-0001", appointment, savedNotPerformed("i"));
    }

    @Test
    @DisplayName("TC10S-47 overwrites client supplied server fields")
    void overwritesClientSuppliedServerFields() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        ProcedureExecution submitted = new ProcedureExecution("EXE-0099", "A1", "P9", "T9", P2,
                LocalDateTime.of(2000, 1, 1, 9, 0), true, true, true, SUBSTANCE, DOSE, false, "");

        ProcedureExecution result = service.recordExecution(P1, submitted);

        assertSaved(result, "EXE-0001", appointment, VALID);
    }

    @Test
    @DisplayName("TC10S-48 collects appointment and clinical errors")
    void collectsAppointmentAndClinicalErrors() {
        add(own(CANCELLED, "A1"));

        assertRecordValidation(UNCHECKED_SAFETY, "The appointment A1 is cancelled", "The safety checks must be confirmed");
    }

    @Test
    @DisplayName("TC10S-49 rejects appointment without physician")
    void rejectsAppointmentWithoutPhysician() {
        Appointment appointment = add(appointment("A1", "P1", "T1", null, BOOKED, NOW));
        ProcedureExecution submitted = input("A1", VALID);

        ValidationException failure = assertThrows(ValidationException.class, () -> service.recordExecution(P1, submitted));

        assertEquals(List.of("The appointment A1 is not in your worklist"), failure.getErrors());
        assertSame(appointment, appointments.get("A1"));
        assertTrue(executions.findAll().isEmpty());
        assertTrue(audit.isEmpty());
        assertTrue(effects.isEmpty());
    }

    @Test
    @DisplayName("TC10S-50 rejects spaces-only appointment id on start")
    void rejectsSpacesOnlyAppointmentIdOnStart() {
        assertValidation(() -> service.startExecution(P1, "   "), "The appointment is required");
        assertTrue(appointmentReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-51 rejects spaces-only appointment id on record")
    void rejectsSpacesOnlyAppointmentIdOnRecord() {
        assertValidation(() -> service.recordExecution(P1, input("   ", VALID)), "The appointment is required");
        assertTrue(appointmentReads.isEmpty());
    }

    @Test
    @DisplayName("TC10S-52 rejects spaces-only clinical fields")
    void rejectsSpacesOnlyClinicalFields() {
        add(own(BOOKED, "A1"));
        Clinical spacesOnly = new Clinical(true, true, true, "   ", "   ", true, "   ");

        assertRecordValidation(spacesOnly, "The contrast substance is required", "The contrast dose is required",
                "The incident description is required");
    }

    @Test
    @DisplayName("TC10S-53 keeps surrounding spaces in clinical fields")
    void keepsSurroundingSpacesInClinicalFields() throws Exception {
        Appointment appointment = add(own(BOOKED, "A1"));
        Clinical withSpaces = new Clinical(true, true, true, "  Contrast A  ", "  10 mL  ", true, "  Mild nausea  ");

        ProcedureExecution result = service.recordExecution(P1, input("A1", withSpaces));

        assertSaved(result, "EXE-0001", appointment, withSpaces);
    }

    @Test
    @DisplayName("TC10S-54 counts surrounding spaces toward contrast limits")
    void countsSurroundingSpacesTowardContrastLimits() {
        add(own(BOOKED, "A1"));
        Clinical paddedContrast = performedWithContrast(" " + "s".repeat(99) + " ", " " + "d".repeat(99) + " ");

        assertRecordValidation(paddedContrast, "The contrast substance must be at most 100 characters",
                "The contrast dose must be at most 100 characters");
    }

    @Test
    @DisplayName("TC10S-55 counts surrounding spaces toward incident limit")
    void countsSurroundingSpacesTowardIncidentLimit() {
        add(own(BOOKED, "A1"));
        Clinical paddedIncident = performedWithIncident(" " + "i".repeat(999) + " ");

        assertRecordValidation(paddedIncident, "The incident description must be at most 1000 characters");
    }

    private void assertDenied(Executable action) {
        AccessDeniedException failure = assertThrows(AccessDeniedException.class, action);

        assertEquals(STAFF, failure.getRequester());
        assertEquals("Access denied to staff", failure.getMessage());
        assertEquals(List.of(new Read(STAFF, PERMISSION)), permissionChecks);
        assertEquals(List.of(new Audit(STAFF, "ACCESS_DENIED", PERMISSION)), audit);
        assertEquals(List.of("audit:ACCESS_DENIED"), effects);
        assertTrue(appointmentReads.isEmpty());
        assertTrue(worklistReads.isEmpty());
        assertTrue(patientReads.isEmpty());
        assertTrue(testTypeReads.isEmpty());
        assertTrue(executions.findAll().isEmpty());
    }

    private void assertRecordValidation(Clinical clinical, String... expectedMessages) {
        assertValidation(() -> service.recordExecution(P1, input("A1", clinical)), expectedMessages);
    }

    private void assertValidation(Executable action, String... expectedMessages) {
        List<ProcedureExecution> before = executions.findAll();
        Map<String, Appointment> priorAppointments = Map.copyOf(appointments);

        ValidationException failure = assertThrows(ValidationException.class, action);

        assertEquals(List.of(expectedMessages).stream().sorted().toList(),
                failure.getErrors().stream().sorted().toList());
        if (expectedMessages.length == 1) {
            assertEquals(expectedMessages[0], failure.getMessage());
        }
        assertTrue(audit.isEmpty());
        assertTrue(effects.isEmpty());
        assertEquals(before, executions.findAll());
        assertEquals(priorAppointments, appointments);
    }

    private void assertWorklistAudit() {
        assertEquals(List.of(new Read(P1, PERMISSION)), permissionChecks);
        assertEquals(List.of(new Audit(P1, "WORKLIST_ACCESSED", "WORKLIST:" + DAY)), audit);
        assertTrue(executions.findAll().isEmpty());
    }

    private void assertForm(ExecutionFormView result, Appointment appointment) {
        assertEquals(appointment.getAppointmentId(), result.getAppointment().getAppointmentId());
        assertEquals(appointment.getStatus(), result.getAppointment().getStatus());
        assertEquals(patient.getPatientId(), result.getPatient().getPatientId());
        assertEquals("T1", result.getTestType().getId());
        assertEquals("Check safety", result.getTestType().getSafetyInfo());
        assertTrue(result.getTestType().isRequiresConsent());
        assertTrue(result.getTestType().isRequiresContrast());
        assertEquals(List.of(new Read(P1, PERMISSION)), permissionChecks);
        assertEquals(List.of(new Read(P1, "A1")), appointmentReads);
        assertEquals(List.of(new Read(P1, "P1")), patientReads);
        assertEquals(List.of(new Read(P1, "T1")), testTypeReads);
        assertTrue(executions.findAll().isEmpty());
        assertTrue(audit.isEmpty());
    }

    private void assertSaved(ProcedureExecution result, String executionId, Appointment appointment, Clinical clinical) {
        ProcedureExecution expected = expected(executionId, appointment, clinical);
        String appointmentId = appointment.getAppointmentId();
        assertExecution(expected, result);
        assertExecution(expected, executions.findByAppointment(appointmentId));
        assertEquals(EXECUTED, appointments.get(appointmentId).getStatus());
        String target = "EXECUTION:" + executionId;
        List<Audit> events = new ArrayList<>(List.of(new Audit(P1, "EXECUTION_RECORDED", target)));
        List<String> expectedEffects = new ArrayList<>(List.of(
                "mark:" + appointmentId, "save:" + executionId, "audit:EXECUTION_RECORDED"));
        if (clinical.incident()) {
            events.add(new Audit(P1, "INCIDENT_RECORDED", target));
            expectedEffects.add("audit:INCIDENT_RECORDED");
        }
        assertEquals(events, audit);
        assertEquals(expectedEffects, effects);
    }

    private static void assertExecution(ProcedureExecution expected, ProcedureExecution actual) {
        assertAll(
                () -> assertEquals(expected.getExecutionId(), actual.getExecutionId()),
                () -> assertEquals(expected.getAppointmentId(), actual.getAppointmentId()),
                () -> assertEquals(expected.getPatientId(), actual.getPatientId()),
                () -> assertEquals(expected.getTestTypeId(), actual.getTestTypeId()),
                () -> assertEquals(expected.getPhysician(), actual.getPhysician()),
                () -> assertEquals(expected.getExecutedAt(), actual.getExecutedAt()),
                () -> assertEquals(expected.isPerformed(), actual.isPerformed()),
                () -> assertEquals(expected.isSafetyChecked(), actual.isSafetyChecked()),
                () -> assertEquals(expected.isConsentChecked(), actual.isConsentChecked()),
                () -> assertEquals(expected.getContrastSubstance(), actual.getContrastSubstance()),
                () -> assertEquals(expected.getContrastDose(), actual.getContrastDose()),
                () -> assertEquals(expected.isIncident(), actual.isIncident()),
                () -> assertEquals(expected.getIncidentDescription(), actual.getIncidentDescription()));
    }

    private Appointment add(Appointment appointment) {
        appointments.put(appointment.getAppointmentId(), appointment);
        return appointment;
    }

    private Appointment markExecuted(String requester, String id) {
        assertEquals(P1, requester);
        Appointment previous = appointments.get(id);
        assertTrue(previous.getStatus() == BOOKED || previous.getStatus() == RESCHEDULED);
        effects.add("mark:" + id);
        return add(new Appointment(id, previous.getNeedId(), previous.getPatientId(), previous.getTestTypeId(),
                previous.getRoom(), previous.getPhysician(), previous.getStart(), previous.getEnd(), EXECUTED,
                previous.isConfirmedByPatient()));
    }

    private void recordAudit(String requester, String event, String target) {
        audit.add(new Audit(requester, event, target));
        effects.add("audit:" + event);
    }

    private static ScheduleEntry entry(Appointment appointment) {
        return new ScheduleEntry(appointment, "Test patient", "Radiograph", "Preparation");
    }

    private static Appointment own(AppointmentStatus status, String id) {
        return appointment(id, "P1", "T1", P1, status, NOW);
    }

    private static Appointment appointment(String id, String patientId, String testTypeId, String physician,
            AppointmentStatus status, LocalDateTime start) {
        return new Appointment(id, "NEED-" + id, patientId, testTypeId, "Room 1", physician, start, start.plusMinutes(30),
                status);
    }

    private static TestType testType(String id, String safetyInfo, boolean consent, boolean contrast) {
        return new TestType(id, "Radiograph", "Imaging", "Room 1", 30, "Preparation", contrast, consent, safetyInfo,
                "ROUTINE", false, true);
    }

    private static ProcedureExecution input(String id, Clinical clinical) {
        return new ProcedureExecution(null, id, null, null, null, null, clinical.performed(), clinical.safety(),
                clinical.consent(), clinical.substance(), clinical.dose(), clinical.incident(), clinical.description());
    }

    private static ProcedureExecution expected(String executionId, Appointment appointment, Clinical clinical) {
        return new ProcedureExecution(executionId, appointment.getAppointmentId(), appointment.getPatientId(),
                appointment.getTestTypeId(), P1, NOW, clinical.performed(), clinical.safety(), clinical.consent(),
                clinical.substance(), clinical.dose(), clinical.incident(), clinical.description());
    }

    private static Clinical performedWithContrast(String substance, String dose) {
        return new Clinical(true, true, true, substance, dose, false, "");
    }

    private static Clinical performedWithIncident(String description) {
        return new Clinical(true, true, true, SUBSTANCE, DOSE, true, description);
    }

    private static Clinical notPerformed(boolean incident, String description) {
        return new Clinical(false, true, true, SUBSTANCE, DOSE, incident, description);
    }

    private static Clinical savedNotPerformed(String description) {
        return new Clinical(false, false, false, "", "", true, description);
    }

    private static <T> T doubleOf(Class<T> contract, InvocationHandler handler) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[] { contract }, handler));
    }

    private record Clinical(boolean performed, boolean safety, boolean consent, String substance, String dose,
            boolean incident, String description) { }

    private record Read(String requester, String target) { }

    private record WorklistRead(String requester, LocalDate date, String physician) { }

    private record Audit(String requester, String event, String target) { }

    /** Records repository writes alongside C5 calls and C7 audit events. */
    private class RecordingRepository extends InMemoryProcedureExecutionRepository {
        @Override
        public void save(ProcedureExecution execution) {
            effects.add("save:" + execution.getExecutionId());
            super.save(execution);
        }

        private void seed(ProcedureExecution execution) {
            super.save(execution);
        }
    }
}
