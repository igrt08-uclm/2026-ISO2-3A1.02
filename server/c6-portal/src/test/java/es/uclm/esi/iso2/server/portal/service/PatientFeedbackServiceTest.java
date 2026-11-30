package es.uclm.esi.iso2.server.portal.service;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.CANCELLED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.EXECUTED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.RESCHEDULED;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.CARE_QUALITY;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.COMMUNICATION;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.FACILITIES;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.WAITING_TIME;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import es.uclm.esi.iso2.common.portal.domain.SurveyAspect;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.portal.persistence.InMemoryIncidentReportRepository;
import es.uclm.esi.iso2.server.portal.persistence.InMemorySatisfactionSurveyRepository;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** Exercises the three UC04 server operations against the T.04 test design. */
class PatientFeedbackServiceTest {
    private static final String PATIENT = "patient";
    private static final String STAFF = "staff";
    private static final String PORTAL = "USE_PATIENT_PORTAL";
    private static final String DESCRIPTION = "Long delay at reception";
    private static final String COMMENTS = "Clear explanations and attentive staff";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);

    private final InMemoryIncidentReportRepository reports = new InMemoryIncidentReportRepository();
    private final InMemorySatisfactionSurveyRepository surveys = new InMemorySatisfactionSurveyRepository();
    private final Map<String, Appointment> appointments = new LinkedHashMap<>();
    private final List<AppointmentCall> appointmentCalls = new ArrayList<>();
    private final List<AuditEvent> audit = new ArrayList<>();
    private String linkedPatient = "P1";
    private int linkReads;
    private Exception testTypeFailure;

    private final IRoleManagementService c1 = doubleOf(IRoleManagementService.class, (proxy, method, args) ->
            switch (method.getName()) {
                case "hasPermission" -> PATIENT.equals(args[0]) && PORTAL.equals(args[1]);
                case "getLinkedPatientId" -> {
                    assertEquals(PATIENT, args[0]);
                    linkReads++;
                    yield linkedPatient;
                }
                default -> throw new AssertionError("Unexpected C1 call: " + method.getName());
            });

    private final IAppointmentService c5 = doubleOf(IAppointmentService.class, (proxy, method, args) -> {
        if (!method.getName().equals("getAppointmentsOfPatient")) {
            throw new AssertionError("Unexpected C5 call: " + method.getName());
        }
        appointmentCalls.add(new AppointmentCall((String) args[0], (String) args[1]));
        return appointments.values().stream().filter(value -> value.getPatientId().equals(args[1])).toList();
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

    private final PatientFeedbackService service =
            new PatientFeedbackService(reports, surveys, c5, c2, c1, this::recordAudit, CLOCK);

    @Test
    @DisplayName("TC04S-01 lists empty appointments")
    void listsEmptyAppointments() throws Exception {
        List<PatientAppointmentView> result = service.getMyAppointments(PATIENT);

        assertTrue(result.isEmpty());
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC04S-02 lists all own appointments descending and enriched")
    void listsAllOwnAppointmentsDescendingAndEnriched() throws Exception {
        Appointment pastExecuted = appointment("A5", "P1", "T1", -3, EXECUTED);
        Appointment pastBooked = appointment("A4", "P1", "T2", -2, BOOKED);
        Appointment pastRescheduled = appointment("A3", "P1", "T1", -1, RESCHEDULED);
        Appointment futureBooked = appointment("A1", "P1", "T2", 1, BOOKED);
        Appointment futureCancelled = appointment("A6", "P1", "T1", 2, CANCELLED);
        add(pastBooked, futureCancelled, pastExecuted, futureBooked, pastRescheduled, anotherPatientsAppointment(-1));

        List<PatientAppointmentView> result = service.getMyAppointments(PATIENT);

        assertEquals(5, result.size());
        assertView(result.get(0), futureCancelled, "Radiograph", "Remove jewellery");
        assertView(result.get(1), futureBooked, "Ultrasound", "Drink water");
        assertView(result.get(2), pastRescheduled, "Radiograph", "Remove jewellery");
        assertView(result.get(3), pastBooked, "Ultrasound", "Drink water");
        assertView(result.get(4), pastExecuted, "Radiograph", "Remove jewellery");
        assertEquals(List.of(new AppointmentCall(PATIENT, "P1")), appointmentCalls);
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC04S-03 lists appointment when test type access is denied")
    void listsAppointmentWhenTestTypeAccessIsDenied() throws Exception {
        Appointment earlier = own(BOOKED, -2, "A1");
        Appointment later = appointment("A3", "P1", "T2", 1, RESCHEDULED);
        add(earlier, later);
        testTypeFailure = new AccessDeniedException(PATIENT);

        List<PatientAppointmentView> result = service.getMyAppointments(PATIENT);

        assertEquals(2, result.size());
        assertView(result.get(0), later, "Ultrasound", "Drink water");
        assertView(result.get(1), earlier, "", "");
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC04S-04 lists appointment when test type is invalid")
    void listsAppointmentWhenTestTypeIsInvalid() throws Exception {
        Appointment ownAppointment = own(BOOKED, -1);
        add(ownAppointment);
        testTypeFailure = new ValidationException(List.of("C2 test fixture error"));

        List<PatientAppointmentView> result = service.getMyAppointments(PATIENT);

        assertEquals(1, result.size());
        assertView(result.getFirst(), ownAppointment, "", "");
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC04S-05 denies list without portal permission")
    void deniesListWithoutPortalPermission() {
        assertDenied(() -> service.getMyAppointments(STAFF));
    }

    @Test
    @DisplayName("TC04S-06 requires linked patient for list when null")
    void requiresLinkedPatientForListWhenNull() {
        linkedPatient = null;

        assertValidation(() -> service.getMyAppointments(PATIENT),
                "No patient record is linked to this user account");
        assertTrue(appointmentCalls.isEmpty());
    }

    @Test
    @DisplayName("TC04S-07 requires linked patient for list when blank")
    void requiresLinkedPatientForListWhenBlank() {
        linkedPatient = "   ";

        assertValidation(() -> service.getMyAppointments(PATIENT),
                "No patient record is linked to this user account");
        assertTrue(appointmentCalls.isEmpty());
    }

    @Test
    @DisplayName("TC04S-08 lists appointments with convenience constructor")
    void listsAppointmentsWithConvenienceConstructor() throws Exception {
        PatientFeedbackService defaultService = new PatientFeedbackService(c5, c2, c1, this::recordAudit);

        List<PatientAppointmentView> result = defaultService.getMyAppointments(PATIENT);

        assertTrue(result.isEmpty());
        assertAccessAudit();
    }

    @Test
    @DisplayName("TC04S-09 submits incident report for past own appointment")
    void submitsIncidentReportForPastOwnAppointment() throws Exception {
        add(own(BOOKED, -1));

        IncidentReport result = service.submitIncidentReport(PATIENT, "A1", DESCRIPTION);

        assertSavedReport(result, "INC-0001", "A1", DESCRIPTION);
        assertAudit(PATIENT, "INCIDENT_REPORTED", "INCIDENT_REPORT:INC-0001");
    }

    @Test
    @DisplayName("TC04S-10 submits incident report for upcoming own appointment")
    void submitsIncidentReportForUpcomingOwnAppointment() throws Exception {
        add(own(RESCHEDULED, 1));

        IncidentReport result = service.submitIncidentReport(PATIENT, "A1", DESCRIPTION);

        assertSavedReport(result, "INC-0001", "A1", DESCRIPTION);
        assertAudit(PATIENT, "INCIDENT_REPORTED", "INCIDENT_REPORT:INC-0001");
    }

    @Test
    @DisplayName("TC04S-11 submits multiple incident reports for same appointment")
    void submitsMultipleIncidentReportsForSameAppointment() throws Exception {
        add(own(BOOKED, -1));

        IncidentReport first = service.submitIncidentReport(PATIENT, "A1", "First issue");
        IncidentReport second = service.submitIncidentReport(PATIENT, "A1", "Second issue");

        assertSavedReport(first, "INC-0001", "A1", "First issue");
        assertSavedReport(second, "INC-0002", "A1", "Second issue");
        assertEquals(2, reports.findByAppointment("A1").size());
        assertEquals(List.of(
                new AuditEvent(PATIENT, "INCIDENT_REPORTED", "INCIDENT_REPORT:INC-0001"),
                new AuditEvent(PATIENT, "INCIDENT_REPORTED", "INCIDENT_REPORT:INC-0002")), audit);
    }

    @Test
    @DisplayName("TC04S-12 trims incident description before saving")
    void trimsIncidentDescriptionBeforeSaving() throws Exception {
        add(own(BOOKED, -1));

        IncidentReport result = service.submitIncidentReport(PATIENT, "A1", "  " + DESCRIPTION + "  ");

        assertSavedReport(result, "INC-0001", "A1", DESCRIPTION);
        assertAudit(PATIENT, "INCIDENT_REPORTED", "INCIDENT_REPORT:INC-0001");
    }

    @Test
    @DisplayName("TC04S-13 accepts incident description at max length")
    void acceptsIncidentDescriptionAtMaxLength() throws Exception {
        add(own(BOOKED, -1));
        String maxDescription = "a".repeat(1000);

        IncidentReport result = service.submitIncidentReport(PATIENT, "A1", maxDescription);

        assertSavedReport(result, "INC-0001", "A1", maxDescription);
        assertAudit(PATIENT, "INCIDENT_REPORTED", "INCIDENT_REPORT:INC-0001");
    }

    @Test
    @DisplayName("TC04S-14 denies incident report without portal permission")
    void deniesIncidentReportWithoutPortalPermission() {
        assertDenied(() -> service.submitIncidentReport(STAFF, null, null));
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-15 requires linked patient before checking incident input")
    void requiresLinkedPatientBeforeCheckingIncidentInput() {
        linkedPatient = "   ";

        assertValidation(() -> service.submitIncidentReport(PATIENT, null, null),
                "No patient record is linked to this user account");
        assertTrue(appointmentCalls.isEmpty());
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-16 rejects null appointment id for incident")
    void rejectsNullAppointmentIdForIncident() {
        assertValidation(() -> service.submitIncidentReport(PATIENT, null, DESCRIPTION),
                "The appointment is required");
        assertTrue(appointmentCalls.isEmpty());
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-17 rejects blank appointment id for incident")
    void rejectsBlankAppointmentIdForIncident() {
        assertValidation(() -> service.submitIncidentReport(PATIENT, "   ", DESCRIPTION),
                "The appointment is required");
        assertTrue(appointmentCalls.isEmpty());
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-18 rejects unknown appointment id for incident")
    void rejectsUnknownAppointmentIdForIncident() {
        assertValidation(() -> service.submitIncidentReport(PATIENT, "AX", null),
                "The appointment AX was not found for your account");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-19 rejects another patients appointment for incident")
    void rejectsAnotherPatientsAppointmentForIncident() {
        add(anotherPatientsAppointment(-1));

        assertValidation(() -> service.submitIncidentReport(PATIENT, "A2", DESCRIPTION),
                "The appointment A2 was not found for your account");
        assertEquals(List.of(new AppointmentCall(PATIENT, "P1")), appointmentCalls);
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-20 rejects null incident description")
    void rejectsNullIncidentDescription() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.submitIncidentReport(PATIENT, "A1", null),
                "The incident description is required");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-21 rejects empty incident description")
    void rejectsEmptyIncidentDescription() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.submitIncidentReport(PATIENT, "A1", ""),
                "The incident description is required");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-22 rejects spaces only incident description")
    void rejectsSpacesOnlyIncidentDescription() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.submitIncidentReport(PATIENT, "A1", "   "),
                "The incident description is required");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-23 rejects incident description over max length")
    void rejectsIncidentDescriptionOverMaxLength() {
        add(own(BOOKED, -1));
        String tooLong = "a".repeat(1001);

        assertValidation(() -> service.submitIncidentReport(PATIENT, "A1", tooLong),
                "The incident description must be at most 1000 characters");
        assertTrue(reports.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-24 submits survey for past booked appointment")
    void submitsSurveyForPastBookedAppointment() throws Exception {
        add(own(BOOKED, -1));
        Map<SurveyAspect, Integer> ratings = validRatings(1, 3, 4, 5);

        SatisfactionSurvey result = service.submitSatisfactionSurvey(PATIENT, "A1", ratings, COMMENTS);

        assertSavedSurvey(result, "SRV-0001", "A1", ratings, COMMENTS);
        assertThrows(UnsupportedOperationException.class, () -> result.getRatings().put(CARE_QUALITY, 2));
        assertAudit(PATIENT, "SURVEY_SUBMITTED", "SATISFACTION_SURVEY:SRV-0001");
    }

    @Test
    @DisplayName("TC04S-25 submits survey for past rescheduled appointment and increments id")
    void submitsSurveyForPastRescheduledAppointmentAndIncrementsId() throws Exception {
        add(own(BOOKED, -2, "A1"), own(RESCHEDULED, -1, "A3"));
        Map<SurveyAspect, Integer> ratings = validRatings(5, 1, 5, 1);
        surveys.save(new SatisfactionSurvey("SRV-0001", "A1", "P1", NOW.minusMinutes(1), ratings, ""));

        SatisfactionSurvey result = service.submitSatisfactionSurvey(PATIENT, "A3", ratings, "");

        assertSavedSurvey(result, "SRV-0002", "A3", ratings, "");
        assertEquals(2, surveys.findAll().size());
        assertAudit(PATIENT, "SURVEY_SUBMITTED", "SATISFACTION_SURVEY:SRV-0002");
    }

    @Test
    @DisplayName("TC04S-26 normalizes null comments to empty string")
    void normalizesNullCommentsToEmptyString() throws Exception {
        add(own(BOOKED, -1));
        Map<SurveyAspect, Integer> ratings = validRatings(4, 4, 4, 4);

        SatisfactionSurvey result = service.submitSatisfactionSurvey(PATIENT, "A1", ratings, null);

        assertSavedSurvey(result, "SRV-0001", "A1", ratings, "");
        assertAudit(PATIENT, "SURVEY_SUBMITTED", "SATISFACTION_SURVEY:SRV-0001");
    }

    @Test
    @DisplayName("TC04S-27 trims survey comments before saving")
    void trimsSurveyCommentsBeforeSaving() throws Exception {
        add(own(BOOKED, -1));
        Map<SurveyAspect, Integer> ratings = validRatings(4, 4, 4, 4);

        SatisfactionSurvey result = service.submitSatisfactionSurvey(
                PATIENT, "A1", ratings, "  Very attentive staff  ");

        assertSavedSurvey(result, "SRV-0001", "A1", ratings, "Very attentive staff");
        assertAudit(PATIENT, "SURVEY_SUBMITTED", "SATISFACTION_SURVEY:SRV-0001");
    }

    @Test
    @DisplayName("TC04S-28 accepts survey comments at max length")
    void acceptsSurveyCommentsAtMaxLength() throws Exception {
        add(own(BOOKED, -1));
        Map<SurveyAspect, Integer> ratings = validRatings(3, 3, 3, 3);
        String maxComments = "b".repeat(1000);

        SatisfactionSurvey result = service.submitSatisfactionSurvey(PATIENT, "A1", ratings, maxComments);

        assertSavedSurvey(result, "SRV-0001", "A1", ratings, maxComments);
        assertAudit(PATIENT, "SURVEY_SUBMITTED", "SATISFACTION_SURVEY:SRV-0001");
    }

    @Test
    @DisplayName("TC04S-29 denies survey without portal permission")
    void deniesSurveyWithoutPortalPermission() {
        assertDenied(() -> service.submitSatisfactionSurvey(STAFF, null, null, null));
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-30 requires linked patient for survey")
    void requiresLinkedPatientForSurvey() {
        linkedPatient = null;

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, null, null, null),
                "No patient record is linked to this user account");
        assertTrue(appointmentCalls.isEmpty());
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-31 rejects blank appointment id for survey")
    void rejectsBlankAppointmentIdForSurvey() {
        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "   ", validRatings(4, 4, 4, 4), COMMENTS),
                "The appointment is required");
        assertTrue(appointmentCalls.isEmpty());
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-32 rejects another patients appointment for survey")
    void rejectsAnotherPatientsAppointmentForSurvey() {
        add(anotherPatientsAppointment(-1));

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A2", validRatings(4, 4, 4, 4), COMMENTS),
                "The appointment A2 was not found for your account");
        assertEquals(List.of(new AppointmentCall(PATIENT, "P1")), appointmentCalls);
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-33 rejects cancelled appointment before time check")
    void rejectsCancelledAppointmentBeforeTimeCheck() {
        add(own(CANCELLED, 1));

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", validRatings(4, 4, 4, 4), COMMENTS),
                "Cancelled appointments cannot receive a satisfaction survey");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-34 rejects survey at exact start time")
    void rejectsSurveyAtExactStartTime() {
        add(own(BOOKED, 0));

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", validRatings(4, 4, 4, 4), COMMENTS),
                "Satisfaction surveys can only be submitted for past appointments");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-35 rejects survey for future appointment")
    void rejectsSurveyForFutureAppointment() {
        add(own(BOOKED, 1));

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", validRatings(4, 4, 4, 4), COMMENTS),
                "Satisfaction surveys can only be submitted for past appointments");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-36 rejects duplicate survey before validating ratings and comments")
    void rejectsDuplicateSurveyBeforeValidatingRatingsAndComments() {
        add(own(BOOKED, -1));
        SatisfactionSurvey existing = new SatisfactionSurvey(
                "SRV-0001", "A1", "P1", NOW.minusMinutes(1), validRatings(4, 4, 4, 4), COMMENTS);
        surveys.save(existing);

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", null, "c".repeat(1001)),
                "A satisfaction survey has already been submitted for this appointment");
        assertEquals(1, surveys.findAll().size());
        assertSame(existing, surveys.findByAppointment("A1"));
    }

    @Test
    @DisplayName("TC04S-37 rejects null ratings map")
    void rejectsNullRatingsMap() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", null, COMMENTS),
                "A rating for every aspect is required");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-38 rejects missing survey aspect")
    void rejectsMissingSurveyAspect() {
        add(own(BOOKED, -1));
        Map<SurveyAspect, Integer> ratings = new EnumMap<>(SurveyAspect.class);
        ratings.put(CARE_QUALITY, 4);
        ratings.put(WAITING_TIME, 3);
        ratings.put(COMMUNICATION, 5);

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", ratings, COMMENTS),
                "A rating for every aspect is required");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-39 rejects null rating value")
    void rejectsNullRatingValue() {
        add(own(BOOKED, -1));
        Map<SurveyAspect, Integer> ratings = new LinkedHashMap<>();
        ratings.put(CARE_QUALITY, 4);
        ratings.put(WAITING_TIME, 3);
        ratings.put(COMMUNICATION, null);
        ratings.put(FACILITIES, 5);

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", ratings, COMMENTS),
                "A rating for every aspect is required");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-40 rejects rating below minimum")
    void rejectsRatingBelowMinimum() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", validRatings(4, 0, 4, 4), COMMENTS),
                "Every rating must be between 1 and 5");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-41 rejects rating above maximum")
    void rejectsRatingAboveMaximum() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.submitSatisfactionSurvey(PATIENT, "A1", validRatings(6, 4, 4, 4), COMMENTS),
                "Every rating must be between 1 and 5");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-42 rejects survey comments over max length")
    void rejectsSurveyCommentsOverMaxLength() {
        add(own(BOOKED, -1));

        assertValidation(() -> service.submitSatisfactionSurvey(
                        PATIENT, "A1", validRatings(4, 4, 4, 4), "b".repeat(1001)),
                "Comments must be at most 1000 characters");
        assertTrue(surveys.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC04S-43 collects ratings and comments errors together")
    void collectsRatingsAndCommentsErrorsTogether() {
        add(own(BOOKED, -1));
        Map<SurveyAspect, Integer> ratings = new EnumMap<>(SurveyAspect.class);
        ratings.put(CARE_QUALITY, 4);
        ratings.put(WAITING_TIME, 0);
        ratings.put(COMMUNICATION, 5);

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.submitSatisfactionSurvey(PATIENT, "A1", ratings, "b".repeat(1001)));

        assertEquals(Set.of(
                "A rating for every aspect is required",
                "Every rating must be between 1 and 5",
                "Comments must be at most 1000 characters"), Set.copyOf(error.getErrors()));
        assertEquals(3, error.getErrors().size());
        assertTrue(surveys.findAll().isEmpty());
    }

    private void assertDenied(Executable action) {
        AccessDeniedException error = assertThrows(AccessDeniedException.class, action);
        assertEquals("Access denied to " + STAFF, error.getMessage());
        assertAudit(STAFF, "ACCESS_DENIED", PORTAL);
        assertEquals(0, linkReads);
        assertTrue(appointmentCalls.isEmpty());
    }

    private void assertValidation(Executable action, String message) {
        ValidationException error = assertThrows(ValidationException.class, action);
        assertEquals(List.of(message), error.getErrors());
    }

    private void assertSavedReport(IncidentReport result, String id, String appointmentId, String description) {
        assertAll(
                () -> assertEquals(id, result.getReportId()),
                () -> assertEquals(appointmentId, result.getAppointmentId()),
                () -> assertEquals("P1", result.getPatientId()),
                () -> assertEquals(NOW, result.getSubmittedAt()),
                () -> assertEquals(description, result.getDescription()));
        assertSame(result, reports.findById(id));
    }

    private void assertSavedSurvey(SatisfactionSurvey result, String id, String appointmentId,
            Map<SurveyAspect, Integer> ratings, String comments) {
        assertAll(
                () -> assertEquals(id, result.getSurveyId()),
                () -> assertEquals(appointmentId, result.getAppointmentId()),
                () -> assertEquals("P1", result.getPatientId()),
                () -> assertEquals(NOW, result.getSubmittedAt()),
                () -> assertEquals(ratings, result.getRatings()),
                () -> assertEquals(comments, result.getComments()));
        assertSame(result, surveys.findById(id));
        assertSame(result, surveys.findByAppointment(appointmentId));
    }

    private static void assertView(PatientAppointmentView view, Appointment appointment, String name,
            String preparation) {
        assertAll(
                () -> assertSame(appointment, view.getAppointment()),
                () -> assertEquals(name, view.getTestTypeName()),
                () -> assertEquals(preparation, view.getPreparation()),
                () -> assertFalse(view.isPendingRescheduleRequest()));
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

    private static Appointment own(AppointmentStatus status, int minutes) {
        return own(status, minutes, "A1");
    }

    private static Appointment own(AppointmentStatus status, int minutes, String id) {
        return appointment(id, "P1", "T1", minutes, status);
    }

    private static Appointment anotherPatientsAppointment(int minutes) {
        return appointment("A2", "P2", "T1", minutes, BOOKED);
    }

    private static Appointment appointment(String id, String patientId, String testTypeId, int minutes,
            AppointmentStatus status) {
        LocalDateTime start = NOW.plusMinutes(minutes);
        return new Appointment(id, "NEED-" + id, patientId, testTypeId, "Room 1", "physician", start,
                start.plusMinutes(30), status, false);
    }

    private static Map<SurveyAspect, Integer> validRatings(int care, int waiting, int communication, int facilities) {
        Map<SurveyAspect, Integer> ratings = new EnumMap<>(SurveyAspect.class);
        ratings.put(CARE_QUALITY, care);
        ratings.put(WAITING_TIME, waiting);
        ratings.put(COMMUNICATION, communication);
        ratings.put(FACILITIES, facilities);
        return ratings;
    }

    private static TestType testType(String id, String name, String preparation) {
        return new TestType(id, name, "Imaging", "Room 1", 30, preparation, false, false, "", "ROUTINE",
                false, true);
    }

    private static <T> T doubleOf(Class<T> contract, InvocationHandler handler) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[] { contract }, handler));
    }

    private record AppointmentCall(String requester, String patientId) { }

    private record AuditEvent(String requester, String action, String resource) { }
}
