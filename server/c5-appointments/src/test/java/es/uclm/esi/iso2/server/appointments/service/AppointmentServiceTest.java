package es.uclm.esi.iso2.server.appointments.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.PatientCancellation;
import es.uclm.esi.iso2.common.appointments.domain.PendingNeedView;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.appointments.domain.WaitlistEntry;
import es.uclm.esi.iso2.common.appointments.domain.WaitlistStatus;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.appointments.persistence.InMemoryWaitlistRepository;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.AppointmentFields;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.AppointmentRepositoryFake;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakeClinicalOrderService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakeClinicalOrderService.PendingRelease;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakePatientService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakeRoleManagementService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.FakeSystemParameterService;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.OrderWithoutPriority;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.RecordingAuditRecorder;
import es.uclm.esi.iso2.server.appointments.service.TestDoubles.RecordingAuditRecorder.AuditEntry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link AppointmentService} (UC13 server, C5 1.0.0, #131). Each test names the case of the test design
 * (`doc/testing/test-cases/UC13-server-test-design.md`, TC13S-xx) that it checks. The service uses an empty in-memory
 * repository, the test doubles of C1, C2, C3 and C4, and a fixed clock at 24/11/2026 08:00, a Tuesday, so the schedule
 * of Room 1 (Tuesdays from 09:00 to 11:00) is not in the past. The cases about the past use a second service on the
 * same doubles and repository with the clock at 24/11/2026 10:00 ({@link #serviceAtTen()}).
 */
@DisplayName("AppointmentService")
class AppointmentServiceTest {
    private static final String STAFF = "lmartin";
    private static final String ADMIN = "admin";
    private static final String PHYSICIAN = "mgarcia";
    private static final String INACTIVE_USER = "pnavarro";
    private static final String UNKNOWN = "nobody";

    private static final String ACCESSED = "APPOINTMENT_ACCESSED";
    private static final String BOOKED = "APPOINTMENT_BOOKED";
    private static final String RESCHEDULED = "APPOINTMENT_RESCHEDULED";
    private static final String CANCELLED = "APPOINTMENT_CANCELLED";
    private static final String DENIED = "APPOINTMENT_ACCESS_DENIED";
    private static final String APPOINTMENTS = "appointments";

    private static final String PATIENT = "P-0001";
    private static final String TEST_TYPE = "TT-01";
    private static final String ROOM = "Room 1";
    private static final String NEEDED = "NEED-0001";
    private static final String ORDER = "ORD-0001";

    private static final LocalDate TUESDAY = LocalDate.of(2026, 11, 24);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-24T08:00:00Z"), ZoneOffset.UTC);

    private FakeRoleManagementService roles;
    private RecordingAuditRecorder audit;
    private FakePatientService patients;
    private FakeSystemParameterService parameters;
    private FakeClinicalOrderService orders;
    private AppointmentRepositoryFake appointments;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        roles = new FakeRoleManagementService();
        audit = new RecordingAuditRecorder();
        patients = new FakePatientService();
        parameters = new FakeSystemParameterService();
        orders = new FakeClinicalOrderService();
        appointments = new AppointmentRepositoryFake();
        service = new AppointmentService(appointments, orders, patients, parameters, roles, audit, CLOCK);
        orders.addOrder(new DiagnosticOrder(ORDER, PATIENT, TEST_TYPE, PHYSICIAN, "Chest pain", "Rule out pneumonia",
                LocalDate.of(2026, 11, 23), "URGENT"));
        orders.addNeed(new SchedulingNeed(NEEDED, ORDER, LocalDate.of(2026, 11, 23), SchedulingNeedStatus.PENDING));
    }

    private static TimeSlot slot(int hour, int minute) {
        LocalDateTime start = LocalDateTime.of(TUESDAY, LocalTime.of(hour, minute));
        return new TimeSlot(ROOM, start, start.plusMinutes(15));
    }

    private static TimeSlot slotOf(String room, int hour, int minute) {
        LocalDateTime start = LocalDateTime.of(TUESDAY, LocalTime.of(hour, minute));
        return new TimeSlot(room, start, start.plusMinutes(15));
    }

    private List<String> errorsOf(Executable call) {
        return assertThrows(ValidationException.class, call).getErrors();
    }

    private void assertDenied(String requester, Executable call, String resource) {
        AccessDeniedException denied = assertThrows(AccessDeniedException.class, call);
        assertEquals(requester, denied.getRequester());
        assertEquals(List.of(new AuditEntry(requester, DENIED, resource)), audit.entries());
    }

    private Appointment bookFirst() throws AccessDeniedException, ValidationException {
        return service.bookAppointment(STAFF, NEEDED, slot(9, 0));
    }

    /** A service on the same doubles and repository whose clock is 24/11/2026 10:00, in the middle of the schedule. */
    private AppointmentService serviceAtTen() {
        Clock ten = Clock.fixed(Instant.parse("2026-11-24T10:00:00Z"), ZoneOffset.UTC);
        return new AppointmentService(appointments, orders, patients, parameters, roles, audit, ten);
    }

    /** Adds a pending need {@code NEED-0002} of a diagnostic order {@code ORD-0002} of mgarcia. */
    private void addSecondNeed(String patientId, String testTypeId) {
        orders.addOrder(new DiagnosticOrder("ORD-0002", patientId, testTypeId, PHYSICIAN, "Control", "Control",
                LocalDate.of(2026, 11, 23), "ROUTINE"));
        orders.addNeed(new SchedulingNeed("NEED-0002", "ORD-0002", LocalDate.of(2026, 11, 23),
                SchedulingNeedStatus.PENDING));
    }

    private static List<LocalDateTime> startsOf(List<TimeSlot> slots) {
        return slots.stream().map(TimeSlot::getStart).toList();
    }

    private static LocalDateTime at(LocalDate day, int hour, int minute) {
        return LocalDateTime.of(day, LocalTime.of(hour, minute));
    }

    @Nested
    @DisplayName("1. Permission")
    class Permission {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = { ADMIN, PHYSICIAN, INACTIVE_USER, UNKNOWN })
        @DisplayName("TC13S-01 a user without MANAGE_APPOINTMENTS is denied in every operation")
        void userWithoutPermissionIsDenied(String requester) {
            List<Executable> operations = List.of(
                    () -> service.getPendingSchedulingNeeds(requester),
                    () -> service.getFreeSlots(requester, TEST_TYPE, TUESDAY, TUESDAY),
                    () -> service.bookAppointment(requester, NEEDED, slot(9, 0)),
                    () -> service.rescheduleAppointment(requester, "APT-0001", slot(10, 0)),
                    () -> service.cancelAppointment(requester, "APT-0001"),
                    () -> service.getAppointments(requester),
                    () -> service.getAppointmentsOfPatient(requester, PATIENT));
            for (Executable operation : operations) {
                audit.clear();
                assertDenied(requester, operation, APPOINTMENTS);
            }
            assertTrue(appointments.findAll().isEmpty());
        }

        @Test
        @DisplayName("TC13S-02 a denied attempt reaches neither C2, C3 nor C4")
        void deniedAttemptDoesNotReachOtherComponents() {
            assertDenied(ADMIN, () -> service.bookAppointment(ADMIN, NEEDED, slot(9, 0)), APPOINTMENTS);
            assertAll(
                    () -> assertEquals(0, parameters.calls()),
                    () -> assertEquals(0, patients.getPatientCalls()),
                    () -> assertEquals(0, orders.pendingCalls()),
                    () -> assertTrue(appointments.findAll().isEmpty()));
        }
    }

    @Nested
    @DisplayName("2. The free slots of D40")
    class FreeSlots {

        @Test
        @DisplayName("TC13S-95 31 inclusive days include slots on the final Tuesday")
        void accepts31Days() throws AccessDeniedException, ValidationException {
            // Arrange
            LocalDate first = TUESDAY.plusDays(5);
            LocalDate last = first.plusDays(30);

            // Act
            List<TimeSlot> slots = service.getFreeSlots(STAFF, TEST_TYPE, first, last);

            // Assert
            assertEquals(40, slots.size());
            assertEquals(at(last, 11, 0), slots.getLast().getEnd());
        }

        @Test
        @DisplayName("TC13S-96 32 inclusive days are rejected")
        void rejects32Days() {
            // Arrange
            LocalDate last = TUESDAY.plusDays(31);

            // Act
            List<String> errors = errorsOf(() -> service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, last));

            // Assert
            assertEquals(List.of("The range cannot be longer than 31 days"), errors);
        }

        @Test
        @DisplayName("TC13S-97 an active test type with zero duration is rejected")
        void zeroDuration() {
            // Arrange
            parameters.addTestType(new TestType("TT-ZERO", "Zero duration", "X-ray", ROOM, 0, null, false,
                    false, null, "ROUTINE", false, true));
            LocalDate wednesday = TUESDAY.plusDays(1);

            // Act
            List<String> errors = errorsOf(() -> service.getFreeSlots(STAFF, "TT-ZERO", wednesday, wednesday));

            // Assert
            assertEquals(List.of("The test type TT-ZERO has no duration"), errors);
        }


        @Test
        @DisplayName("TC13S-03 the slots of the schedule of the room, one every duration")
        void slotsOfTheSchedule() throws AccessDeniedException, ValidationException {
            List<TimeSlot> free = service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY);
            assertAll(
                    () -> assertEquals(8, free.size()),
                    () -> assertEquals(LocalDateTime.of(TUESDAY, LocalTime.of(9, 0)),
                            free.get(0).getStart()),
                    () -> assertEquals(LocalDateTime.of(TUESDAY, LocalTime.of(9, 15)),
                            free.get(1).getStart()),
                    () -> assertEquals(LocalDateTime.of(TUESDAY, LocalTime.of(11, 0)),
                            free.get(7).getEnd()),
                    () -> assertEquals(ROOM, free.get(0).getRoom()));
        }

        @Test
        @DisplayName("TC13S-04 a day without schedule has no slots")
        void dayWithoutSchedule() throws AccessDeniedException, ValidationException {
            assertTrue(service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY.plusDays(1), TUESDAY.plusDays(1)).isEmpty());
        }

        @Test
        @DisplayName("TC13S-05 a booked slot is not offered and a cancelled one is")
        void bookedAndCancelledSlots() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            assertAll(
                    () -> assertTrue(service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY).stream()
                            .noneMatch(free -> free.getStart().equals(booked.getStart()))),
                    () -> assertEquals(7, service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY).size()));
            service.cancelAppointment(STAFF, booked.getAppointmentId());
            assertEquals(8, service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY).size());
        }

        @Test
        @DisplayName("TC13S-06 a range that ends before it starts is rejected")
        void wrongRange() {
            assertEquals(List.of("The last date cannot be before the first one"),
                    errorsOf(() -> service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY.minusDays(1))));
        }

        @ParameterizedTest
        @NullSource
        @DisplayName("TC13S-07 a missing range is rejected")
        void missingRange(LocalDate date) {
            assertEquals(List.of("The date range is required"),
                    errorsOf(() -> service.getFreeSlots(STAFF, TEST_TYPE, date, TUESDAY)));
        }

        @Test
        @DisplayName("TC13S-08 an inactive test type has no slots")
        void inactiveTestType() {
            assertEquals(List.of("The test type TT-03 is not active"),
                    errorsOf(() -> service.getFreeSlots(STAFF, "TT-03", TUESDAY, TUESDAY)));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = { "   " })
        @DisplayName("TC13S-33 a blank test type is rejected")
        void blankTestType(String testTypeId) {
            assertEquals(List.of("The test type is required"),
                    errorsOf(() -> service.getFreeSlots(STAFF, testTypeId, TUESDAY, TUESDAY)));
        }

        @Test
        @DisplayName("TC13S-34 an unknown test type is rejected with the message of C2")
        void unknownTestType() {
            assertEquals(List.of("There is no test type with the id TT-99"),
                    errorsOf(() -> service.getFreeSlots(STAFF, "TT-99", TUESDAY, TUESDAY)));
        }

        @Test
        @DisplayName("TC13S-35 a missing last date is rejected")
        void missingLastDate() {
            assertEquals(List.of("The date range is required"),
                    errorsOf(() -> service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, null)));
        }

        @Test
        @DisplayName("TC13S-36 the slots of a second test type use its room and its duration")
        void slotsOfSecondTestType() throws AccessDeniedException, ValidationException {
            List<TimeSlot> free = service.getFreeSlots(STAFF, "TT-02", TUESDAY, TUESDAY);
            assertAll(
                    () -> assertEquals(8, free.size()),
                    () -> assertEquals(List.of(at(TUESDAY, 9, 0), at(TUESDAY, 9, 30), at(TUESDAY, 10, 0),
                            at(TUESDAY, 10, 30), at(TUESDAY, 11, 0), at(TUESDAY, 11, 30), at(TUESDAY, 12, 0),
                            at(TUESDAY, 12, 30)), startsOf(free)),
                    () -> assertEquals(at(TUESDAY, 13, 0), free.get(7).getEnd()),
                    () -> assertTrue(free.stream().allMatch(slot -> "Room 2".equals(slot.getRoom()))));
        }

        @Test
        @DisplayName("TC13S-37 a room whose only schedule is inactive has no slots")
        void inactiveSchedule() throws AccessDeniedException, ValidationException {
            assertTrue(service.getFreeSlots(STAFF, "TT-04", TUESDAY, TUESDAY).isEmpty());
        }

        @Test
        @DisplayName("TC13S-38 a two-day range gives the slots of the day with schedule")
        void twoDayRange() throws AccessDeniedException, ValidationException {
            List<TimeSlot> free = service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY.plusDays(1));
            assertAll(
                    () -> assertEquals(8, free.size()),
                    () -> assertTrue(free.stream().allMatch(slot -> TUESDAY.equals(slot.getStart().toLocalDate()))));
        }

        @Test
        @DisplayName("TC13S-39 a range of two Tuesdays gives the slots of both, in chronological order")
        void twoTuesdays() throws AccessDeniedException, ValidationException {
            LocalDate nextTuesday = TUESDAY.plusWeeks(1);
            List<TimeSlot> free = service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, nextTuesday);
            assertAll(
                    () -> assertEquals(16, free.size()),
                    () -> assertEquals(at(TUESDAY, 10, 45), free.get(7).getStart()),
                    () -> assertEquals(at(nextTuesday, 9, 0), free.get(8).getStart()),
                    () -> assertEquals(at(nextTuesday, 11, 0), free.get(15).getEnd()));
        }

        @Test
        @DisplayName("TC13S-40 the slot of a rescheduled appointment is not offered and its old slot is")
        void rescheduledSlotIsOccupied() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            service.rescheduleAppointment(STAFF, booked.getAppointmentId(), slot(10, 0));
            List<LocalDateTime> starts = startsOf(service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY));
            assertAll(
                    () -> assertEquals(7, starts.size()),
                    () -> assertTrue(starts.contains(at(TUESDAY, 9, 0))),
                    () -> assertTrue(!starts.contains(at(TUESDAY, 10, 0))));
        }

        @Test
        @DisplayName("TC13S-41 the slots of the past are not offered and the one starting now is")
        void slotsOfThePastAreSkipped() throws AccessDeniedException, ValidationException {
            List<TimeSlot> free = serviceAtTen().getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY);
            assertEquals(List.of(at(TUESDAY, 10, 0), at(TUESDAY, 10, 15), at(TUESDAY, 10, 30), at(TUESDAY, 10, 45)),
                    startsOf(free));
        }
    }

    @Nested
    @DisplayName("3. Booking")
    class Booking {

        @Test
        @DisplayName("TC13S-90 a failed save leaves the need pending")
        void bookingSaveFails() {
            // Arrange
            appointments.rejectSaves();

            // Act
            assertThrows(IllegalStateException.class, AppointmentServiceTest.this::bookFirst);

            // Assert
            assertTrue(appointments.findAll().isEmpty());
            assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus());
        }


        @Test
        @DisplayName("TC13S-09 the booking keeps the need, the patient and the physician of the order")
        void validBooking() throws AccessDeniedException, ValidationException {
            Appointment created = service.bookAppointment(STAFF, NEEDED, slot(9, 0));
            assertAll(
                    () -> assertEquals("APT-0001", created.getAppointmentId()),
                    () -> assertEquals(NEEDED, created.getNeedId()),
                    () -> assertEquals(PATIENT, created.getPatientId()),
                    () -> assertEquals(TEST_TYPE, created.getTestTypeId()),
                    () -> assertEquals(ROOM, created.getRoom()),
                    () -> assertEquals(PHYSICIAN, created.getPhysician()),
                    () -> assertEquals(slot(9, 0).getStart(), created.getStart()),
                    () -> assertEquals(AppointmentStatus.BOOKED, created.getStatus()),
                    () -> assertSame(created, appointments.findById("APT-0001")));
        }

        @Test
        @DisplayName("TC13S-10 booking marks the need as booked in C4 and is audited")
        void needIsBookedInC4() throws AccessDeniedException, ValidationException {
            bookFirst();
            assertAll(
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(List.of(new AuditEntry(STAFF, BOOKED, "APPOINTMENT:APT-0001")),
                            audit.entries()));
        }

        @Test
        @DisplayName("TC13S-11 a second booking takes the next id")
        void secondBooking() throws AccessDeniedException, ValidationException {
            bookFirst();
            orders.addOrder(new DiagnosticOrder("ORD-0002", "P-0002", TEST_TYPE, PHYSICIAN, "Control", "Control",
                    LocalDate.of(2026, 11, 23), "ROUTINE"));
            orders.addNeed(new SchedulingNeed("NEED-0002", "ORD-0002", LocalDate.of(2026, 11, 23),
                    SchedulingNeedStatus.PENDING));
            assertEquals("APT-0002", service.bookAppointment(STAFF, "NEED-0002", slot(9, 15)).getAppointmentId());
        }

        @Test
        @DisplayName("TC13S-12 a need that is not pending is rejected")
        void needNotPending() {
            assertEquals(List.of("The scheduling need NEED-9999 is not pending"),
                    errorsOf(() -> service.bookAppointment(STAFF, "NEED-9999", slot(9, 0))));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = { "   " })
        @DisplayName("TC13S-13 a blank need is rejected")
        void blankNeed(String needId) {
            assertEquals(List.of("The scheduling need is required"),
                    errorsOf(() -> service.bookAppointment(STAFF, needId, slot(9, 0))));
        }

        @ParameterizedTest
        @NullSource
        @DisplayName("TC13S-14 a missing slot is rejected")
        void missingSlot(TimeSlot slot) {
            assertEquals(List.of("The slot is required"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slot)));
        }

        @Test
        @DisplayName("TC13S-15 a slot of another room is rejected")
        void slotOfAnotherRoom() {
            assertEquals(List.of("The room Room 2 is not the room of the test type TT-01"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slotOf("Room 2", 9, 0))));
        }

        @Test
        @DisplayName("TC13S-16 a slot outside the schedule, on the grid, is rejected")
        void slotOutsideSchedule() {
            List<String> errors = errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slot(12, 0)));
            assertEquals(List.of("The slot 24/11/2026 12:00 is not inside the schedule of the room Room 1"), errors);
        }

        @Test
        @DisplayName("TC13S-17 a slot in the past, inside the schedule and free, is rejected")
        void slotInThePast() {
            AppointmentService atTen = serviceAtTen();
            assertEquals(List.of("The slot 24/11/2026 09:00 is in the past"),
                    errorsOf(() -> atTen.bookAppointment(STAFF, NEEDED, slot(9, 0))));
        }

        @Test
        @DisplayName("TC13S-18 a slot already taken is rejected")
        void slotTaken() throws AccessDeniedException, ValidationException {
            bookFirst();
            orders.addOrder(new DiagnosticOrder("ORD-0002", "P-0002", TEST_TYPE, PHYSICIAN, "Control", "Control",
                    LocalDate.of(2026, 11, 23), "ROUTINE"));
            orders.addNeed(new SchedulingNeed("NEED-0002", "ORD-0002", LocalDate.of(2026, 11, 23),
                    SchedulingNeedStatus.PENDING));
            assertEquals(List.of("The slot 24/11/2026 09:00 is not free"),
                    errorsOf(() -> service.bookAppointment(STAFF, "NEED-0002", slot(9, 0))));
        }

        @Test
        @DisplayName("TC13S-19 an inactive patient is rejected")
        void inactivePatient() throws AccessDeniedException, ValidationException {
            orders.addOrder(new DiagnosticOrder("ORD-0002", "P-0004", TEST_TYPE, PHYSICIAN, "Control", "Control",
                    LocalDate.of(2026, 11, 23), "ROUTINE"));
            orders.addNeed(new SchedulingNeed("NEED-0002", "ORD-0002", LocalDate.of(2026, 11, 23),
                    SchedulingNeedStatus.PENDING));
            assertEquals(List.of("The patient P-0004 is not active"),
                    errorsOf(() -> service.bookAppointment(STAFF, "NEED-0002", slot(9, 0))));
        }

        @Test
        @DisplayName("TC13S-20 a rejected booking saves nothing and leaves the need pending")
        void rejectedBookingSavesNothing() {
            errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slotOf("Room 2", 9, 0)));
            assertAll(
                    () -> assertTrue(appointments.findAll().isEmpty()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC13S-42 a slot that starts now is not in the past and is booked")
        void slotStartingNow() throws AccessDeniedException, ValidationException {
            Appointment created = serviceAtTen().bookAppointment(STAFF, NEEDED, slot(10, 0));
            assertAll(
                    () -> assertEquals("APT-0001", created.getAppointmentId()),
                    () -> assertEquals(at(TUESDAY, 10, 0), created.getStart()),
                    () -> assertEquals(AppointmentStatus.BOOKED, created.getStatus()));
        }

        @Test
        @DisplayName("TC13S-43 the last slot before now is in the past")
        void lastSlotBeforeNow() {
            AppointmentService atTen = serviceAtTen();
            assertEquals(List.of("The slot 24/11/2026 09:45 is in the past"),
                    errorsOf(() -> atTen.bookAppointment(STAFF, NEEDED, slot(9, 45))));
        }

        @Test
        @DisplayName("TC13S-44 the last slot of the schedule, ending when the schedule ends, is booked")
        void lastSlotOfTheSchedule() throws AccessDeniedException, ValidationException {
            Appointment created = service.bookAppointment(STAFF, NEEDED, slot(10, 45));
            assertAll(
                    () -> assertEquals(at(TUESDAY, 10, 45), created.getStart()),
                    () -> assertEquals(at(TUESDAY, 11, 0), created.getEnd()));
        }

        @Test
        @DisplayName("TC13S-45 a slot that ends after the schedule is rejected")
        void slotEndingAfterTheSchedule() {
            assertEquals(List.of("The slot 24/11/2026 11:00 is not inside the schedule of the room Room 1"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slot(11, 0))));
        }

        @Test
        @DisplayName("TC13S-46 a slot on a day without schedule is rejected")
        void slotOnADayWithoutSchedule() {
            LocalDateTime wednesday = at(TUESDAY.plusDays(1), 9, 0);
            TimeSlot slot = new TimeSlot(ROOM, wednesday, wednesday.plusMinutes(15));
            assertEquals(List.of("The start of the slot must be on the grid of the schedule of the room Room 1",
                    "The slot 25/11/2026 09:00 is not inside the schedule of the room Room 1"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slot)));
        }

        @Test
        @DisplayName("TC13S-47 a slot of a room whose schedule is inactive is rejected")
        void slotOfAnInactiveSchedule() {
            addSecondNeed("P-0002", "TT-04");
            assertEquals(List.of("The start of the slot must be on the grid of the schedule of the room Room 4",
                    "The slot 24/11/2026 09:00 is not inside the schedule of the room Room 4"),
                    errorsOf(() -> service.bookAppointment(STAFF, "NEED-0002", slotOf("Room 4", 9, 0))));
        }

        @Test
        @DisplayName("TC13S-48 a slot that starts when another appointment ends is free")
        void adjacentAfter() throws AccessDeniedException, ValidationException {
            bookFirst();
            addSecondNeed("P-0002", TEST_TYPE);
            assertEquals(at(TUESDAY, 9, 15),
                    service.bookAppointment(STAFF, "NEED-0002", slot(9, 15)).getStart());
        }

        @Test
        @DisplayName("TC13S-49 a slot that overlaps part of another appointment is not free")
        void partialOverlap() {
            appointments.save(new Appointment("APT-0009", "NEED-0009", "P-0002", TEST_TYPE, ROOM, PHYSICIAN,
                    at(TUESDAY, 9, 10), at(TUESDAY, 9, 25), AppointmentStatus.BOOKED));
            assertEquals(List.of("The slot 24/11/2026 09:15 is not free"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slot(9, 15))));
        }

        @Test
        @DisplayName("TC13S-50 a slot that ends when another appointment starts is free")
        void adjacentBefore() throws AccessDeniedException, ValidationException {
            service.bookAppointment(STAFF, NEEDED, slot(9, 15));
            addSecondNeed("P-0002", TEST_TYPE);
            assertEquals(at(TUESDAY, 9, 0),
                    service.bookAppointment(STAFF, "NEED-0002", slot(9, 0)).getStart());
        }

        @Test
        @DisplayName("TC13S-51 a need whose test type is inactive is rejected and nothing is saved")
        void needOfAnInactiveTestType() {
            addSecondNeed("P-0002", "TT-03");
            assertEquals(List.of("The test type TT-03 is not active"),
                    errorsOf(() -> service.bookAppointment(STAFF, "NEED-0002", slotOf("Room 3", 9, 0))));
            assertAll(
                    () -> assertTrue(appointments.findAll().isEmpty()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need("NEED-0002").getStatus()));
        }

        @Test
        @DisplayName("TC13S-52 the id skips the ids that the repository already has")
        void idSkipsExistingIds() throws AccessDeniedException, ValidationException {
            appointments.save(new Appointment("APT-0001", "NEED-0009", "P-0002", "TT-02", "Room 2", PHYSICIAN,
                    at(TUESDAY, 9, 0), at(TUESDAY, 9, 30), AppointmentStatus.BOOKED));
            assertEquals("APT-0002", bookFirst().getAppointmentId());
        }
    }

    @Nested
    @DisplayName("4. Rescheduling")
    class Rescheduling {

        @Test
        @DisplayName("TC13S-21 moving an appointment keeps its id and frees the old slot")
        void reschedule() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            Appointment moved = service.rescheduleAppointment(STAFF, booked.getAppointmentId(), slot(10, 0));
            assertAll(
                    () -> assertEquals("APT-0001", moved.getAppointmentId()),
                    () -> assertEquals(NEEDED, moved.getNeedId()),
                    () -> assertEquals(AppointmentStatus.RESCHEDULED, moved.getStatus()),
                    () -> assertEquals(slot(10, 0).getStart(), moved.getStart()),
                    () -> assertEquals(List.of(new AuditEntry(STAFF, BOOKED, "APPOINTMENT:APT-0001"),
                            new AuditEntry(STAFF, RESCHEDULED, "APPOINTMENT:APT-0001")), audit.entries()),
                    () -> assertEquals(7, service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY).size()));
        }

        @Test
        @DisplayName("TC13S-22 a cancelled appointment cannot be moved")
        void cancelledIsNotMovable() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            service.cancelAppointment(STAFF, booked.getAppointmentId());
            assertEquals(List.of("The appointment APT-0001 is cancelled"),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-0001", slot(10, 0))));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = { "   " })
        @DisplayName("TC13S-23 a blank appointment is rejected")
        void blankAppointment(String appointmentId) {
            assertEquals(List.of("The appointment is required"),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, appointmentId, slot(10, 0))));
        }

        @Test
        @DisplayName("TC13S-23b an unknown appointment is rejected")
        void unknownAppointment() {
            assertEquals(List.of("There is no appointment with the id APT-9999"),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-9999", slot(10, 0))));
        }

        @Test
        @DisplayName("TC13S-24 moving to a taken slot is rejected and the appointment keeps its slot")
        void rescheduleToTakenSlot() throws AccessDeniedException, ValidationException {
            bookFirst();
            orders.addOrder(new DiagnosticOrder("ORD-0002", "P-0002", TEST_TYPE, PHYSICIAN, "Control", "Control",
                    LocalDate.of(2026, 11, 23), "ROUTINE"));
            orders.addNeed(new SchedulingNeed("NEED-0002", "ORD-0002", LocalDate.of(2026, 11, 23),
                    SchedulingNeedStatus.PENDING));
            service.bookAppointment(STAFF, "NEED-0002", slot(10, 0));
            assertEquals(List.of("The slot 24/11/2026 10:00 is not free"),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-0001", slot(10, 0))));
            assertEquals(slot(9, 0).getStart(), appointments.findById("APT-0001").getStart());
        }

        @ParameterizedTest
        @NullSource
        @DisplayName("TC13S-53 a missing new slot is rejected")
        void missingNewSlot(TimeSlot newSlot) throws AccessDeniedException, ValidationException {
            bookFirst();
            assertEquals(List.of("The slot is required"),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-0001", newSlot)));
        }

        @Test
        @DisplayName("TC13S-54 moving to a slot of another room is rejected")
        void rescheduleToAnotherRoom() throws AccessDeniedException, ValidationException {
            bookFirst();
            assertEquals(List.of("The room Room 2 is not the room of the test type TT-01"),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-0001", slotOf("Room 2", 10, 0))));
            assertEquals(ROOM, appointments.findById("APT-0001").getRoom());
        }

        @Test
        @DisplayName("TC13S-55 moving to a slot of the past is rejected")
        void rescheduleToThePast() throws AccessDeniedException, ValidationException {
            AppointmentService atTen = serviceAtTen();
            atTen.bookAppointment(STAFF, NEEDED, slot(10, 30));
            assertEquals(List.of("The slot 24/11/2026 09:00 is in the past"),
                    errorsOf(() -> atTen.rescheduleAppointment(STAFF, "APT-0001", slot(9, 0))));
            assertEquals(at(TUESDAY, 10, 30), appointments.findById("APT-0001").getStart());
        }

        @Test
        @DisplayName("TC13S-56 moving outside the schedule is rejected")
        void rescheduleOutsideTheSchedule() throws AccessDeniedException, ValidationException {
            bookFirst();
            assertEquals(List.of("The slot 24/11/2026 11:00 is not inside the schedule of the room Room 1"),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-0001", slot(11, 0))));
            assertEquals(AppointmentStatus.BOOKED, appointments.findById("APT-0001").getStatus());
        }

        @Test
        @DisplayName("TC13S-57 moving an appointment onto its own slot is accepted")
        void rescheduleOntoItsOwnSlot() throws AccessDeniedException, ValidationException {
            bookFirst();
            Appointment moved = service.rescheduleAppointment(STAFF, "APT-0001", slot(9, 0));
            assertAll(
                    () -> assertEquals(at(TUESDAY, 9, 0), moved.getStart()),
                    () -> assertEquals(AppointmentStatus.RESCHEDULED, moved.getStatus()));
        }

        @Test
        @DisplayName("TC13S-58 after a reschedule the need is still booked in C4")
        void needStaysBookedAfterReschedule() throws AccessDeniedException, ValidationException {
            bookFirst();
            service.rescheduleAppointment(STAFF, "APT-0001", slot(10, 0));
            assertAll(
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()),
                    () -> assertTrue(service.getPendingSchedulingNeeds(STAFF).isEmpty()));
        }

        @Test
        @DisplayName("TC13S-59 a rescheduled appointment can be moved again")
        void rescheduleTwice() throws AccessDeniedException, ValidationException {
            bookFirst();
            service.rescheduleAppointment(STAFF, "APT-0001", slot(10, 0));
            Appointment again = service.rescheduleAppointment(STAFF, "APT-0001", slot(10, 30));
            assertAll(
                    () -> assertEquals("APT-0001", again.getAppointmentId()),
                    () -> assertEquals(at(TUESDAY, 10, 30), again.getStart()),
                    () -> assertEquals(AppointmentStatus.RESCHEDULED, again.getStatus()));
        }
    }

    @Nested
    @DisplayName("5. Cancelling")
    class Cancelling {

        @Test
        @DisplayName("TC13S-91 a failed save leaves the appointment and need booked")
        void cancelSaveFails() throws AccessDeniedException, ValidationException {
            // Arrange
            String id = bookFirst().getAppointmentId();
            appointments.rejectSaves();

            // Act
            assertThrows(IllegalStateException.class, () -> service.cancelAppointment(STAFF, id));

            // Assert
            assertEquals(AppointmentStatus.BOOKED, appointments.findById(id).getStatus());
            assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus());
        }

        @Test
        @DisplayName("TC13S-92 cancellation accepts multiple already-pending errors")
        void allPending() throws AccessDeniedException, ValidationException {
            // Arrange
            String id = bookFirst().getAppointmentId();
            orders.forceStatus(NEEDED, SchedulingNeedStatus.PENDING);
            orders.rejectPendingWith(new ValidationException(List.of(
                    "The scheduling need " + NEEDED + " is already pending", "The need is already pending")));

            // Act
            Appointment result = service.cancelAppointment(STAFF, id);

            // Assert
            assertEquals(AppointmentStatus.CANCELLED, result.getStatus());
            assertEquals(AppointmentStatus.CANCELLED, appointments.findById(id).getStatus());
        }

        @Test
        @DisplayName("TC13S-93 cancellation propagates an unrelated validation error after saving")
        void otherError() throws AccessDeniedException, ValidationException {
            // Arrange
            String id = bookFirst().getAppointmentId();
            ValidationException rejection = new ValidationException(List.of("The scheduling need is missing"));
            orders.rejectPendingWith(rejection);

            // Act
            ValidationException thrown = assertThrows(ValidationException.class,
                    () -> service.cancelAppointment(STAFF, id));

            // Assert
            assertSame(rejection, thrown);
            assertEquals(AppointmentStatus.CANCELLED, appointments.findById(id).getStatus());
        }

        @Test
        @DisplayName("TC13S-94 cancellation propagates mixed errors even when the first says already pending")
        void mixedErrors() throws AccessDeniedException, ValidationException {
            // Arrange
            String id = bookFirst().getAppointmentId();
            ValidationException rejection = new ValidationException(List.of(
                    "The need is already pending", "The need is already pending elsewhere"));
            orders.rejectPendingWith(rejection);

            // Act
            ValidationException thrown = assertThrows(ValidationException.class,
                    () -> service.cancelAppointment(STAFF, id));

            // Assert
            assertSame(rejection, thrown);
            assertEquals(AppointmentStatus.CANCELLED, appointments.findById(id).getStatus());
        }

        @Test
        @DisplayName("TC13S-98 cancellation does not ask C4 again when the need is already pending, whatever C4 says")
        void alreadyPendingNeedIsNotMarkedAgain() throws AccessDeniedException, ValidationException {
            // Arrange
            String id = bookFirst().getAppointmentId();
            orders.forceStatus(NEEDED, SchedulingNeedStatus.PENDING);
            orders.rejectPendingWith(new ValidationException(List.of("The need is broken")));

            // Act
            Appointment result = assertDoesNotThrow(() -> service.cancelAppointment(STAFF, id));

            // Assert
            assertEquals(AppointmentStatus.CANCELLED, result.getStatus());
            assertEquals(AppointmentStatus.CANCELLED, appointments.findById(id).getStatus());
        }

        @Test
        @DisplayName("TC13S-99 cancellation puts the need back to pending when C4 lists other pending needs")
        void cancelWithOtherPendingNeeds() throws AccessDeniedException, ValidationException {
            // Arrange
            String id = bookFirst().getAppointmentId();
            addSecondNeed("P-0002", TEST_TYPE);

            // Act
            Appointment result = service.cancelAppointment(STAFF, id);

            // Assert
            assertAll(
                    () -> assertEquals(AppointmentStatus.CANCELLED, result.getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need("NEED-0002").getStatus()));
        }

        @Test
        @DisplayName("TC13S-25 cancelling frees the slot, leaves the need pending and is audited")
        void cancel() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            audit.clear();
            Appointment cancelled = service.cancelAppointment(STAFF, booked.getAppointmentId());
            assertAll(
                    () -> assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(List.of(new AuditEntry(STAFF, CANCELLED, "APPOINTMENT:APT-0001")),
                            audit.entries()));
        }

        @Test
        @DisplayName("TC13S-26 an appointment cannot be cancelled twice")
        void cancelTwice() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            service.cancelAppointment(STAFF, booked.getAppointmentId());
            assertEquals(List.of("The appointment APT-0001 is already cancelled"),
                    errorsOf(() -> service.cancelAppointment(STAFF, "APT-0001")));
        }

        @Test
        @DisplayName("TC13S-27 cancelling when C4 answers that the need is already pending does not fail")
        void cancelAlreadyPendingNeed() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            orders.forceStatus(NEEDED, SchedulingNeedStatus.PENDING);
            audit.clear();
            Appointment cancelled = assertDoesNotThrow(
                    () -> service.cancelAppointment(STAFF, booked.getAppointmentId()));
            assertAll(
                    () -> assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(List.of(new AuditEntry(STAFF, CANCELLED, "APPOINTMENT:APT-0001")),
                            audit.entries()));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = { "   " })
        @DisplayName("TC13S-60 cancelling a blank appointment is rejected")
        void cancelBlankAppointment(String appointmentId) {
            assertEquals(List.of("The appointment is required"),
                    errorsOf(() -> service.cancelAppointment(STAFF, appointmentId)));
        }

        @Test
        @DisplayName("TC13S-61 cancelling an unknown appointment is rejected")
        void cancelUnknownAppointment() {
            assertEquals(List.of("There is no appointment with the id APT-9999"),
                    errorsOf(() -> service.cancelAppointment(STAFF, "APT-9999")));
        }

        @Test
        @DisplayName("TC13S-62 cancelling a rescheduled appointment leaves its need pending and frees its slot")
        void cancelRescheduled() throws AccessDeniedException, ValidationException {
            bookFirst();
            service.rescheduleAppointment(STAFF, "APT-0001", slot(10, 0));
            Appointment cancelled = service.cancelAppointment(STAFF, "APT-0001");
            assertAll(
                    () -> assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(8, service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY).size()));
        }
    }

    @Nested
    @DisplayName("6. Reads and views")
    class ReadsAndViews {

        @Test
        @DisplayName("TC13S-28 the reads are audited and return the appointments")
        void reads() throws AccessDeniedException, ValidationException {
            Appointment booked = bookFirst();
            audit.clear();
            List<Appointment> all = service.getAppointments(STAFF);
            List<Appointment> ofPatient = service.getAppointmentsOfPatient(STAFF, PATIENT);
            assertAll(
                    () -> assertEquals(List.of(booked), all),
                    () -> assertEquals(1, ofPatient.size()),
                    () -> assertSame(booked, ofPatient.get(0)),
                    () -> assertEquals(List.of(new AuditEntry(STAFF, ACCESSED, APPOINTMENTS),
                            new AuditEntry(STAFF, ACCESSED, "PATIENT:" + PATIENT)), audit.entries()));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = { "   " })
        @DisplayName("TC13S-29 a blank patient is rejected")
        void blankPatient(String patientId) {
            assertEquals(List.of("The patient is required"),
                    errorsOf(() -> service.getAppointmentsOfPatient(STAFF, patientId)));
        }

        @Test
        @DisplayName("TC13S-30 the pending needs come with their order, patient and test type")
        void pendingNeedViews() throws AccessDeniedException, ValidationException {
            List<PendingNeedView> views = service.getPendingSchedulingNeeds(STAFF);
            assertAll(
                    () -> assertEquals(1, views.size()),
                    () -> assertEquals(NEEDED, views.get(0).getNeedId()),
                    () -> assertEquals(ORDER, views.get(0).getOrderId()),
                    () -> assertEquals(PATIENT, views.get(0).getPatientId()),
                    () -> assertEquals("Lucía Ejemplo Prueba", views.get(0).getPatientName()),
                    () -> assertEquals(TEST_TYPE, views.get(0).getTestTypeId()),
                    () -> assertEquals("Chest X-ray", views.get(0).getTestTypeName()),
                    () -> assertEquals("URGENT", views.get(0).getPriorityId()),
                    () -> assertEquals(LocalDate.of(2026, 11, 23), views.get(0).getDueDate()));
        }

        @Test
        @DisplayName("TC13S-63 a need of an order without priority has an empty priority")
        void needOfAnOrderWithoutPriority() throws AccessDeniedException, ValidationException {
            orders.addOrder(new OrderWithoutPriority("ORD-0002", "P-0002", "TT-02", PHYSICIAN,
                    LocalDate.of(2026, 11, 23)));
            orders.addNeed(new SchedulingNeed("NEED-0002", "ORD-0002", LocalDate.of(2027, 5, 23),
                    SchedulingNeedStatus.PENDING));
            List<PendingNeedView> views = service.getPendingSchedulingNeeds(STAFF);
            assertAll(
                    () -> assertEquals(2, views.size()),
                    () -> assertEquals("NEED-0002", views.get(1).getNeedId()),
                    () -> assertEquals("Mario Demo Simulado", views.get(1).getPatientName()),
                    () -> assertEquals("Blood test", views.get(1).getTestTypeName()),
                    () -> assertEquals("", views.get(1).getPriorityId()),
                    () -> assertEquals(LocalDate.of(2027, 5, 23), views.get(1).getDueDate()));
        }

        @Test
        @DisplayName("TC13S-31 a booked need is not among the pending ones")
        void bookedNeedIsNotPending() throws AccessDeniedException, ValidationException {
            bookFirst();
            assertAll(
                    () -> assertTrue(service.getPendingSchedulingNeeds(STAFF).isEmpty()),
                    () -> assertNull(appointments.findById("APT-0002")));
        }

        @Test
        @DisplayName("TC13S-32 the appointments of a patient without appointments are empty")
        void patientWithoutAppointments() throws AccessDeniedException, ValidationException {
            assertTrue(service.getAppointmentsOfPatient(STAFF, "P-0002").isEmpty());
        }
    }

    @Nested
    @DisplayName("7. Access denied by C2 (#208)")
    class DeniedByC2 {

        @Test
        @DisplayName("TC13S-67 the AccessDeniedException of C2 reaches the caller of getFreeSlots")
        void freeSlotsWhenC2DeniesTheSchedules() {
            parameters.denySchedulesTo(STAFF);
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY));
            assertEquals(STAFF, denied.getRequester());
        }

        @Test
        @DisplayName("TC13S-68 the AccessDeniedException of C2 reaches the caller of bookAppointment")
        void bookingWhenC2DeniesTheSchedules() {
            parameters.denySchedulesTo(STAFF);
            AccessDeniedException denied = assertThrows(AccessDeniedException.class, () -> bookFirst());
            assertAll(
                    () -> assertEquals(STAFF, denied.getRequester()),
                    () -> assertTrue(appointments.findAll().isEmpty()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()));
        }

        @Test
        @DisplayName("TC13S-69 the AccessDeniedException of C2 reaches the caller of rescheduleAppointment")
        void rescheduleWhenC2DeniesTheSchedules() throws AccessDeniedException, ValidationException {
            bookFirst();
            parameters.denySchedulesTo(STAFF);
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> service.rescheduleAppointment(STAFF, "APT-0001", slot(10, 0)));
            Appointment kept = appointments.findById("APT-0001");
            assertAll(
                    () -> assertEquals(STAFF, denied.getRequester()),
                    () -> assertEquals(at(TUESDAY, 9, 0), kept.getStart()),
                    () -> assertEquals(AppointmentStatus.BOOKED, kept.getStatus()));
        }
        @Test
        @DisplayName("TC13S-70 a valid booking works when C2 denies a requester without permission")
        void bookingWithAC2ThatDeniesANullRequester() throws AccessDeniedException, ValidationException {
            parameters.denySchedulesTo((String) null);
            Appointment created = bookFirst();
            assertAll(
                    () -> assertEquals("APT-0001", created.getAppointmentId()),
                    () -> assertEquals(AppointmentStatus.BOOKED, created.getStatus()));
        }
    }

    @Nested
    @DisplayName("8. Seed data (#208)")
    class SeedData {

        private List<Appointment> seed() {
            return appointments.findAll().stream()
                    .sorted(Comparator.comparing(Appointment::getAppointmentId))
                    .toList();
        }

        private AppointmentService serviceAt(String instant) {
            Clock clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
            return new AppointmentService(appointments, orders, patients, parameters, roles, audit, clock);
        }

        @Test
        @DisplayName("TC13S-71 the seed is loaded in an empty system")
        void seedIsLoadedInAnEmptySystem() {
            service.loadSeedData();
            List<Appointment> loaded = seed();
            assertAll(
                    () -> assertEquals(List.of("APT-0001", "APT-0002", "APT-0003", "APT-0004"),
                            loaded.stream().map(Appointment::getAppointmentId).toList()),
                    () -> assertEquals(List.of("NEED-0001", "NEED-0002", "NEED-0003", "NEED-0000"),
                            loaded.stream().map(Appointment::getNeedId).toList()),
                    () -> assertEquals(List.of(AppointmentStatus.BOOKED, AppointmentStatus.CANCELLED,
                            AppointmentStatus.RESCHEDULED, AppointmentStatus.EXECUTED),
                            loaded.stream().map(Appointment::getStatus).toList()),
                    () -> assertEquals(PATIENT, loaded.get(3).getPatientId()),
                    () -> assertEquals(PHYSICIAN, loaded.get(3).getPhysician()),
                    () -> assertEquals(at(LocalDate.of(2026, 11, 18), 9, 0), loaded.get(3).getStart()),
                    () -> assertEquals(at(LocalDate.of(2026, 11, 18), 9, 20), loaded.get(3).getEnd()),
                    () -> assertTrue(loaded.stream().allMatch(appointment ->
                            "CT-HEAD".equals(appointment.getTestTypeId())
                                    && "Room CT-1".equals(appointment.getRoom()))));
        }

        @Test
        @DisplayName("TC13S-74 the seed is not loaded when there is an appointment")
        void seedIsNotLoadedWhenThereIsData() throws AccessDeniedException, ValidationException {
            bookFirst();
            service.loadSeedData();
            assertEquals(List.of("APT-0001"), seed().stream().map(Appointment::getAppointmentId).toList());
            assertEquals(NEEDED, appointments.findById("APT-0001").getNeedId());
        }

        @Test
        @DisplayName("TC13S-75 loading the seed twice loads it only once, without audit entries")
        void seedIsLoadedOnlyOnceAndNotAudited() {
            service.loadSeedData();
            service.loadSeedData();
            assertAll(
                    () -> assertEquals(4, appointments.findAll().size()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC13S-76 after the seed, the next appointment is APT-0005")
        void idsContinueAfterTheSeed() throws AccessDeniedException, ValidationException {
            service.loadSeedData();
            assertEquals("APT-0005", bookFirst().getAppointmentId());
        }

        @Test
        @DisplayName("TC13S-72 Monday startup seeds three appointments next Tuesday and one a week earlier")
        void seedOfAMondayIsOnTuesday() {
            serviceAt("2026-11-23T08:00:00Z").loadSeedData();
            assertEquals(List.of(TUESDAY, TUESDAY, TUESDAY, LocalDate.of(2026, 11, 17)),
                    seed().stream().map(appointment -> appointment.getStart().toLocalDate()).toList());
        }

        @Test
        @DisplayName("TC13S-73 Friday startup seeds three appointments next Monday and one a week earlier")
        void seedOfAFridayIsOnMonday() {
            serviceAt("2026-11-27T08:00:00Z").loadSeedData();
            LocalDate monday = LocalDate.of(2026, 11, 30);
            assertEquals(List.of(monday, monday, monday, LocalDate.of(2026, 11, 23)),
                    seed().stream().map(appointment -> appointment.getStart().toLocalDate()).toList());
        }

        @ParameterizedTest
        @CsvSource({"2026-11-23, 2026-11-24", "2026-11-26, 2026-11-27", "2026-11-27, 2026-11-30",
                "2026-11-28, 2026-11-30", "2026-11-29, 2026-11-30"})
        @DisplayName("TC13S-89 the next working day of Monday, Thursday, Friday, Saturday and Sunday")
        void nextWorkingDay(LocalDate day, LocalDate expected) {
            assertEquals(expected, AppointmentService.nextWorkingDay(day));
        }
    }

    /** Tests the C5 1.2.1 confirmation, ownership and execution cases of patch #245. */
    @Nested
    @DisplayName("10. Patient confirmation, ownership and execution")
    class PatientConfirmationAndExecution {
        private static final String APPOINTMENT_ID = "APT-0001";
        private static final String APPOINTMENT_RESOURCE = "APPOINTMENT:" + APPOINTMENT_ID;
        private static final String PATIENT_RESOURCE = "PATIENT:" + PATIENT;
        private static final String REQUESTER = ADMIN;
        private static final String MANAGER = "MANAGE_APPOINTMENTS";
        private static final String PORTAL = "USE_PATIENT_PORTAL";
        private static final String RECORDER = "RECORD_EXECUTIONS";
        private static final String CONFIRMED = "APPOINTMENT_CONFIRMED";
        private static final String EXECUTED = "APPOINTMENT_EXECUTED";
        private static final String CANCELLED_MESSAGE = "The appointment APT-0001 is cancelled";
        private static final String EXECUTED_MESSAGE = "The appointment APT-0001 has already been executed";

        /** Captures C4's pending-list and release calls before the operation. */
        private record NeedCalls(int lookups, List<PendingRelease> releases) {
        }

        private Appointment arrangeAppointment(AppointmentStatus status, boolean confirmed, TimeSlot timeSlot) {
            Appointment appointment = new Appointment(APPOINTMENT_ID, NEEDED, PATIENT, TEST_TYPE, ROOM, PHYSICIAN,
                    timeSlot.getStart(), timeSlot.getEnd(), status, confirmed);
            appointments.save(appointment);
            orders.forceStatus(NEEDED, SchedulingNeedStatus.BOOKED);
            return appointment;
        }

        private void grantPortal(String linkedPatient) {
            roles.grantOnly(REQUESTER, PORTAL);
            roles.linkPatient(REQUESTER, linkedPatient);
        }

        private List<AppointmentFields> repositoryFields() {
            return appointments.findAll().stream().map(AppointmentFields::of).toList();
        }

        private NeedCalls needCalls() {
            return new NeedCalls(orders.pendingCalls(), orders.pendingReleases());
        }

        private void assertMutation(Appointment before, Appointment result, TimeSlot expectedSlot,
                AppointmentStatus expectedStatus, boolean expectedConfirmation) {
            AppointmentFields expected = new AppointmentFields(before.getAppointmentId(), before.getNeedId(),
                    before.getPatientId(), before.getTestTypeId(), expectedSlot.getRoom(), before.getPhysician(),
                    expectedSlot.getStart(), expectedSlot.getEnd(), expectedStatus, expectedConfirmation);
            assertAll(
                    () -> assertEquals(expected, AppointmentFields.of(result)),
                    () -> assertEquals(List.of(expected), repositoryFields()));
        }

        private void assertAuditDelta(int before, String requester, String action, String resource) {
            assertEquals(List.of(new AuditEntry(requester, action, resource)),
                    audit.entries().subList(before, audit.entries().size()));
        }

        private void assertRefusal(Executable operation, String resource) {
            List<AppointmentFields> before = repositoryFields();
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();
            SchedulingNeedStatus needBefore = orders.need(NEEDED).getStatus();

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class, operation);

            // Assert
            assertAll(
                    () -> assertEquals(REQUESTER, denied.getRequester()),
                    () -> assertAuditDelta(auditBefore, REQUESTER, DENIED, resource),
                    () -> assertEquals(before, repositoryFields()),
                    () -> assertEquals(callsBefore, needCalls()),
                    () -> assertEquals(needBefore, orders.need(NEEDED).getStatus()));
        }

        private void assertValidationRefusal(Executable operation, String message) {
            List<AppointmentFields> before = repositoryFields();
            NeedCalls callsBefore = needCalls();
            List<AuditEntry> auditBefore = List.copyOf(audit.entries());
            SchedulingNeedStatus needBefore = orders.need(NEEDED).getStatus();

            // Act
            ValidationException failure = assertThrows(ValidationException.class, operation);

            // Assert
            if (message != null) {
                assertEquals(List.of(message), failure.getErrors());
            }
            assertAll(
                    () -> assertEquals(auditBefore, audit.entries()),
                    () -> assertEquals(before, repositoryFields()),
                    () -> assertEquals(callsBefore, needCalls()),
                    () -> assertEquals(needBefore, orders.need(NEEDED).getStatus()));
        }

        /** Checks both admitted grants and both eligible statuses, one minute after the clock. */
        @ParameterizedTest
        @CsvSource({
            "MANAGE_APPOINTMENTS, BOOKED", "MANAGE_APPOINTMENTS, RESCHEDULED",
            "USE_PATIENT_PORTAL, BOOKED", "USE_PATIENT_PORTAL, RESCHEDULED"
        })
        @DisplayName("TC13S-102 a manager or the linked patient confirms an eligible appointment")
        void confirmsEligibleAppointment(String grant, AppointmentStatus status)
                throws AccessDeniedException, ValidationException {
            // Arrange
            roles.grantOnly(REQUESTER, grant);
            if (PORTAL.equals(grant)) {
                roles.linkPatient(REQUESTER, PATIENT);
            }
            TimeSlot timeSlot = slot(8, 1);
            Appointment before = arrangeAppointment(status, false, timeSlot);
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            Appointment confirmed = service.confirmAppointment(REQUESTER, APPOINTMENT_ID);

            // Assert
            assertMutation(before, confirmed, timeSlot, status, true);
            assertAuditDelta(auditBefore, REQUESTER, CONFIRMED, APPOINTMENT_RESOURCE);
            assertEquals(callsBefore, needCalls());
        }

        /** Checks that the second confirmation returns the same fields without adding an audit entry. */
        @Test
        @DisplayName("TC13S-103 repeated confirmation is idempotent")
        void repeatedConfirmationIsIdempotent() throws AccessDeniedException, ValidationException {
            // Arrange
            grantPortal(PATIENT);
            TimeSlot timeSlot = slot(9, 0);
            Appointment before = arrangeAppointment(AppointmentStatus.BOOKED, false, timeSlot);
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            Appointment first = service.confirmAppointment(REQUESTER, APPOINTMENT_ID);
            Appointment second = service.confirmAppointment(REQUESTER, APPOINTMENT_ID);

            // Assert
            assertMutation(before, first, timeSlot, AppointmentStatus.BOOKED, true);
            assertEquals(AppointmentFields.of(first), AppointmentFields.of(second));
            assertAuditDelta(auditBefore, REQUESTER, CONFIRMED, APPOINTMENT_RESOURCE);
            assertEquals(callsBefore, needCalls());
        }

        /** Checks the specific refusal for each terminal appointment status. */
        @ParameterizedTest
        @EnumSource(value = AppointmentStatus.class, names = {"CANCELLED", "EXECUTED"})
        @DisplayName("TC13S-104 a terminal appointment cannot be confirmed")
        void refusesTerminalConfirmation(AppointmentStatus status) {
            // Arrange
            grantPortal(PATIENT);
            arrangeAppointment(status, false, slot(9, 0));
            String message = status == AppointmentStatus.CANCELLED ? CANCELLED_MESSAGE : EXECUTED_MESSAGE;

            assertValidationRefusal(() -> service.confirmAppointment(REQUESTER, APPOINTMENT_ID), message);
        }

        /** Checks that both a mismatched link and an absent link deny confirmation. */
        @ParameterizedTest
        @NullSource
        @ValueSource(strings = "P-0002")
        @DisplayName("TC13S-105 portal confirmation requires ownership")
        void refusesConfirmationWithoutOwnership(String linkedPatient) {
            // Arrange
            grantPortal(linkedPatient);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertRefusal(() -> service.confirmAppointment(REQUESTER, APPOINTMENT_ID), APPOINTMENT_RESOURCE);
        }

        /** Checks that all portal operations also accept only authorized requesters. */
        @ParameterizedTest
        @ValueSource(strings = {"confirm", "cancel", "list"})
        @DisplayName("TC13S-106 confirmation, cancellation and patient listing require a portal or manager grant")
        void requiresPortalOrManager(String operation) {
            // Arrange
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));
            Executable call = switch (operation) {
                case "confirm" -> () -> service.confirmAppointment(REQUESTER, APPOINTMENT_ID);
                case "cancel" -> () -> service.cancelAppointment(REQUESTER, APPOINTMENT_ID);
                case "list" -> () -> service.getAppointmentsOfPatient(REQUESTER, PATIENT);
                default -> throw new IllegalArgumentException(operation);
            };

            assertRefusal(call, APPOINTMENTS);
        }

        /** Checks refusal one minute before the fixed clock. */
        @Test
        @DisplayName("TC13S-107 a past appointment cannot be confirmed")
        void refusesPastConfirmation() {
            // Arrange
            grantPortal(PATIENT);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(7, 59));

            assertValidationRefusal(() -> service.confirmAppointment(REQUESTER, APPOINTMENT_ID),
                    "The appointment APT-0001 is in the past");
        }

        /** Checks blank and unknown identifiers for confirmation. */
        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "APT-9999"})
        @DisplayName("TC13S-108 confirmation validates the appointment identifier")
        void validatesConfirmationId(String id) {
            // Arrange
            roles.grantOnly(REQUESTER, MANAGER);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertValidationRefusal(() -> service.confirmAppointment(REQUESTER, id), null);
        }

        /** Checks that moving a confirmed appointment clears its confirmation. */
        @Test
        @DisplayName("TC13S-109 rescheduling clears patient confirmation")
        void movingClearsConfirmation() throws AccessDeniedException, ValidationException {
            // Arrange
            roles.grantOnly(REQUESTER, MANAGER);
            Appointment before = arrangeAppointment(AppointmentStatus.BOOKED, true, slot(9, 0));
            TimeSlot destination = slot(9, 15);
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            Appointment moved = service.rescheduleAppointment(REQUESTER, APPOINTMENT_ID, destination);

            // Assert
            assertMutation(before, moved, destination, AppointmentStatus.RESCHEDULED, false);
            assertAuditDelta(auditBefore, REQUESTER, RESCHEDULED, APPOINTMENT_RESOURCE);
            assertEquals(callsBefore, needCalls());
        }

        /** Checks direct C4 release and slot availability after portal cancellation. */
        @Test
        @DisplayName("TC13S-110 portal cancellation directly releases the scheduling need")
        void portalCancellationReleasesNeedDirectly() throws AccessDeniedException, ValidationException {
            // Arrange
            grantPortal(PATIENT);
            TimeSlot originalSlot = slot(9, 0);
            Appointment before = arrangeAppointment(AppointmentStatus.BOOKED, false, originalSlot);
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            Appointment cancelled = service.cancelAppointment(REQUESTER, APPOINTMENT_ID);

            // Assert
            assertMutation(before, cancelled, originalSlot, AppointmentStatus.CANCELLED,
                    cancelled.isConfirmedByPatient());
            assertAuditDelta(auditBefore, REQUESTER, CANCELLED, APPOINTMENT_RESOURCE);
            assertEquals(callsBefore.lookups(), orders.pendingCalls());
            assertEquals(List.of(new PendingRelease(REQUESTER, NEEDED)),
                    orders.pendingReleases().subList(callsBefore.releases().size(), orders.pendingReleases().size()));
            assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus());
            assertTrue(startsOf(service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY))
                    .contains(originalSlot.getStart()));
        }

        /** Checks that both a mismatched link and an absent link deny cancellation. */
        @ParameterizedTest
        @NullSource
        @ValueSource(strings = "P-0002")
        @DisplayName("TC13S-111 portal cancellation requires ownership")
        void refusesCancellationWithoutOwnership(String linkedPatient) {
            // Arrange
            grantPortal(linkedPatient);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertRefusal(() -> service.cancelAppointment(REQUESTER, APPOINTMENT_ID), APPOINTMENT_RESOURCE);
        }

        /** Checks staff moving and both staff and patient cancellation of executed appointments. */
        @ParameterizedTest
        @CsvSource({"MANAGE_APPOINTMENTS, true", "MANAGE_APPOINTMENTS, false", "USE_PATIENT_PORTAL, false"})
        @DisplayName("TC13S-112 an executed appointment cannot be moved or cancelled")
        void executedAppointmentCannotBeMovedOrCancelled(String grant, boolean move) {
            // Arrange
            roles.grantOnly(REQUESTER, grant);
            if (PORTAL.equals(grant)) {
                roles.linkPatient(REQUESTER, PATIENT);
            }
            arrangeAppointment(AppointmentStatus.EXECUTED, true, slot(9, 0));
            Executable call = move ? () -> service.rescheduleAppointment(REQUESTER, APPOINTMENT_ID, slot(9, 15))
                    : () -> service.cancelAppointment(REQUESTER, APPOINTMENT_ID);

            assertValidationRefusal(call, EXECUTED_MESSAGE);
        }

        /** Checks that the patient's booked and cancelled appointments are both returned. */
        @Test
        @DisplayName("TC13S-113 the patient portal lists only the linked patient's appointments")
        void portalListsLinkedPatientOnly() throws AccessDeniedException, ValidationException {
            // Arrange
            grantPortal(PATIENT);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));
            appointments.save(new Appointment("APT-0002", "NEED-0002", PATIENT, TEST_TYPE, ROOM, PHYSICIAN,
                    TUESDAY.atTime(9, 15), TUESDAY.atTime(9, 30), AppointmentStatus.CANCELLED));
            appointments.save(new Appointment("APT-0003", "NEED-0003", "P-0002", TEST_TYPE, ROOM, PHYSICIAN,
                    TUESDAY.atTime(9, 30), TUESDAY.atTime(9, 45), AppointmentStatus.BOOKED));
            List<AppointmentFields> before = repositoryFields();
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            List<Appointment> found = service.getAppointmentsOfPatient(REQUESTER, PATIENT);

            // Assert
            assertEquals(2, found.size());
            assertEquals(Set.of(APPOINTMENT_ID, "APT-0002"),
                    Set.copyOf(found.stream().map(Appointment::getAppointmentId).toList()));
            assertEquals(before, repositoryFields());
            assertAuditDelta(auditBefore, REQUESTER, ACCESSED, PATIENT_RESOURCE);
            assertEquals(callsBefore, needCalls());
        }

        /** Checks a full individual appointment read under either staff grant. */
        @ParameterizedTest
        @ValueSource(strings = {MANAGER, RECORDER})
        @DisplayName("TC13S-114 staff with either allowed grant can read an appointment")
        void permittedStaffReadOneAppointment(String grant) throws AccessDeniedException, ValidationException {
            // Arrange
            roles.grantOnly(REQUESTER, grant);
            Appointment stored = arrangeAppointment(AppointmentStatus.BOOKED, true, slot(9, 0));
            List<AppointmentFields> before = repositoryFields();
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            Appointment found = service.getAppointment(REQUESTER, APPOINTMENT_ID);

            // Assert
            assertEquals(AppointmentFields.of(stored), AppointmentFields.of(found));
            assertEquals(before, repositoryFields());
            assertAuditDelta(auditBefore, REQUESTER, ACCESSED, APPOINTMENT_RESOURCE);
            assertEquals(callsBefore, needCalls());
        }

        /** Checks denial of this staff operation with a portal grant alone or no grant. */
        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        @DisplayName("TC13S-115 an individual read requires a manager or execution grant")
        void refusesAppointmentReadWithoutGrant(boolean portal) {
            // Arrange
            if (portal) {
                grantPortal(PATIENT);
            }
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertRefusal(() -> service.getAppointment(REQUESTER, APPOINTMENT_ID), APPOINTMENTS);
        }

        /** Checks blank and unknown identifiers for individual reads. */
        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "APT-9999"})
        @DisplayName("TC13S-116 an individual read validates the appointment identifier")
        void validatesAppointmentReadId(String id) {
            // Arrange
            roles.grantOnly(REQUESTER, MANAGER);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertValidationRefusal(() -> service.getAppointment(REQUESTER, id), null);
        }

        /** Checks both allowed grants, both starting statuses and both confirmation values. */
        @ParameterizedTest
        @CsvSource({
            "MANAGE_APPOINTMENTS, BOOKED, false", "MANAGE_APPOINTMENTS, BOOKED, true",
            "MANAGE_APPOINTMENTS, RESCHEDULED, false", "MANAGE_APPOINTMENTS, RESCHEDULED, true",
            "RECORD_EXECUTIONS, BOOKED, false", "RECORD_EXECUTIONS, BOOKED, true",
            "RECORD_EXECUTIONS, RESCHEDULED, false", "RECORD_EXECUTIONS, RESCHEDULED, true"
        })
        @DisplayName("TC13S-117 execution changes the status and preserves confirmation")
        void executionPreservesConfirmation(String grant, AppointmentStatus status, boolean confirmed)
                throws AccessDeniedException, ValidationException {
            // Arrange
            roles.grantOnly(REQUESTER, grant);
            TimeSlot timeSlot = slot(9, 0);
            Appointment before = arrangeAppointment(status, confirmed, timeSlot);
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            Appointment executed = service.markAppointmentExecuted(REQUESTER, APPOINTMENT_ID);

            // Assert
            assertMutation(before, executed, timeSlot, AppointmentStatus.EXECUTED, confirmed);
            assertAuditDelta(auditBefore, REQUESTER, EXECUTED, APPOINTMENT_RESOURCE);
            assertEquals(callsBefore, needCalls());
            assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus());
        }

        /** Checks execution denial with a portal grant alone or no grant. */
        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        @DisplayName("TC13S-118 execution requires a manager or execution grant")
        void refusesExecutionWithoutGrant(boolean portal) {
            // Arrange
            if (portal) {
                grantPortal(PATIENT);
            }
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertRefusal(() -> service.markAppointmentExecuted(REQUESTER, APPOINTMENT_ID), APPOINTMENTS);
        }

        /** Checks the specific execution refusal for each terminal status. */
        @ParameterizedTest
        @EnumSource(value = AppointmentStatus.class, names = {"CANCELLED", "EXECUTED"})
        @DisplayName("TC13S-119 a terminal appointment cannot be marked executed")
        void refusesTerminalExecution(AppointmentStatus status) {
            // Arrange
            roles.grantOnly(REQUESTER, RECORDER);
            arrangeAppointment(status, false, slot(9, 0));
            String message = status == AppointmentStatus.CANCELLED ? CANCELLED_MESSAGE : EXECUTED_MESSAGE;

            assertValidationRefusal(() -> service.markAppointmentExecuted(REQUESTER, APPOINTMENT_ID), message);
        }

        /** Checks blank and unknown identifiers for execution. */
        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "APT-9999"})
        @DisplayName("TC13S-120 execution validates the appointment identifier")
        void validatesExecutionId(String id) {
            // Arrange
            roles.grantOnly(REQUESTER, RECORDER);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertValidationRefusal(() -> service.markAppointmentExecuted(REQUESTER, id), null);
        }

        /** Checks that the executed slot remains occupied in both availability and booking. */
        @Test
        @DisplayName("TC13S-121 execution retains the appointment slot")
        void executedAppointmentRetainsSlot() throws AccessDeniedException, ValidationException {
            // Arrange
            roles.grantOnly(REQUESTER, RECORDER);
            TimeSlot occupied = slot(9, 0);
            Appointment before = arrangeAppointment(AppointmentStatus.BOOKED, false, occupied);
            addSecondNeed("P-0002", TEST_TYPE);
            String competingNeed = "NEED-0002";
            NeedCalls callsBefore = needCalls();
            int auditBefore = audit.entries().size();

            // Act
            Appointment executed = service.markAppointmentExecuted(REQUESTER, APPOINTMENT_ID);
            assertAuditDelta(auditBefore, REQUESTER, EXECUTED, APPOINTMENT_RESOURCE);
            assertEquals(callsBefore, needCalls());
            List<LocalDateTime> free = startsOf(service.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY));
            List<AuditEntry> auditBeforeBooking = List.copyOf(audit.entries());
            assertThrows(ValidationException.class, () -> service.bookAppointment(STAFF, competingNeed, occupied));

            // Assert
            assertMutation(before, executed, occupied, AppointmentStatus.EXECUTED, false);
            assertFalse(free.contains(occupied.getStart()));
            assertTrue(free.contains(slot(9, 15).getStart()));
            assertEquals(SchedulingNeedStatus.PENDING, orders.need(competingNeed).getStatus());
            assertEquals(auditBeforeBooking, audit.entries());
        }

        /** Checks that both a mismatched link and an absent link deny patient listing. */
        @ParameterizedTest
        @NullSource
        @ValueSource(strings = "P-0002")
        @DisplayName("TC13S-122 portal listing requires ownership of the requested patient")
        void refusesPatientListWithoutOwnership(String linkedPatient) {
            // Arrange
            grantPortal(linkedPatient);
            arrangeAppointment(AppointmentStatus.BOOKED, false, slot(9, 0));

            assertRefusal(() -> service.getAppointmentsOfPatient(REQUESTER, PATIENT), PATIENT_RESOURCE);
        }
    }

    @Nested
    @DisplayName("9. Rules of the slot (group decision, c775ff4)")
    class SlotRules {
        private static final String WRONG_DURATION =
                "The duration of the slot must match the duration of the test type TT-01";
        private static final String OFF_THE_GRID =
                "The start of the slot must be on the grid of the schedule of the room Room 1";

        private TimeSlot from(int hour, int minute, int lengthMinutes) {
            LocalDateTime start = at(TUESDAY, hour, minute);
            return new TimeSlot(ROOM, start, start.plusMinutes(lengthMinutes));
        }

        @Test
        @DisplayName("TC13S-77 a slot whose start is null is rejected")
        void startMissing() {
            TimeSlot slot = new TimeSlot(ROOM, null, at(TUESDAY, 9, 15));
            assertEquals(List.of("The start and the end of the slot are required"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slot)));
        }

        @Test
        @DisplayName("TC13S-78 a slot whose end is null is rejected")
        void endMissing() {
            TimeSlot slot = new TimeSlot(ROOM, at(TUESDAY, 9, 0), null);
            assertEquals(List.of("The start and the end of the slot are required"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, slot)));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -15})
        @DisplayName("TC13S-79 a slot whose end is equal to or before its start is rejected")
        void endNotAfterStart(int lengthMinutes) {
            assertEquals(List.of("The end of the slot must be after its start"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, from(9, 15, lengthMinutes))));
        }

        @Test
        @DisplayName("TC13S-80 a slot that spans two days is rejected")
        void slotOfTwoDays() {
            assertEquals(List.of("The slot must be inside a single day"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, from(23, 55, 15))));
        }

        @Test
        @DisplayName("TC13S-81 a slot one minute shorter than the test type is rejected")
        void slotShorterThanTheDuration() {
            assertEquals(List.of(WRONG_DURATION),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, from(9, 0, 14))));
        }

        @Test
        @DisplayName("TC13S-82 a slot one minute longer than the test type is rejected")
        void slotLongerThanTheDuration() {
            assertEquals(List.of(WRONG_DURATION),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, from(9, 0, 16))));
        }

        @Test
        @DisplayName("TC13S-83 a slot exactly as long as the test type is booked")
        void lengthEqualToTheDuration() throws AccessDeniedException, ValidationException {
            Appointment created = service.bookAppointment(STAFF, NEEDED, from(9, 0, 15));
            assertAll(
                    () -> assertEquals(at(TUESDAY, 9, 0), created.getStart()),
                    () -> assertEquals(at(TUESDAY, 9, 15), created.getEnd()));
        }

        @Test
        @DisplayName("TC13S-84 a slot that starts one minute off the grid is rejected")
        void startOffTheGrid() {
            assertEquals(List.of(OFF_THE_GRID),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, from(9, 1, 15))));
        }

        @Test
        @DisplayName("TC13S-85 a slot that starts on the grid, after the first slot, is booked")
        void startOnTheGrid() throws AccessDeniedException, ValidationException {
            assertEquals(at(TUESDAY, 9, 15), service.bookAppointment(STAFF, NEEDED, from(9, 15, 15)).getStart());
        }

        @Test
        @DisplayName("TC13S-86 a slot before the schedule is off the grid and outside the schedule")
        void slotBeforeTheSchedule() {
            assertEquals(List.of(OFF_THE_GRID,
                    "The slot 24/11/2026 08:00 is not inside the schedule of the room Room 1"),
                    errorsOf(() -> service.bookAppointment(STAFF, NEEDED, from(8, 0, 15))));
        }

        @Test
        @DisplayName("TC13S-87 moving an appointment off the grid is rejected and it keeps its slot")
        void rescheduleOffTheGrid() throws AccessDeniedException, ValidationException {
            bookFirst();
            assertEquals(List.of(OFF_THE_GRID),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-0001", from(10, 1, 15))));
            assertEquals(at(TUESDAY, 9, 0), appointments.findById("APT-0001").getStart());
        }

        @Test
        @DisplayName("TC13S-88 moving an appointment to a slot longer than the test type is rejected")
        void rescheduleWithAWrongDuration() throws AccessDeniedException, ValidationException {
            bookFirst();
            assertEquals(List.of(WRONG_DURATION),
                    errorsOf(() -> service.rescheduleAppointment(STAFF, "APT-0001", from(10, 0, 30))));
            assertEquals(AppointmentStatus.BOOKED, appointments.findById("APT-0001").getStatus());
        }
    }

    /** Tests the C5 1.2.2 patient discharge cancellation and restore cases of patch #302. */
    @Nested
    @DisplayName("11. Patient discharge cancellation and restore (#302)")
    class PatientDischargeCancellation {
        private static final String ADMISSIONS = ADMIN;
        private static final String MANAGE_PATIENTS = "MANAGE_PATIENTS";
        private static final String PORTAL = "USE_PATIENT_PORTAL";
        private static final String RECORDER = "RECORD_EXECUTIONS";
        private static final String PATIENT_RESOURCE = "PATIENT:" + PATIENT;
        private static final LocalDateTime ADDED_AT = LocalDateTime.of(2026, 11, 23, 10, 0);

        private InMemoryWaitlistRepository waitlist;
        private AppointmentService dischargeService;

        @BeforeEach
        void setUpDischarge() {
            waitlist = new InMemoryWaitlistRepository();
            dischargeService = new AppointmentService(appointments, waitlist, orders, patients, parameters, roles,
                    audit, CLOCK);
            roles.grantOnly(ADMISSIONS, MANAGE_PATIENTS);
            roles.grantOnly(PHYSICIAN, RECORDER);
        }

        private Appointment saveAppointment(String id, String needId, String patientId, TimeSlot timeSlot,
                AppointmentStatus status, boolean confirmed, SchedulingNeedStatus needStatus) {
            if (orders.need(needId) == null) {
                String orderId = "ORD-" + needId;
                orders.addOrder(new DiagnosticOrder(orderId, patientId, TEST_TYPE, PHYSICIAN, "Clinical note",
                        "Reason", LocalDate.of(2026, 11, 23), "URGENT"));
                orders.addNeed(new SchedulingNeed(needId, orderId, LocalDate.of(2026, 11, 23), needStatus));
            } else {
                orders.forceStatus(needId, needStatus);
            }
            Appointment appointment = new Appointment(id, needId, patientId, TEST_TYPE, timeSlot.getRoom(), PHYSICIAN,
                    timeSlot.getStart(), timeSlot.getEnd(), status, confirmed);
            appointments.save(appointment);
            return appointment;
        }

        private WaitlistEntry saveWaitlistEntry(String id, String needId, String patientId, WaitlistStatus status) {
            WaitlistEntry entry = new WaitlistEntry(id, needId, patientId, TEST_TYPE, "URGENT", ADDED_AT, status);
            waitlist.save(entry);
            return entry;
        }

        private List<AppointmentFields> appointmentSnapshot() {
            return appointments.findAll().stream()
                    .sorted(Comparator.comparing(Appointment::getAppointmentId))
                    .map(AppointmentFields::of)
                    .toList();
        }

        private List<String> waitlistSnapshot() {
            return waitlist.findAll().stream()
                    .sorted(Comparator.comparing(WaitlistEntry::getEntryId))
                    .map(e -> e.getEntryId() + ":" + e.getStatus())
                    .toList();
        }

        private void assertCancelDenied(String requester) {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, true,
                    SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            List<AppointmentFields> beforeAppointments = appointmentSnapshot();
            List<String> beforeWaitlist = waitlistSnapshot();

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> dischargeService.cancelAppointmentsOfPatient(requester, PATIENT));

            // Assert
            assertAll(
                    () -> assertEquals(requester, denied.getRequester()),
                    () -> assertEquals(List.of(new AuditEntry(requester, DENIED, PATIENT_RESOURCE)), audit.entries()),
                    () -> assertEquals(beforeAppointments, appointmentSnapshot()),
                    () -> assertEquals(beforeWaitlist, waitlistSnapshot()),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()));
        }

        private void assertRestoreDenied(String requester) throws AccessDeniedException, ValidationException {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, true,
                    SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            PatientCancellation cancellation = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);
            List<AppointmentFields> beforeAppointments = appointmentSnapshot();
            List<String> beforeWaitlist = waitlistSnapshot();

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> dischargeService.restorePatientCancellation(requester, cancellation));

            // Assert
            assertAll(
                    () -> assertEquals(requester, denied.getRequester()),
                    () -> assertEquals(List.of(new AuditEntry(requester, DENIED, PATIENT_RESOURCE)), audit.entries()),
                    () -> assertEquals(beforeAppointments, appointmentSnapshot()),
                    () -> assertEquals(beforeWaitlist, waitlistSnapshot()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()));
        }

        /** Checks that cancelAppointmentsOfPatient denies a user with only MANAGE_APPOINTMENTS. */
        @Test
        @DisplayName("TC5P-01 cancelAppointmentsOfPatient denies a user with only MANAGE_APPOINTMENTS")
        void cancelDeniesOnlyManageAppointments() {
            assertCancelDenied(STAFF);
        }

        /** Checks that cancelAppointmentsOfPatient denies a user with only USE_PATIENT_PORTAL. */
        @Test
        @DisplayName("TC5P-02 cancelAppointmentsOfPatient denies a user with only USE_PATIENT_PORTAL")
        void cancelDeniesOnlyPatientPortal() {
            roles.grantOnly(PHYSICIAN, PORTAL);
            assertCancelDenied(PHYSICIAN);
        }

        /** Checks that cancelAppointmentsOfPatient denies a user with only RECORD_EXECUTIONS. */
        @Test
        @DisplayName("TC5P-03 cancelAppointmentsOfPatient denies a user with only RECORD_EXECUTIONS")
        void cancelDeniesOnlyRecordExecutions() {
            assertCancelDenied(PHYSICIAN);
        }

        /** Checks that cancelAppointmentsOfPatient denies an unknown user. */
        @Test
        @DisplayName("TC5P-04 cancelAppointmentsOfPatient denies an unknown user")
        void cancelDeniesUnknownUser() {
            assertCancelDenied(UNKNOWN);
        }

        /** Checks that restorePatientCancellation denies a user with only MANAGE_APPOINTMENTS. */
        @Test
        @DisplayName("TC5P-05 restorePatientCancellation denies a user with only MANAGE_APPOINTMENTS")
        void restoreDeniesOnlyManageAppointments() throws AccessDeniedException, ValidationException {
            assertRestoreDenied(STAFF);
        }

        /** Checks that restorePatientCancellation denies a user with only USE_PATIENT_PORTAL. */
        @Test
        @DisplayName("TC5P-06 restorePatientCancellation denies a user with only USE_PATIENT_PORTAL")
        void restoreDeniesOnlyPatientPortal() throws AccessDeniedException, ValidationException {
            roles.grantOnly(PHYSICIAN, PORTAL);
            assertRestoreDenied(PHYSICIAN);
        }

        /** Checks that restorePatientCancellation denies a user with only RECORD_EXECUTIONS. */
        @Test
        @DisplayName("TC5P-07 restorePatientCancellation denies a user with only RECORD_EXECUTIONS")
        void restoreDeniesOnlyRecordExecutions() throws AccessDeniedException, ValidationException {
            assertRestoreDenied(PHYSICIAN);
        }

        /** Checks that restorePatientCancellation denies an unknown user. */
        @Test
        @DisplayName("TC5P-08 restorePatientCancellation denies an unknown user")
        void restoreDeniesUnknownUser() throws AccessDeniedException, ValidationException {
            assertRestoreDenied(UNKNOWN);
        }

        /** Checks that restorePatientCancellation checks permission before null and logs resource appointments. */
        @Test
        @DisplayName("TC5P-09 restorePatientCancellation with null denies before validation on resource appointments")
        void restoreWithNullCancellationDeniesBeforeValidation() {
            // Arrange & Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> dischargeService.restorePatientCancellation(UNKNOWN, null));

            // Assert
            assertAll(
                    () -> assertEquals(UNKNOWN, denied.getRequester()),
                    () -> assertEquals(List.of(new AuditEntry(UNKNOWN, DENIED, APPOINTMENTS)), audit.entries()));
        }

        /** Checks that cancelAppointmentsOfPatient rejects a null patient id after permission check. */
        @Test
        @DisplayName("TC5P-10 cancelAppointmentsOfPatient rejects a null patient id")
        void cancelRejectsNullPatientId() {
            // Arrange & Act
            List<String> errors = errorsOf(() -> dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, null));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The patient is required"), errors),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that cancelAppointmentsOfPatient rejects an empty patient id after permission check. */
        @Test
        @DisplayName("TC5P-11 cancelAppointmentsOfPatient rejects an empty patient id")
        void cancelRejectsEmptyPatientId() {
            // Arrange & Act
            List<String> errors = errorsOf(() -> dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, ""));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The patient is required"), errors),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that cancelAppointmentsOfPatient rejects a whitespace patient id after permission check. */
        @Test
        @DisplayName("TC5P-12 cancelAppointmentsOfPatient rejects a blank patient id")
        void cancelRejectsBlankPatientId() {
            // Arrange & Act
            List<String> errors = errorsOf(() -> dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, "   "));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The patient is required"), errors),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that an unknown patient returns empty lists without calling IPatientService. */
        @Test
        @DisplayName("TC5P-13 unknown patient returns empty lists without calling C3")
        void cancelUnknownPatientReturnsEmptyWithoutCallingC3() throws AccessDeniedException, ValidationException {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, false,
                    SchedulingNeedStatus.BOOKED);
            List<AppointmentFields> before = appointmentSnapshot();

            // Act
            PatientCancellation result = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, "P-9999");

            // Assert
            assertAll(
                    () -> assertEquals("P-9999", result.getPatientId()),
                    () -> assertTrue(result.getCancelledAppointments().isEmpty()),
                    () -> assertTrue(result.getRemovedEntries().isEmpty()),
                    () -> assertEquals(0, patients.getPatientCalls()),
                    () -> assertEquals(before, appointmentSnapshot()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that a patient with no appointments and no waitlist entries returns empty lists. */
        @Test
        @DisplayName("TC5P-14 patient with no appointments or entries returns empty lists")
        void cancelPatientWithNoAppointmentsOrEntriesReturnsEmpty()
                throws AccessDeniedException, ValidationException {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, false,
                    SchedulingNeedStatus.BOOKED);
            List<AppointmentFields> before = appointmentSnapshot();

            // Act
            PatientCancellation result = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, "P-0002");

            // Assert
            assertAll(
                    () -> assertEquals("P-0002", result.getPatientId()),
                    () -> assertTrue(result.getCancelledAppointments().isEmpty()),
                    () -> assertTrue(result.getRemovedEntries().isEmpty()),
                    () -> assertEquals(before, appointmentSnapshot()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks selective cancellation of BOOKED and RESCHEDULED appointments, slots, needs and originals. */
        @Test
        @DisplayName("TC5P-15 only BOOKED and RESCHEDULED appointments are cancelled; slots freed and needs released")
        void cancelCancelsOnlyBookedAndRescheduledAppointments() throws AccessDeniedException, ValidationException {
            // Arrange
            Appointment booked = saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED,
                    true, SchedulingNeedStatus.BOOKED);
            Appointment rescheduled = saveAppointment("APT-0002", "NEED-0002", PATIENT, slot(9, 15),
                    AppointmentStatus.RESCHEDULED, false, SchedulingNeedStatus.BOOKED);
            Appointment executed = saveAppointment("APT-0003", "NEED-0003", PATIENT, slot(9, 30),
                    AppointmentStatus.EXECUTED, true, SchedulingNeedStatus.BOOKED);
            Appointment alreadyCancelled = saveAppointment("APT-0004", "NEED-0004", PATIENT, slot(9, 45),
                    AppointmentStatus.CANCELLED, false, SchedulingNeedStatus.PENDING);

            // Act
            PatientCancellation result = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);
            List<AuditEntry> auditAfterCancel = List.copyOf(audit.entries());
            List<LocalDateTime> freeStarts = startsOf(
                    dischargeService.getFreeSlots(STAFF, TEST_TYPE, TUESDAY, TUESDAY));

            // Assert
            List<AppointmentFields> returned = result.getCancelledAppointments().stream()
                    .sorted(Comparator.comparing(Appointment::getAppointmentId))
                    .map(AppointmentFields::of)
                    .toList();
            assertAll(
                    () -> assertEquals(PATIENT, result.getPatientId()),
                    () -> assertEquals(List.of(AppointmentFields.of(booked), AppointmentFields.of(rescheduled)),
                            returned),
                    () -> assertTrue(result.getRemovedEntries().isEmpty()),
                    () -> assertTrue(auditAfterCancel.isEmpty()),
                    () -> assertEquals(4, appointments.findAll().size()),
                    () -> assertEquals(AppointmentStatus.CANCELLED, appointments.findById("APT-0001").getStatus()),
                    () -> assertFalse(appointments.findById("APT-0001").isConfirmedByPatient()),
                    () -> assertEquals(AppointmentStatus.CANCELLED, appointments.findById("APT-0002").getStatus()),
                    () -> assertEquals(AppointmentFields.of(executed),
                            AppointmentFields.of(appointments.findById("APT-0003"))),
                    () -> assertEquals(AppointmentFields.of(alreadyCancelled),
                            AppointmentFields.of(appointments.findById("APT-0004"))),
                    () -> assertTrue(freeStarts.contains(at(TUESDAY, 9, 0))),
                    () -> assertTrue(freeStarts.contains(at(TUESDAY, 9, 15))),
                    () -> assertFalse(freeStarts.contains(at(TUESDAY, 9, 30))),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need("NEED-0002").getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need("NEED-0003").getStatus()));
        }

        /** Checks that only WAITING waitlist entries of the patient are removed and other patients are untouched. */
        @Test
        @DisplayName("TC5P-16 only WAITING waitlist entries of the patient become REMOVED; other patients untouched")
        void cancelRemovesOnlyWaitingEntriesAndLeavesOtherPatientsUntouched()
                throws AccessDeniedException, ValidationException {
            // Arrange
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            saveWaitlistEntry("WL-0002", "NEED-WL-2", PATIENT, WaitlistStatus.BOOKED);
            saveWaitlistEntry("WL-0003", "NEED-WL-3", PATIENT, WaitlistStatus.REMOVED);
            saveWaitlistEntry("WL-0004", "NEED-WL-4", "P-0002", WaitlistStatus.WAITING);
            Appointment otherAppointment = saveAppointment("APT-0002", "NEED-0002", "P-0002", slot(9, 0),
                    AppointmentStatus.BOOKED, true, SchedulingNeedStatus.BOOKED);

            // Act
            PatientCancellation result = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);

            // Assert
            assertAll(
                    () -> assertEquals(PATIENT, result.getPatientId()),
                    () -> assertTrue(result.getCancelledAppointments().isEmpty()),
                    () -> assertEquals(1, result.getRemovedEntries().size()),
                    () -> assertEquals("WL-0001", result.getRemovedEntries().get(0).getEntryId()),
                    () -> assertEquals(WaitlistStatus.WAITING, result.getRemovedEntries().get(0).getStatus()),
                    () -> assertEquals(4, waitlist.findAll().size()),
                    () -> assertEquals(WaitlistStatus.REMOVED, waitlist.findById("WL-0001").getStatus()),
                    () -> assertEquals(WaitlistStatus.BOOKED, waitlist.findById("WL-0002").getStatus()),
                    () -> assertEquals(WaitlistStatus.REMOVED, waitlist.findById("WL-0003").getStatus()),
                    () -> assertEquals(WaitlistStatus.WAITING, waitlist.findById("WL-0004").getStatus()),
                    () -> assertEquals(AppointmentFields.of(otherAppointment),
                            AppointmentFields.of(appointments.findById("APT-0002"))),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need("NEED-0002").getStatus()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that markSchedulingNeedPending is skipped when the need is already PENDING in C4. */
        @Test
        @DisplayName("TC5P-17 a need already pending in C4 is skipped without calling markSchedulingNeedPending")
        void cancelSkipsMarkSchedulingNeedPendingWhenAlreadyPending()
                throws AccessDeniedException, ValidationException {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, false,
                    SchedulingNeedStatus.PENDING);

            // Act
            PatientCancellation result = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);

            // Assert
            assertAll(
                    () -> assertEquals(1, result.getCancelledAppointments().size()),
                    () -> assertEquals(AppointmentStatus.BOOKED,
                            result.getCancelledAppointments().get(0).getStatus()),
                    () -> assertEquals(AppointmentStatus.CANCELLED, appointments.findById("APT-0001").getStatus()),
                    () -> assertTrue(orders.pendingReleases().isEmpty()),
                    () -> assertEquals(SchedulingNeedStatus.PENDING, orders.need(NEEDED).getStatus()));
        }

        /** Checks rollback when C4 throws AccessDeniedException on the second appointment. */
        @Test
        @DisplayName("TC5P-18 C4 AccessDeniedException on second appointment rolls back first and keeps waitlist")
        void cancelRollsBackWhenC4DeniesSecondAppointment() {
            // Arrange
            Appointment first = saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED,
                    true, SchedulingNeedStatus.BOOKED);
            Appointment second = saveAppointment("APT-0002", "NEED-0002", PATIENT, slot(9, 15),
                    AppointmentStatus.BOOKED, false, SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            AccessDeniedException failure = new AccessDeniedException(ADMISSIONS);
            orders.denyPendingFromCall(2, failure);

            // Act
            AccessDeniedException thrown = assertThrows(AccessDeniedException.class,
                    () -> dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT));

            // Assert
            assertAll(
                    () -> assertSame(failure, thrown),
                    () -> assertEquals(AppointmentFields.of(first),
                            AppointmentFields.of(appointments.findById("APT-0001"))),
                    () -> assertEquals(AppointmentFields.of(second),
                            AppointmentFields.of(appointments.findById("APT-0002"))),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need("NEED-0002").getStatus()),
                    () -> assertEquals(WaitlistStatus.WAITING, waitlist.findById("WL-0001").getStatus()));
        }

        /** Checks rollback when C4 throws ValidationException on the second appointment. */
        @Test
        @DisplayName("TC5P-19 C4 ValidationException on second appointment rolls back first and keeps waitlist")
        void cancelRollsBackWhenC4RejectsSecondAppointment() {
            // Arrange
            Appointment first = saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED,
                    true, SchedulingNeedStatus.BOOKED);
            Appointment second = saveAppointment("APT-0002", "NEED-0002", PATIENT, slot(9, 15),
                    AppointmentStatus.BOOKED, false, SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            ValidationException failure = new ValidationException(List.of("Need cannot be released"));
            orders.rejectPendingFromCall(2, failure);

            // Act
            ValidationException thrown = assertThrows(ValidationException.class,
                    () -> dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT));

            // Assert
            assertAll(
                    () -> assertSame(failure, thrown),
                    () -> assertEquals(AppointmentFields.of(first),
                            AppointmentFields.of(appointments.findById("APT-0001"))),
                    () -> assertEquals(AppointmentFields.of(second),
                            AppointmentFields.of(appointments.findById("APT-0002"))),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need("NEED-0002").getStatus()),
                    () -> assertEquals(WaitlistStatus.WAITING, waitlist.findById("WL-0001").getStatus()));
        }

        /** Checks that a successful call audits nothing and calling twice returns empty lists the second time. */
        @Test
        @DisplayName("TC5P-20 successful cancellation registers no audit and second call returns empty lists")
        void cancelAuditsNothingAndSecondCallReturnsEmpty() throws AccessDeniedException, ValidationException {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, false,
                    SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);

            // Act
            PatientCancellation first = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);
            PatientCancellation second = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);

            // Assert
            assertAll(
                    () -> assertEquals(1, first.getCancelledAppointments().size()),
                    () -> assertEquals(1, first.getRemovedEntries().size()),
                    () -> assertEquals(PATIENT, second.getPatientId()),
                    () -> assertTrue(second.getCancelledAppointments().isEmpty()),
                    () -> assertTrue(second.getRemovedEntries().isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that restorePatientCancellation rejects a null cancellation after permission check. */
        @Test
        @DisplayName("TC5P-21 restorePatientCancellation rejects a null cancellation")
        void restoreRejectsNullCancellation() {
            // Arrange & Act
            List<String> errors = errorsOf(() -> dischargeService.restorePatientCancellation(ADMISSIONS, null));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The cancellation is required"), errors),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that restorePatientCancellation puts back appointments, needs and waitlist entries without audit. */
        @Test
        @DisplayName("TC5P-22 restorePatientCancellation restores appointments, C4 needs and waitlist entries")
        void restorePutsBackAppointmentsNeedsAndWaitlistEntriesWithoutAudit()
                throws AccessDeniedException, ValidationException {
            // Arrange
            Appointment booked = saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED,
                    true, SchedulingNeedStatus.BOOKED);
            Appointment rescheduled = saveAppointment("APT-0002", "NEED-0002", PATIENT, slot(9, 15),
                    AppointmentStatus.RESCHEDULED, false, SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            PatientCancellation cancelled = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);

            // Act
            dischargeService.restorePatientCancellation(ADMISSIONS, cancelled);

            // Assert
            assertAll(
                    () -> assertEquals(AppointmentFields.of(booked),
                            AppointmentFields.of(appointments.findById("APT-0001"))),
                    () -> assertEquals(AppointmentFields.of(rescheduled),
                            AppointmentFields.of(appointments.findById("APT-0002"))),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need("NEED-0002").getStatus()),
                    () -> assertEquals(WaitlistStatus.WAITING, waitlist.findById("WL-0001").getStatus()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that restoring an empty PatientCancellation changes nothing and registers nothing. */
        @Test
        @DisplayName("TC5P-23 restoring an empty cancellation changes nothing")
        void restoreEmptyCancellationChangesNothing() throws AccessDeniedException, ValidationException {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, false,
                    SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            List<AppointmentFields> beforeAppointments = appointmentSnapshot();
            List<String> beforeWaitlist = waitlistSnapshot();
            PatientCancellation empty = new PatientCancellation(PATIENT, List.of(), List.of());

            // Act
            dischargeService.restorePatientCancellation(ADMISSIONS, empty);

            // Assert
            assertAll(
                    () -> assertEquals(beforeAppointments, appointmentSnapshot()),
                    () -> assertEquals(beforeWaitlist, waitlistSnapshot()),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()),
                    () -> assertTrue(orders.pendingReleases().isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        /** Checks that an entry added through WaitlistService is removed via the shared waitlist repository. */
        @Test
        @DisplayName("TC5P-26 entry added via WaitlistService is removed by discharge through shared repository")
        void cancelRemovesWaitlistEntryAddedThroughSharedWaitlistService()
                throws AccessDeniedException, ValidationException {
            // Arrange
            WaitlistService waitlistService = new WaitlistService(waitlist, dischargeService, orders, patients,
                    parameters, roles, audit, CLOCK);
            WaitlistEntry added = waitlistService.addToWaitlist(STAFF, NEEDED, "URGENT");
            audit.clear();

            // Act
            PatientCancellation result = dischargeService.cancelAppointmentsOfPatient(ADMISSIONS, PATIENT);

            // Assert
            assertAll(
                    () -> assertEquals(1, result.getRemovedEntries().size()),
                    () -> assertEquals(added.getEntryId(), result.getRemovedEntries().get(0).getEntryId()),
                    () -> assertEquals(WaitlistStatus.WAITING, result.getRemovedEntries().get(0).getStatus()),
                    () -> assertEquals(WaitlistStatus.REMOVED, waitlist.findById(added.getEntryId()).getStatus()),
                    () -> assertTrue(audit.entries().isEmpty()),
                    () -> assertTrue(waitlistService.getWaitlist(STAFF, TEST_TYPE).isEmpty()));
        }

        private void assertCancelDeniedForPatientId(String patientId, String expectedResource) {
            // Arrange
            saveAppointment("APT-0001", NEEDED, PATIENT, slot(9, 0), AppointmentStatus.BOOKED, true,
                    SchedulingNeedStatus.BOOKED);
            saveWaitlistEntry("WL-0001", "NEED-WL-1", PATIENT, WaitlistStatus.WAITING);
            List<AppointmentFields> beforeAppointments = appointmentSnapshot();
            List<String> beforeWaitlist = waitlistSnapshot();

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> dischargeService.cancelAppointmentsOfPatient(UNKNOWN, patientId));

            // Assert
            assertAll(
                    () -> assertEquals(UNKNOWN, denied.getRequester()),
                    () -> assertEquals(List.of(new AuditEntry(UNKNOWN, DENIED, expectedResource)), audit.entries()),
                    () -> assertEquals(beforeAppointments, appointmentSnapshot()),
                    () -> assertEquals(beforeWaitlist, waitlistSnapshot()),
                    () -> assertEquals(SchedulingNeedStatus.BOOKED, orders.need(NEEDED).getStatus()));
        }

        /** Checks that cancelAppointmentsOfPatient denied with null patientId audits resource PATIENT:null. */
        @Test
        @DisplayName("TC5P-27 cancelAppointmentsOfPatient denied with null patientId audits PATIENT:null")
        void cancelWithNullPatientIdDeniesAndAuditsPatientNull() {
            assertCancelDeniedForPatientId(null, "PATIENT:null");
        }

        /** Checks that cancelAppointmentsOfPatient denied with empty patientId audits resource PATIENT:. */
        @Test
        @DisplayName("TC5P-28 cancelAppointmentsOfPatient denied with empty patientId audits PATIENT:")
        void cancelWithEmptyPatientIdDeniesAndAuditsPatientEmpty() {
            assertCancelDeniedForPatientId("", "PATIENT:");
        }

        /** Checks that cancelAppointmentsOfPatient denied with blank patientId audits resource PATIENT:  . */
        @Test
        @DisplayName("TC5P-29 cancelAppointmentsOfPatient denied with blank patientId audits PATIENT:  ")
        void cancelWithBlankPatientIdDeniesAndAuditsPatientBlank() {
            assertCancelDeniedForPatientId("  ", "PATIENT:  ");
        }
    }
}
