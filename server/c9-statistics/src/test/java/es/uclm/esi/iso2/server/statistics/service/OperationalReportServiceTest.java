package es.uclm.esi.iso2.server.statistics.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.OperationalReport;
import es.uclm.esi.iso2.common.statistics.domain.RoomOccupancyEntry;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.Audit;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.AuditLog;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeAppointments;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeOrders;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeParameters;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link OperationalReportService}, from the cases TC16S of UC16-server-test-design.md. */
class OperationalReportServiceTest {
    private static final String MANAGER = "manager";
    private static final String PERMISSION = "GENERATE_REPORTS";
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);
    private static final Set<DayOfWeek> WORKDAYS = Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
    // November 2026 has 21 working days and 5 Mondays.
    private static final long R1_OFFERED = 21 * 360L;
    private static final long MONDAY_OFFERED = 5 * 120L;

    private AuditLog audit;
    private FakeOrders orders;
    private FakeAppointments appointments;
    private FakeParameters parameters;
    private OperationalReportService service;

    @BeforeEach
    void setUp() {
        audit = new AuditLog();
        orders = new FakeOrders();
        appointments = new FakeAppointments();
        parameters = new FakeParameters();
        service = new OperationalReportService(TestSupport.roles(MANAGER + ":" + PERMISSION), audit, orders,
                appointments, parameters.service());
        standardData();
    }

    /**
     * A1 (R1, T1, 60 min, BOOKED, N1), A2 (R1, T1, 30 min, EXECUTED, N2), A3 (R2, T2, 60 min, CANCELLED, N3),
     * A4 (R2, T2, 30 min, RESCHEDULED, N4). Schedules of R1, R2 and R3 are active, R4 is inactive.
     */
    private void standardData() {
        appointments.all = List.of(
                TestSupport.appointment("A1", "N1", "T1", "R1", LocalDate.of(2026, 11, 5), LocalTime.of(9, 0),
                        LocalTime.of(10, 0), AppointmentStatus.BOOKED),
                TestSupport.appointment("A2", "N2", "T1", "R1", LocalDate.of(2026, 11, 12), LocalTime.of(9, 0),
                        LocalTime.of(9, 30), AppointmentStatus.EXECUTED),
                TestSupport.appointment("A3", "N3", "T2", "R2", LocalDate.of(2026, 11, 13), LocalTime.of(9, 0),
                        LocalTime.of(10, 0), AppointmentStatus.CANCELLED),
                TestSupport.appointment("A4", "N4", "T2", "R2", LocalDate.of(2026, 11, 20), LocalTime.of(9, 0),
                        LocalTime.of(9, 30), AppointmentStatus.RESCHEDULED));
        Map<String, ClinicalOrder> byNeed = new HashMap<>();
        byNeed.put("N1", TestSupport.order("O1", "T1", "doc1", LocalDate.of(2026, 11, 2)));
        byNeed.put("N2", TestSupport.order("O2", "T1", "doc1", LocalDate.of(2026, 11, 12)));
        byNeed.put("N3", TestSupport.order("O3", "T2", "doc1", LocalDate.of(2026, 11, 1)));
        byNeed.put("N4", TestSupport.order("O4", "T2", "doc1", LocalDate.of(2026, 11, 10)));
        orders.ordersByNeed = byNeed;
        parameters.schedules = List.of(
                TestSupport.schedule("R1", WORKDAYS, 8, 14),
                TestSupport.schedule("R2", Set.of(DayOfWeek.MONDAY), 8, 10),
                TestSupport.schedule("R3", Set.of(DayOfWeek.MONDAY), 8, 10),
                new es.uclm.esi.iso2.common.configuration.domain.Schedule("R4", Set.of(DayOfWeek.MONDAY),
                        LocalTime.of(8, 0), LocalTime.of(10, 0), false));
        parameters.testTypes = Map.of(
                "T1", new TestType("T1", "Chest X-Ray", "XR", "R1", 30, "", false, false, "", "NORMAL", false, true));
    }

    private static Map<String, RoomOccupancyEntry> byRoom(OperationalReport report) {
        Map<String, RoomOccupancyEntry> rooms = new HashMap<>();
        for (RoomOccupancyEntry entry : report.getRoomOccupancies()) {
            rooms.put(entry.getRoom(), entry);
        }
        return rooms;
    }

    @Test
    @DisplayName("TC16S-01 counts the appointments and the cancellation rate")
    void countsAppointmentsAndCancellationRate() throws Exception {
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        assertAll(
                () -> assertEquals(4, report.getTotalAppointments()),
                () -> assertEquals(1, report.getCancelledAppointments()),
                () -> assertEquals(25.0, report.getCancellationRatePercent()));
    }

    @Test
    @DisplayName("TC16S-02 denies a user without permission, audits it and reads nothing")
    void deniesWithoutPermission() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.generateOperationalReport("staff", FROM, TO, null, null));
        assertAll(
                () -> assertEquals("staff", ex.getRequester()),
                () -> assertEquals(List.of(new Audit("staff", "ACCESS_DENIED", PERMISSION)), audit.entries),
                () -> assertTrue(orders.calls.isEmpty()),
                () -> assertTrue(appointments.calls.isEmpty()),
                () -> assertTrue(parameters.calls.isEmpty()));
    }

    @Test
    @DisplayName("TC16S-03 denies a null or blank requester and checks the permission before the dates")
    void deniesNullBlankAndChecksPermissionFirst() {
        assertThrows(AccessDeniedException.class, () -> service.generateOperationalReport(null, FROM, TO, null, null));
        assertThrows(AccessDeniedException.class, () -> service.generateOperationalReport("  ", FROM, TO, null, null));
        assertThrows(AccessDeniedException.class,
                () -> service.generateOperationalReport("staff", null, null, null, null));
    }

    @Test
    @DisplayName("TC16S-04 rejects a missing date with 'The period is required.'")
    void rejectsMissingDate() {
        ValidationException noFrom = assertThrows(ValidationException.class,
                () -> service.generateOperationalReport(MANAGER, null, TO, null, null));
        ValidationException noTo = assertThrows(ValidationException.class,
                () -> service.generateOperationalReport(MANAGER, FROM, null, null, null));
        assertAll(
                () -> assertEquals(List.of("The period is required."), noFrom.getErrors()),
                () -> assertEquals(List.of("The period is required."), noTo.getErrors()),
                () -> assertTrue(audit.entries.isEmpty()));
    }

    @Test
    @DisplayName("TC16S-05 rejects an end date before the start date")
    void rejectsReversedPeriod() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.generateOperationalReport(MANAGER, TO, FROM, null, null));
        assertEquals(List.of("The end date cannot be before the start date."), ex.getErrors());
    }

    @Test
    @DisplayName("TC16S-06 appointments on the first and last day are included")
    void includesBothLimits() throws Exception {
        appointments.all = List.of(
                TestSupport.appointment("B1", "N1", "T1", "R1", LocalDate.of(2026, 11, 1), LocalTime.of(9, 0),
                        LocalTime.of(10, 0), AppointmentStatus.BOOKED),
                TestSupport.appointment("B2", "N2", "T1", "R1", LocalDate.of(2026, 11, 30), LocalTime.of(9, 0),
                        LocalTime.of(10, 0), AppointmentStatus.BOOKED));
        assertEquals(2, service.generateOperationalReport(MANAGER, FROM, TO, null, null).getTotalAppointments());
    }

    @Test
    @DisplayName("TC16S-07 asks C5 for exactly the period received and leaves out the days around it")
    void asksExactPeriod() throws Exception {
        appointments.all = List.of(
                TestSupport.appointment("B0", "N1", "T1", "R1", LocalDate.of(2026, 10, 31), LocalTime.of(9, 0),
                        LocalTime.of(10, 0), AppointmentStatus.BOOKED),
                TestSupport.appointment("B3", "N2", "T1", "R1", LocalDate.of(2026, 12, 1), LocalTime.of(9, 0),
                        LocalTime.of(10, 0), AppointmentStatus.BOOKED));
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        assertAll(
                () -> assertEquals(0, report.getTotalAppointments()),
                () -> assertEquals(List.of("findAppointmentsInPeriod:manager:2026-11-01:2026-11-30:null:null"),
                        appointments.calls));
    }

    @Test
    @DisplayName("TC16S-08 without appointments returns zeros, no rooms, unavailable waiting time and still audits")
    void emptyReport() throws Exception {
        appointments.all = List.of();
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        assertAll(
                () -> assertEquals(0, report.getTotalAppointments()),
                () -> assertEquals(0, report.getCancelledAppointments()),
                () -> assertEquals(0L, report.getTotalBookedMinutes()),
                () -> assertEquals(0L, report.getTotalOfferedMinutes()),
                () -> assertTrue(report.getRoomOccupancies().isEmpty()),
                () -> assertEquals(0, report.getWaitingTime().getSampleCount()),
                () -> assertNull(report.getWaitingTime().getAverageDays()),
                () -> assertNull(report.getCancellationRatePercent()),
                () -> assertNull(report.getTotalOccupancyPercent()),
                () -> assertEquals(1, audit.entries.size()));
    }

    @Test
    @DisplayName("TC16S-09 only cancelled appointments: rate 100.0, no waiting time, no booked minutes")
    void onlyCancelledAppointments() throws Exception {
        appointments.all = List.of(appointments.all.get(2));
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        assertAll(
                () -> assertEquals(1, report.getTotalAppointments()),
                () -> assertEquals(1, report.getCancelledAppointments()),
                () -> assertEquals(100.0, report.getCancellationRatePercent()),
                () -> assertEquals(0, report.getWaitingTime().getSampleCount()),
                () -> assertEquals(0L, report.getTotalBookedMinutes()));
    }

    @Test
    @DisplayName("TC16S-10 booked minutes count only booked, rescheduled and executed appointments")
    void bookedMinutesIgnoreCancelled() throws Exception {
        assertEquals(120L, service.generateOperationalReport(MANAGER, FROM, TO, null, null).getTotalBookedMinutes());
    }

    @Test
    @DisplayName("TC16S-11 resolves the orders only for the needs of non-cancelled appointments")
    void resolvesOrdersOfNonCancelledOnly() throws Exception {
        service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        assertEquals(Set.of("N1", "N2", "N4"), new HashSet<>(orders.requestedNeedIds));
    }

    @Test
    @DisplayName("TC16S-12 an order that cannot be resolved gives no waiting sample but its minutes still count")
    void unresolvedOrderKeepsItsMinutes() throws Exception {
        orders.ordersByNeed = Map.of("N1", orders.ordersByNeed.get("N1"));
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        assertAll(
                () -> assertEquals(1, report.getWaitingTime().getSampleCount()),
                () -> assertEquals(3L, report.getWaitingTime().getMaxDays()),
                () -> assertEquals(120L, report.getTotalBookedMinutes()));
    }

    @Test
    @DisplayName("TC16S-13 without filters: rooms with an active schedule plus rooms of the appointments")
    void roomsWithoutFilters() throws Exception {
        Map<String, RoomOccupancyEntry> rooms = byRoom(
                service.generateOperationalReport(MANAGER, FROM, TO, null, null));
        assertEquals(Set.of("R1", "R2", "R3"), rooms.keySet());
    }

    @Test
    @DisplayName("TC16S-14 a room filter keeps only that room")
    void roomFilter() throws Exception {
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, null, "R1");
        Map<String, RoomOccupancyEntry> rooms = byRoom(report);
        assertAll(
                () -> assertEquals(Set.of("R1"), rooms.keySet()),
                () -> assertEquals(90L, rooms.get("R1").getBookedMinutes()),
                () -> assertEquals(R1_OFFERED, rooms.get("R1").getOfferedMinutes()),
                () -> assertEquals("R1", report.getRoomFilter()));
    }

    @Test
    @DisplayName("TC16S-15 a test type filter adds the room of the type to the rooms of the appointments")
    void typeFilterUsesRoomOfTheType() throws Exception {
        appointments.all = List.of(appointments.all.get(0));
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, "T1", null);
        assertAll(
                () -> assertEquals(Set.of("R1"), byRoom(report).keySet()),
                () -> assertEquals("T1", report.getTestTypeId()));
    }

    @Test
    @DisplayName("TC16S-16 a test type that does not exist adds no room and does not fail")
    void unknownTypeAddsNoRoom() throws Exception {
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, "TX", null);
        assertAll(
                () -> assertEquals(0, report.getTotalAppointments()),
                () -> assertTrue(report.getRoomOccupancies().isEmpty()));
    }

    @Test
    @DisplayName("TC16S-17 a room with a schedule and no appointments shows booked 0 and occupancy 0.0")
    void roomWithoutAppointments() throws Exception {
        RoomOccupancyEntry r3 = byRoom(service.generateOperationalReport(MANAGER, FROM, TO, null, null)).get("R3");
        assertAll(
                () -> assertEquals(0L, r3.getBookedMinutes()),
                () -> assertEquals(MONDAY_OFFERED, r3.getOfferedMinutes()),
                () -> assertEquals(0.0, r3.getOccupancyPercent()));
    }

    @Test
    @DisplayName("TC16S-18 a room with appointments and no active schedule has offered 0 and occupancy null")
    void roomWithoutSchedule() throws Exception {
        appointments.all = List.of(TestSupport.appointment("A5", "N1", "T1", "R5", LocalDate.of(2026, 11, 5),
                LocalTime.of(9, 0), LocalTime.of(10, 0), AppointmentStatus.BOOKED));
        RoomOccupancyEntry r5 = byRoom(service.generateOperationalReport(MANAGER, FROM, TO, null, null)).get("R5");
        assertAll(
                () -> assertEquals(60L, r5.getBookedMinutes()),
                () -> assertEquals(0L, r5.getOfferedMinutes()),
                () -> assertNull(r5.getOccupancyPercent()));
    }

    @Test
    @DisplayName("TC16S-19 the occupancy of a room is booked * 100.0 / offered")
    void occupancyPerRoom() throws Exception {
        RoomOccupancyEntry r1 = byRoom(service.generateOperationalReport(MANAGER, FROM, TO, null, null)).get("R1");
        assertEquals(90 * 100.0 / R1_OFFERED, r1.getOccupancyPercent(), 0.0000001);
    }

    @Test
    @DisplayName("TC16S-20 the totals are the sums over the rooms and the rate comes from those sums")
    void totalsAreSumsOfRooms() throws Exception {
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        long offered = R1_OFFERED + 2 * MONDAY_OFFERED;
        assertAll(
                () -> assertEquals(120L, report.getTotalBookedMinutes()),
                () -> assertEquals(offered, report.getTotalOfferedMinutes()),
                () -> assertEquals(120 * 100.0 / offered, report.getTotalOccupancyPercent(), 0.0000001));
    }

    @Test
    @DisplayName("TC16S-21 blank filters are treated as null")
    void blankFiltersAreNull() throws Exception {
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, "", "  ");
        assertAll(
                () -> assertNull(report.getTestTypeId()),
                () -> assertNull(report.getRoomFilter()),
                () -> assertEquals(List.of("findAppointmentsInPeriod:manager:2026-11-01:2026-11-30:null:null"),
                        appointments.calls));
    }

    @Test
    @DisplayName("TC16S-22 the report carries the filters received after normalising them")
    void reportCarriesTheFilters() throws Exception {
        OperationalReport report = service.generateOperationalReport(MANAGER, FROM, TO, "T1", "R1");
        assertAll(
                () -> assertEquals("T1", report.getTestTypeId()),
                () -> assertEquals("R1", report.getRoomFilter()),
                () -> assertEquals(FROM, report.getFromDate()),
                () -> assertEquals(TO, report.getToDate()));
    }

    @Test
    @DisplayName("TC16S-23 audits OPERATIONAL_REPORT_GENERATED with the period, also when the report is empty")
    void auditsTheGeneration() throws Exception {
        service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        appointments.all = List.of();
        service.generateOperationalReport(MANAGER, FROM, TO, null, null);
        Audit expected = new Audit(MANAGER, "OPERATIONAL_REPORT_GENERATED", "PERIOD:2026-11-01..2026-11-30");
        assertEquals(List.of(expected, expected), audit.entries);
    }

    @Test
    @DisplayName("TC16S-24 an unexpected error of C5 propagates and nothing is audited as generated")
    void unexpectedErrorPropagates() {
        appointments.failure = new IllegalStateException("C5 is down");
        assertThrows(IllegalStateException.class,
                () -> service.generateOperationalReport(MANAGER, FROM, TO, null, null));
        assertTrue(audit.entries.isEmpty());
    }
}
