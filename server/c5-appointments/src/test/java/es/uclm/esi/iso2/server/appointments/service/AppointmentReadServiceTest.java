package es.uclm.esi.iso2.server.appointments.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.AppointmentRepositoryFake;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakeClinicalOrderService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakePatientService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakeRoleManagementService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakeSystemParameterService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.RecordingAuditRecorder;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.RecordingAuditRecorder.AuditEntry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Tests of the read-only methods that C5 1.2.3 adds for UC08, UC11, UC16, UC02 and UC21 (#350), and of the change in
 * {@code getFreeSlots} for {@code ORDER_PROCEDURES}. Each test names its case of
 * {@code doc/testing/test-cases/C5-patch-1.2.3-test-design.md} (TC-C5P3-xx) in its display name. The service uses an
 * in-memory repository, the test doubles of C1, C2, C3 and C4, and the same fixed clock as {@link AppointmentServiceTest}.
 * {@code mgarcia} is the physician who owns the appointments; {@code lmartin} has MANAGE_APPOINTMENTS by default.
 */
@DisplayName("AppointmentService reads of C5 1.2.3 (#350)")
class AppointmentReadServiceTest {
    private static final String PHYSICIAN = "mgarcia";
    private static final String OTHER_PHYSICIAN = "admin";
    private static final String MANAGER = "lmartin";
    private static final String UNKNOWN = "nobody";

    private static final String PATIENT = "P-0001";
    private static final String TEST_TYPE = "TT-01";
    private static final String OTHER_TEST_TYPE = "TT-02";
    private static final String ROOM = "Room 1";
    private static final String OTHER_ROOM = "Room 2";
    private static final String NEED_1 = "NEED-0001";
    private static final String NEED_2 = "NEED-0002";
    private static final String NEED_3 = "NEED-0003";

    private static final String APPOINTMENTS = "appointments";
    private static final String DENIED = "APPOINTMENT_ACCESS_DENIED";
    private static final String PERIOD_REQUIRED = "The period is required.";
    private static final String END_BEFORE_START = "The end date cannot be before the start date.";

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-24T08:00:00Z"), ZoneOffset.UTC);

    private FakeRoleManagementService roles;
    private RecordingAuditRecorder audit;
    private AppointmentRepositoryFake appointments;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        roles = new FakeRoleManagementService();
        audit = new RecordingAuditRecorder();
        appointments = new AppointmentRepositoryFake();
        service = new AppointmentService(appointments, new FakeClinicalOrderService(), new FakePatientService(),
                new FakeSystemParameterService(), roles, audit, CLOCK);
    }

    /** Saves an appointment of the patient P-0001 that lasts 15 minutes. */
    private Appointment save(String id, String needId, String testTypeId, String room, String physician,
            LocalDateTime start, AppointmentStatus status) {
        Appointment appointment = new Appointment(id, needId, PATIENT, testTypeId, room, physician, start,
                start.plusMinutes(15), status, false);
        appointments.save(appointment);
        return appointment;
    }

    /** Saves an appointment of TT-01 in Room 1 with the physician {@code mgarcia}. */
    private Appointment save(String id, String needId, LocalDateTime start, AppointmentStatus status) {
        return save(id, needId, TEST_TYPE, ROOM, PHYSICIAN, start, status);
    }

    private static LocalDateTime at(LocalDate day, int hour, int minute) {
        return LocalDateTime.of(day, LocalTime.of(hour, minute));
    }

    private void assertDenied(String requester, Executable call) {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class, call);
        assertEquals(requester, denied.getRequester());
        assertEquals(List.of(new AuditEntry(requester, DENIED, APPOINTMENTS)), audit.entries());
    }

    private static void assertValidation(Executable call, String message) {
        ValidationException error = assertThrows(ValidationException.class, call);
        assertEquals(List.of(message), error.getErrors());
    }

    private static List<String> idsOf(List<Appointment> found) {
        return found.stream().map(Appointment::getAppointmentId).toList();
    }

    // ---- findActiveAppointmentByNeed (UC08) ----

    @Test
    @DisplayName("TC-C5P3-01 a user with only USE_PATIENT_PORTAL is denied and the attempt is registered")
    void findActiveByNeedDeniesWithoutOrderOrManagerPermission() {
        roles.grantOnly("admin", "USE_PATIENT_PORTAL");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertDenied("admin", () -> service.findActiveAppointmentByNeed("admin", NEED_1));
    }

    @Test
    @DisplayName("TC-C5P3-02 an unknown user is denied and the attempt is registered")
    void findActiveByNeedDeniesUnknownUser() {
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertDenied(UNKNOWN, () -> service.findActiveAppointmentByNeed(UNKNOWN, NEED_1));
    }

    @Test
    @DisplayName("TC-C5P3-03 ORDER_PROCEDURES gives the appointment of the own order and registers nothing")
    void findActiveByNeedAllowsOrderProcedures() throws Exception {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        Optional<Appointment> found = service.findActiveAppointmentByNeed(PHYSICIAN, NEED_1);
        assertEquals("APT-0001", found.orElseThrow().getAppointmentId());
        assertTrue(audit.entries().isEmpty());
    }

    @Test
    @DisplayName("TC-C5P3-04 MANAGE_APPOINTMENTS gives the appointment of any physician")
    void findActiveByNeedAllowsManageAppointments() throws Exception {
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        Optional<Appointment> found = service.findActiveAppointmentByNeed(MANAGER, NEED_1);
        assertEquals("APT-0001", found.orElseThrow().getAppointmentId());
        assertTrue(audit.entries().isEmpty());
    }

    @Test
    @DisplayName("TC-C5P3-05 a RESCHEDULED appointment is the current one of its need")
    void findActiveByNeedReturnsRescheduled() throws Exception {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.RESCHEDULED);
        assertEquals(AppointmentStatus.RESCHEDULED,
                service.findActiveAppointmentByNeed(PHYSICIAN, NEED_1).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("TC-C5P3-06 an EXECUTED appointment is the current one of its need")
    void findActiveByNeedReturnsExecuted() throws Exception {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.EXECUTED);
        assertEquals(AppointmentStatus.EXECUTED,
                service.findActiveAppointmentByNeed(PHYSICIAN, NEED_1).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("TC-C5P3-07 a need with only CANCELLED appointments gives empty")
    void findActiveByNeedWithOnlyCancelledIsEmpty() throws Exception {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        save("APT-0001", NEED_2, at(DAY, 9, 0), AppointmentStatus.CANCELLED);
        assertFalse(service.findActiveAppointmentByNeed(PHYSICIAN, NEED_2).isPresent());
    }

    @Test
    @DisplayName("TC-C5P3-08 a need rebooked after a cancellation gives the new appointment")
    void findActiveByNeedReturnsRebookedAppointment() throws Exception {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        save("APT-0010", NEED_3, at(DAY, 9, 0), AppointmentStatus.CANCELLED);
        save("APT-0011", NEED_3, at(DAY, 10, 0), AppointmentStatus.BOOKED);
        assertEquals("APT-0011", service.findActiveAppointmentByNeed(PHYSICIAN, NEED_3).orElseThrow().getAppointmentId());
    }

    @Test
    @DisplayName("TC-C5P3-09 an unknown need gives empty")
    void findActiveByNeedUnknownIsEmpty() throws Exception {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        assertFalse(service.findActiveAppointmentByNeed(PHYSICIAN, "NEED-9999").isPresent());
    }

    @Test
    @DisplayName("TC-C5P3-10 a null need id is rejected with the message of the need")
    void findActiveByNeedRejectsNullNeedId() {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        assertValidation(() -> service.findActiveAppointmentByNeed(PHYSICIAN, null),
                "The scheduling need is required");
    }

    @Test
    @DisplayName("TC-C5P3-11 a blank need id is rejected with the message of the need")
    void findActiveByNeedRejectsBlankNeedId() {
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        assertValidation(() -> service.findActiveAppointmentByNeed(PHYSICIAN, "   "),
                "The scheduling need is required");
    }

    @Test
    @DisplayName("TC-C5P3-12 ORDER_PROCEDURES does not show the appointment of a foreign need")
    void findActiveByNeedHidesForeignNeedFromOrderProcedures() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "ORDER_PROCEDURES");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertFalse(service.findActiveAppointmentByNeed(OTHER_PHYSICIAN, NEED_1).isPresent());
    }

    @Test
    @DisplayName("TC-C5P3-13 MANAGE_APPOINTMENTS shows the appointment of a foreign need")
    void findActiveByNeedManagerSeesForeignNeed() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "MANAGE_APPOINTMENTS");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertEquals(PHYSICIAN, service.findActiveAppointmentByNeed(OTHER_PHYSICIAN, NEED_1).orElseThrow()
                .getPhysician());
    }

    // ---- findAppointmentsByNeedIds (UC11) ----

    @Test
    @DisplayName("TC-C5P3-14 a user without CONSULT_OWN_METRICS is denied and the attempt is registered")
    void findByNeedIdsDeniesWithoutConsultOwnMetrics() {
        roles.grantOnly("admin", "USE_PATIENT_PORTAL");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertDenied("admin", () -> service.findAppointmentsByNeedIds("admin", List.of(NEED_1)));
    }

    @Test
    @DisplayName("TC-C5P3-15 the cancelled appointments of the needs are not returned")
    void findByNeedIdsReturnsOnlyNotCancelled() throws Exception {
        roles.grantOnly(PHYSICIAN, "CONSULT_OWN_METRICS");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, at(DAY, 10, 0), AppointmentStatus.CANCELLED);
        assertEquals(List.of("APT-0001"), idsOf(service.findAppointmentsByNeedIds(PHYSICIAN, List.of(NEED_1, NEED_2))));
    }

    @Test
    @DisplayName("TC-C5P3-16 the appointments of another physician are never returned, even with their need ids")
    void findByNeedIdsNeverReturnsForeignAppointments() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "CONSULT_OWN_METRICS");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertTrue(service.findAppointmentsByNeedIds(OTHER_PHYSICIAN, List.of(NEED_1)).isEmpty());
    }

    @Test
    @DisplayName("TC-C5P3-17 a need id with no appointment is ignored")
    void findByNeedIdsIgnoresUnknownNeeds() throws Exception {
        roles.grantOnly(PHYSICIAN, "CONSULT_OWN_METRICS");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001"), idsOf(service.findAppointmentsByNeedIds(PHYSICIAN, List.of(NEED_1, "NEED-9999"))));
    }

    @Test
    @DisplayName("TC-C5P3-18 an empty list of need ids gives an empty list")
    void findByNeedIdsEmptyListGivesEmpty() throws Exception {
        roles.grantOnly(PHYSICIAN, "CONSULT_OWN_METRICS");
        assertTrue(service.findAppointmentsByNeedIds(PHYSICIAN, List.of()).isEmpty());
    }

    @Test
    @DisplayName("TC-C5P3-19 a null list of need ids is rejected with the message of the needs")
    void findByNeedIdsRejectsNullList() {
        roles.grantOnly(PHYSICIAN, "CONSULT_OWN_METRICS");
        assertValidation(() -> service.findAppointmentsByNeedIds(PHYSICIAN, null),
                "The scheduling needs are required");
    }

    @Test
    @DisplayName("TC-C5P3-20 the result is sorted by start and then by id")
    void findByNeedIdsSortedByStartThenId() throws Exception {
        roles.grantOnly(PHYSICIAN, "CONSULT_OWN_METRICS");
        save("APT-0003", NEED_1, at(DAY, 11, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0001", NEED_2, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001", "APT-0002", "APT-0003"),
                idsOf(service.findAppointmentsByNeedIds(PHYSICIAN, List.of(NEED_1, NEED_2))));
    }

    @Test
    @DisplayName("TC-C5P3-21 MANAGE_APPOINTMENTS alone does not allow the reads of needs")
    void findByNeedIdsDeniesManageAppointmentsAlone() {
        roles.grantOnly("admin", "MANAGE_APPOINTMENTS");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertDenied("admin", () -> service.findAppointmentsByNeedIds("admin", List.of(NEED_1)));
    }

    // ---- findAppointmentsInPeriod (UC16) ----

    @Test
    @DisplayName("TC-C5P3-22 a user without GENERATE_REPORTS is denied and the attempt is registered")
    void findInPeriodDeniesWithoutGenerateReports() {
        roles.grantOnly("admin", "USE_PATIENT_PORTAL");
        assertDenied("admin", () -> service.findAppointmentsInPeriod("admin", DAY, DAY, null, null));
    }

    @Test
    @DisplayName("TC-C5P3-23 the period returns the appointments of every state")
    void findInPeriodReturnsEveryState() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, at(DAY, 10, 0), AppointmentStatus.RESCHEDULED);
        save("APT-0003", NEED_3, at(DAY, 11, 0), AppointmentStatus.EXECUTED);
        save("APT-0004", "NEED-0004", at(DAY, 12, 0), AppointmentStatus.CANCELLED);
        Set<AppointmentStatus> states = Set.copyOf(service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, DAY, null, null)
                .stream().map(Appointment::getStatus).toList());
        assertEquals(Set.of(AppointmentStatus.values()), states);
    }

    @Test
    @DisplayName("TC-C5P3-24 both end days of the period are included")
    void findInPeriodIncludesBothEndDays() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        save("APT-0001", NEED_1, at(DAY, 8, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, at(DAY.plusDays(2), 23, 30), AppointmentStatus.BOOKED);
        save("APT-0003", NEED_3, at(DAY.plusDays(3), 8, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001", "APT-0002"),
                idsOf(service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, DAY.plusDays(2), null, null)));
    }

    @Test
    @DisplayName("TC-C5P3-25 the test type filter keeps only the appointments of that test type")
    void findInPeriodFiltersByTestType() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        save("APT-0001", NEED_1, TEST_TYPE, ROOM, PHYSICIAN, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, OTHER_TEST_TYPE, ROOM, PHYSICIAN, at(DAY, 10, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001"), idsOf(service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, DAY, TEST_TYPE, null)));
    }

    @Test
    @DisplayName("TC-C5P3-26 the room filter keeps only the appointments of that room")
    void findInPeriodFiltersByRoom() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        save("APT-0001", NEED_1, TEST_TYPE, ROOM, PHYSICIAN, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, TEST_TYPE, OTHER_ROOM, PHYSICIAN, at(DAY, 10, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001"), idsOf(service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, DAY, null, ROOM)));
    }

    @Test
    @DisplayName("TC-C5P3-27 both filters together keep only the appointments that match both")
    void findInPeriodFiltersByTestTypeAndRoom() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        save("APT-0001", NEED_1, TEST_TYPE, ROOM, PHYSICIAN, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, TEST_TYPE, OTHER_ROOM, PHYSICIAN, at(DAY, 10, 0), AppointmentStatus.BOOKED);
        save("APT-0003", NEED_3, OTHER_TEST_TYPE, ROOM, PHYSICIAN, at(DAY, 11, 0), AppointmentStatus.BOOKED);
        save("APT-0004", "NEED-0004", OTHER_TEST_TYPE, OTHER_ROOM, PHYSICIAN, at(DAY, 12, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001"),
                idsOf(service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, DAY, TEST_TYPE, ROOM)));
    }

    @Test
    @DisplayName("TC-C5P3-28 blank filters mean no filter")
    void findInPeriodBlankFiltersMeanNoFilter() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        save("APT-0001", NEED_1, TEST_TYPE, ROOM, PHYSICIAN, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, OTHER_TEST_TYPE, OTHER_ROOM, PHYSICIAN, at(DAY, 10, 0), AppointmentStatus.BOOKED);
        assertEquals(2, service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, DAY, "  ", "").size());
    }

    @Test
    @DisplayName("TC-C5P3-29 a period longer than 31 days is allowed")
    void findInPeriodAllowsLongPeriod() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        save("APT-0001", NEED_1, at(DAY.plusDays(30), 9, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001"), idsOf(service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, DAY.plusDays(60), null, null)));
    }

    @Test
    @DisplayName("TC-C5P3-30 a missing start or end date is rejected with the message of the period")
    void findInPeriodRejectsMissingDate() {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        assertValidation(() -> service.findAppointmentsInPeriod(OTHER_PHYSICIAN, null, DAY, null, null), PERIOD_REQUIRED);
        assertValidation(() -> service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY, null, null, null), PERIOD_REQUIRED);
    }

    @Test
    @DisplayName("TC-C5P3-31 an end date before the start date is rejected")
    void findInPeriodRejectsReversedDates() {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_REPORTS");
        assertValidation(() -> service.findAppointmentsInPeriod(OTHER_PHYSICIAN, DAY.plusDays(2), DAY, null, null),
                END_BEFORE_START);
    }

    @Test
    @DisplayName("TC-C5P3-32 the permission is checked before the dates")
    void findInPeriodChecksPermissionBeforeDates() {
        roles.grantOnly("admin", "USE_PATIENT_PORTAL");
        assertDenied("admin", () -> service.findAppointmentsInPeriod("admin", null, null, null, null));
    }

    // ---- countAppointmentsByStatus (UC21) ----

    @Test
    @DisplayName("TC-C5P3-33 a user without GENERATE_STATISTICS is denied and the attempt is registered")
    void countDeniesWithoutGenerateStatistics() {
        roles.grantOnly("admin", "USE_PATIENT_PORTAL");
        assertDenied("admin", () -> service.countAppointmentsByStatus("admin", DAY, DAY));
    }

    @Test
    @DisplayName("TC-C5P3-34 the count has every status, with 0 when there is none")
    void countReturnsEveryStatusWithZero() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_STATISTICS");
        Map<AppointmentStatus, Integer> counts = service.countAppointmentsByStatus(OTHER_PHYSICIAN, DAY, DAY);
        assertEquals(AppointmentStatus.values().length, counts.size());
        for (AppointmentStatus status : AppointmentStatus.values()) {
            assertEquals(0, counts.get(status));
        }
    }

    @Test
    @DisplayName("TC-C5P3-35 the count uses the start date, with both end days included")
    void countCountsByStartDateBothIncluded() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_STATISTICS");
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, at(DAY.plusDays(2), 23, 30), AppointmentStatus.BOOKED);
        save("APT-0003", "NEED-0003", at(DAY.plusDays(1), 10, 0), AppointmentStatus.CANCELLED);
        save("APT-0004", "NEED-0004", at(DAY, 11, 0), AppointmentStatus.EXECUTED);
        save("APT-0005", "NEED-0005", at(DAY.minusDays(1), 9, 0), AppointmentStatus.CANCELLED);
        save("APT-0006", "NEED-0006", at(DAY.plusDays(3), 9, 0), AppointmentStatus.EXECUTED);
        Map<AppointmentStatus, Integer> counts = service.countAppointmentsByStatus(OTHER_PHYSICIAN, DAY, DAY.plusDays(2));
        assertEquals(2, counts.get(AppointmentStatus.BOOKED));
        assertEquals(1, counts.get(AppointmentStatus.CANCELLED));
        assertEquals(1, counts.get(AppointmentStatus.EXECUTED));
    }

    @Test
    @DisplayName("TC-C5P3-45 the permission of the count is checked before the period")
    void countChecksPermissionBeforePeriod() {
        roles.grantOnly("admin", "USE_PATIENT_PORTAL");
        assertDenied("admin", () -> service.countAppointmentsByStatus("admin", null, null));
    }

    @Test
    @DisplayName("TC-C5P3-46 a missing end date is rejected for the count")
    void countRejectsMissingEndDate() {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_STATISTICS");
        assertValidation(() -> service.countAppointmentsByStatus(OTHER_PHYSICIAN, DAY, null), PERIOD_REQUIRED);
    }

    @Test
    @DisplayName("TC-C5P3-36 a reversed or missing period is rejected")
    void countRejectsBadPeriod() {
        roles.grantOnly(OTHER_PHYSICIAN, "GENERATE_STATISTICS");
        assertValidation(() -> service.countAppointmentsByStatus(OTHER_PHYSICIAN, DAY.plusDays(2), DAY), END_BEFORE_START);
        assertValidation(() -> service.countAppointmentsByStatus(OTHER_PHYSICIAN, null, DAY), PERIOD_REQUIRED);
    }

    // ---- findAppointmentsStartingBetween (UC02, internal reader of C8) ----

    @Test
    @DisplayName("TC-C5P3-37 only BOOKED and RESCHEDULED appointments are returned, in start order, with no audit")
    void startingBetweenReturnsOnlyBookedAndRescheduled() {
        save("APT-0001", NEED_1, at(DAY, 8, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, at(DAY, 8, 30), AppointmentStatus.RESCHEDULED);
        save("APT-0003", NEED_3, at(DAY, 8, 45), AppointmentStatus.EXECUTED);
        save("APT-0004", "NEED-0004", at(DAY, 8, 10), AppointmentStatus.CANCELLED);
        assertEquals(List.of("APT-0001", "APT-0002"),
                idsOf(service.findAppointmentsStartingBetween(at(DAY, 8, 0), at(DAY, 9, 0))));
        assertTrue(audit.entries().isEmpty());
    }

    @Test
    @DisplayName("TC-C5P3-38 the lower bound is included and the upper bound is excluded")
    void startingBetweenIncludesFromExcludesTo() {
        save("APT-0001", NEED_1, at(DAY, 8, 0), AppointmentStatus.BOOKED);
        save("APT-0002", NEED_2, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        assertEquals(List.of("APT-0001"), idsOf(service.findAppointmentsStartingBetween(at(DAY, 8, 0), at(DAY, 9, 0))));
    }

    @Test
    @DisplayName("TC-C5P3-39 a null bound gives an empty list")
    void startingBetweenNullBoundsGiveEmpty() {
        save("APT-0001", NEED_1, at(DAY, 8, 0), AppointmentStatus.BOOKED);
        assertTrue(service.findAppointmentsStartingBetween(null, at(DAY, 9, 0)).isEmpty());
        assertTrue(service.findAppointmentsStartingBetween(at(DAY, 8, 0), null).isEmpty());
    }

    // ---- getFreeSlots with ORDER_PROCEDURES (UC08) ----

    @Test
    @DisplayName("TC-C5P3-40 ORDER_PROCEDURES alone gives the free slots of the test type")
    void freeSlotsAllowOrderProcedures() throws Exception {
        roles.grantOnly(OTHER_PHYSICIAN, "ORDER_PROCEDURES");
        assertFalse(service.getFreeSlots(OTHER_PHYSICIAN, TEST_TYPE, FakeSystemParameterService.TUESDAY,
                FakeSystemParameterService.TUESDAY).isEmpty());
        assertTrue(audit.entries().isEmpty());
    }

    @Test
    @DisplayName("TC-C5P3-41 a user with neither ORDER_PROCEDURES nor MANAGE_APPOINTMENTS is denied for the slots")
    void freeSlotsDeniesWithoutOrderOrManager() {
        assertDenied(UNKNOWN, () -> service.getFreeSlots(UNKNOWN, TEST_TYPE, FakeSystemParameterService.TUESDAY,
                FakeSystemParameterService.TUESDAY));
    }

    // ---- successful reads ----

    @Test
    @DisplayName("TC-C5P3-44 a successful call of each read registers nothing in the audit")
    void successfulReadsRegisterNothing() throws Exception {
        save("APT-0001", NEED_1, at(DAY, 9, 0), AppointmentStatus.BOOKED);
        roles.grantOnly(PHYSICIAN, "ORDER_PROCEDURES");
        service.findActiveAppointmentByNeed(PHYSICIAN, NEED_1);
        roles.grantOnly(PHYSICIAN, "CONSULT_OWN_METRICS");
        service.findAppointmentsByNeedIds(PHYSICIAN, List.of(NEED_1));
        roles.grantOnly(PHYSICIAN, "GENERATE_REPORTS");
        service.findAppointmentsInPeriod(PHYSICIAN, DAY, DAY, null, null);
        roles.grantOnly(PHYSICIAN, "GENERATE_STATISTICS");
        service.countAppointmentsByStatus(PHYSICIAN, DAY, DAY);
        assertTrue(audit.entries().isEmpty());
    }
}
