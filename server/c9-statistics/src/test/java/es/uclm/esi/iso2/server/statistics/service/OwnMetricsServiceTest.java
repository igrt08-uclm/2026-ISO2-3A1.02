package es.uclm.esi.iso2.server.statistics.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderWithNeeds;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.OwnMetricsReport;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.Audit;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.AuditLog;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeAppointments;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeOrders;
import es.uclm.esi.iso2.server.statistics.service.TestSupport.FakeParameters;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link OwnMetricsService}, from the cases TC11S of UC11-server-test-design.md. */
class OwnMetricsServiceTest {
    private static final String DOC = "doc1";
    private static final String PERMISSION = "CONSULT_OWN_METRICS";
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);
    private static final LocalDate DEC_FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEC_TO = LocalDate.of(2026, 12, 31);
    private static final Clock TODAY = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC);
    private static final String PERIOD_REQUIRED = "The period is required.";
    private static final String PERIOD_ORDER = "The end date cannot be before the start date.";

    private AuditLog audit;
    private FakeOrders orders;
    private FakeAppointments appointments;
    private FakeParameters parameters;
    private OwnMetricsService service;

    @BeforeEach
    void setUp() {
        audit = new AuditLog();
        orders = new FakeOrders();
        appointments = new FakeAppointments();
        parameters = new FakeParameters();
        service = serviceWith(TODAY);
        standardData();
    }

    private OwnMetricsService serviceWith(Clock clock) {
        return new OwnMetricsService(TestSupport.roles(DOC + ":" + PERMISSION), audit, orders, appointments,
                parameters.service(), clock);
    }

    /** O1 (11-02) with A1 (11-05, 60 min, R1), O2 (11-10) with A2 (11-09, 30 min, R2); schedules of R1, R2, R3. */
    private void standardData() {
        ClinicalOrder o1 = TestSupport.order("O1", "T1", DOC, LocalDate.of(2026, 11, 2));
        ClinicalOrder o2 = TestSupport.order("O2", "T1", DOC, LocalDate.of(2026, 11, 10));
        orders.ownOrders = List.of(
                new OrderWithNeeds(o1, List.of(new SchedulingNeed("NE1", "O1", TO, SchedulingNeedStatus.BOOKED))),
                new OrderWithNeeds(o2, List.of(new SchedulingNeed("NE2", "O2", TO, SchedulingNeedStatus.BOOKED))));
        appointments.all = List.of(
                TestSupport.appointment("A1", "NE1", "T1", "R1", LocalDate.of(2026, 11, 5), LocalTime.of(9, 0),
                        LocalTime.of(10, 0), AppointmentStatus.BOOKED),
                TestSupport.appointment("A2", "NE2", "T1", "R2", LocalDate.of(2026, 11, 9), LocalTime.of(9, 0),
                        LocalTime.of(9, 30), AppointmentStatus.EXECUTED));
        parameters.schedules = List.of(
                TestSupport.schedule("R1", Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY), 8, 14),
                TestSupport.schedule("R2", Set.of(DayOfWeek.MONDAY), 8, 10),
                TestSupport.schedule("R3", Set.of(DayOfWeek.MONDAY), 8, 10));
    }

    @Test
    @DisplayName("TC11S-01 counts the orders of the physician and keeps the period and the filter")
    void countsOrdersAndKeepsTheParameters() throws Exception {
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, "T1");
        assertAll(
                () -> assertEquals(2, report.getOrderCount()),
                () -> assertEquals(FROM, report.getFromDate()),
                () -> assertEquals(TO, report.getToDate()),
                () -> assertEquals("T1", report.getTestTypeId()));
    }

    @Test
    @DisplayName("TC11S-02 denies a user without permission, audits it and reads nothing")
    void deniesWithoutPermission() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.getOwnMetrics("staff", FROM, TO, null));
        assertAll(
                () -> assertEquals("staff", ex.getRequester()),
                () -> assertEquals(List.of(new Audit("staff", "ACCESS_DENIED", PERMISSION)), audit.entries),
                () -> assertTrue(orders.calls.isEmpty()),
                () -> assertTrue(appointments.calls.isEmpty()),
                () -> assertTrue(parameters.calls.isEmpty()));
    }

    @Test
    @DisplayName("TC11S-03 denies a null or blank requester")
    void deniesNullAndBlankRequester() {
        assertThrows(AccessDeniedException.class, () -> service.getOwnMetrics(null, FROM, TO, null));
        assertThrows(AccessDeniedException.class, () -> service.getOwnMetrics("   ", FROM, TO, null));
        assertEquals(2, audit.entries.size());
        assertTrue(audit.entries.stream().allMatch(entry -> entry.action().equals("ACCESS_DENIED")));
    }

    @Test
    @DisplayName("TC11S-04 checks the permission before the dates")
    void checksPermissionBeforeDates() {
        assertThrows(AccessDeniedException.class, () -> service.getOwnMetrics("staff", null, null, null));
    }

    @Test
    @DisplayName("TC11S-05 rejects a missing date with 'The period is required.'")
    void rejectsMissingDate() {
        ValidationException noFrom = assertThrows(ValidationException.class,
                () -> service.getOwnMetrics(DOC, null, TO, null));
        ValidationException noTo = assertThrows(ValidationException.class,
                () -> service.getOwnMetrics(DOC, FROM, null, null));
        assertAll(
                () -> assertEquals(List.of(PERIOD_REQUIRED), noFrom.getErrors()),
                () -> assertEquals(List.of(PERIOD_REQUIRED), noTo.getErrors()),
                () -> assertTrue(audit.entries.isEmpty()),
                () -> assertTrue(orders.calls.isEmpty()));
    }

    @Test
    @DisplayName("TC11S-06 rejects an end date before the start date")
    void rejectsReversedPeriod() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.getOwnMetrics(DOC, TO, FROM, null));
        assertAll(
                () -> assertEquals(List.of(PERIOD_ORDER), ex.getErrors()),
                () -> assertTrue(audit.entries.isEmpty()));
    }

    @Test
    @DisplayName("TC11S-07 accepts a period of one day and passes it to C4")
    void acceptsOneDayPeriod() throws Exception {
        LocalDate day = LocalDate.of(2026, 11, 5);
        OwnMetricsReport report = service.getOwnMetrics(DOC, day, day, null);
        assertAll(
                () -> assertEquals(day, report.getFromDate()),
                () -> assertEquals(day, report.getToDate()),
                () -> assertEquals(List.of("getOwnOrdersInPeriod:doc1:2026-11-05:2026-11-05:null"), orders.calls));
    }

    @Test
    @DisplayName("TC11S-08 waiting times are 3 and 0 days (never negative)")
    void calculatesWaitingTime() throws Exception {
        var waiting = service.getOwnMetrics(DOC, FROM, TO, null).getWaitingTime();
        assertAll(
                () -> assertEquals(2, waiting.getSampleCount()),
                () -> assertEquals(1.5, waiting.getAverageDays()),
                () -> assertEquals(0L, waiting.getMinDays()),
                () -> assertEquals(3L, waiting.getMaxDays()));
    }

    @Test
    @DisplayName("TC11S-09 a cancelled appointment gives no waiting sample and no minutes")
    void ignoresCancelledAppointments() throws Exception {
        appointments.all = List.of(
                appointments.all.get(0),
                TestSupport.appointment("A9", "NE2", "T1", "R2", LocalDate.of(2026, 11, 12), LocalTime.of(9, 0),
                        LocalTime.of(11, 0), AppointmentStatus.CANCELLED));
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, null);
        assertAll(
                () -> assertEquals(1, report.getWaitingTime().getSampleCount()),
                () -> assertEquals(60L, report.getBookedMinutes()));
    }

    @Test
    @DisplayName("TC11S-10 booked minutes are 60 + 30")
    void sumsBookedMinutes() throws Exception {
        assertEquals(90L, service.getOwnMetrics(DOC, FROM, TO, null).getBookedMinutes());
    }

    @Test
    @DisplayName("TC11S-11 offered minutes come from the rooms of the appointments only, each room once")
    void offersMinutesOfTheUsedRoomsOnly() throws Exception {
        // November 2026: 21 days Monday-Friday (R1, 360 min) and 5 Mondays (R2, 120 min); R3 is not used.
        assertEquals(21 * 360L + 5 * 120L, service.getOwnMetrics(DOC, FROM, TO, null).getOfferedMinutes());
    }

    @Test
    @DisplayName("TC11S-12 resource utilisation is booked * 100.0 / offered")
    void calculatesUtilisation() throws Exception {
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, null);
        assertEquals(report.getBookedMinutes() * 100.0 / report.getOfferedMinutes(),
                report.getResourceUtilisationPercent(), 0.0000001);
    }

    @Test
    @DisplayName("TC11S-13 utilisation is null when the rooms have no offered minutes")
    void utilisationIsNullWithoutOfferedMinutes() throws Exception {
        parameters.schedules = List.of();
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, null);
        assertAll(
                () -> assertEquals(0L, report.getOfferedMinutes()),
                () -> assertNull(report.getResourceUtilisationPercent()));
    }

    @Test
    @DisplayName("TC11S-14 without orders returns zeros, reads no appointments or schedules and still audits")
    void emptyPeriodReadsNothingElse() throws Exception {
        orders.ownOrders = List.of();
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, null);
        assertAll(
                () -> assertEquals(0, report.getOrderCount()),
                () -> assertEquals(0L, report.getBookedMinutes()),
                () -> assertEquals(0L, report.getOfferedMinutes()),
                () -> assertEquals(0, report.getWaitingTime().getSampleCount()),
                () -> assertNull(report.getWaitingTime().getAverageDays()),
                () -> assertNull(report.getResourceUtilisationPercent()),
                () -> assertNull(report.getFollowUpAdherencePercent()),
                () -> assertTrue(appointments.calls.isEmpty()),
                () -> assertTrue(parameters.calls.isEmpty()),
                () -> assertEquals(1, audit.entries.size()));
    }

    @Test
    @DisplayName("TC11S-15 only the own orders of the requester are asked")
    void asksOnlyOwnOrders() throws Exception {
        service.getOwnMetrics(DOC, FROM, TO, null);
        assertEquals(List.of("getOwnOrdersInPeriod:doc1:2026-11-01:2026-11-30:null"), orders.calls);
    }

    @Test
    @DisplayName("TC11S-16 passes the test type filter and turns a blank filter into null")
    void normalisesTheFilter() throws Exception {
        service.getOwnMetrics(DOC, FROM, TO, "T1");
        service.getOwnMetrics(DOC, FROM, TO, "  ");
        assertEquals(List.of("getOwnOrdersInPeriod:doc1:2026-11-01:2026-11-30:T1",
                "getOwnOrdersInPeriod:doc1:2026-11-01:2026-11-30:null"), orders.calls);
    }

    /** One follow-up order with the given needs (id, due date, status) and the given appointments. */
    private void followUp(List<SchedulingNeed> needs, List<Appointment> followUpAppointments) {
        FollowUpOrder order = new FollowUpOrder("F1", "P1", "T1", DOC, "Indication", "Justification",
                LocalDate.of(2026, 11, 2), 3);
        orders.ownOrders = List.of(new OrderWithNeeds(order, needs));
        appointments.all = followUpAppointments;
    }

    private static SchedulingNeed need(String id, LocalDate due, SchedulingNeedStatus status) {
        return new SchedulingNeed(id, "F1", due, status);
    }

    private static Appointment appointmentOf(String id, String needId, AppointmentStatus status, LocalDate day) {
        return TestSupport.appointment(id, needId, "T1", "R1", day, LocalTime.of(9, 0), LocalTime.of(10, 0), status);
    }

    @Test
    @DisplayName("TC11S-17 adherence: 1 executed need of 2 eligible is 50.0")
    void calculatesAdherence() throws Exception {
        followUp(List.of(need("NF1", LocalDate.of(2026, 11, 20), SchedulingNeedStatus.BOOKED),
                need("NF2", LocalDate.of(2026, 11, 25), SchedulingNeedStatus.BOOKED)),
                List.of(appointmentOf("AF1", "NF1", AppointmentStatus.EXECUTED, LocalDate.of(2026, 11, 20)),
                        appointmentOf("AF2", "NF2", AppointmentStatus.BOOKED, LocalDate.of(2026, 11, 25))));
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, null);
        assertAll(
                () -> assertEquals(2, report.getEligibleFollowUpNeeds()),
                () -> assertEquals(1, report.getExecutedFollowUpNeeds()),
                () -> assertEquals(50.0, report.getFollowUpAdherencePercent()));
    }

    @Test
    @DisplayName("TC11S-18 a need due after today is not eligible")
    void needDueAfterTodayIsNotEligible() throws Exception {
        followUp(List.of(need("NF1", LocalDate.of(2026, 12, 5), SchedulingNeedStatus.PENDING)), List.of());
        OwnMetricsReport report = service.getOwnMetrics(DOC, DEC_FROM, DEC_TO, null);
        assertAll(
                () -> assertEquals(0, report.getEligibleFollowUpNeeds()),
                () -> assertNull(report.getFollowUpAdherencePercent()));
    }

    @Test
    @DisplayName("TC11S-19 a need due today is eligible; one due outside the period is not")
    void needDueTodayIsEligible() throws Exception {
        followUp(List.of(need("NF1", LocalDate.of(2026, 12, 4), SchedulingNeedStatus.BOOKED),
                need("NF2", LocalDate.of(2026, 11, 30), SchedulingNeedStatus.BOOKED)),
                List.of(appointmentOf("AF1", "NF1", AppointmentStatus.EXECUTED, LocalDate.of(2026, 12, 4))));
        OwnMetricsReport report = service.getOwnMetrics(DOC, DEC_FROM, DEC_TO, null);
        assertAll(
                () -> assertEquals(1, report.getEligibleFollowUpNeeds()),
                () -> assertEquals(1, report.getExecutedFollowUpNeeds()),
                () -> assertEquals(100.0, report.getFollowUpAdherencePercent()));
    }

    @Test
    @DisplayName("TC11S-20 a cancelled need is not eligible")
    void cancelledNeedIsNotEligible() throws Exception {
        followUp(List.of(need("NF1", LocalDate.of(2026, 11, 20), SchedulingNeedStatus.CANCELLED)), List.of());
        assertEquals(0, service.getOwnMetrics(DOC, FROM, TO, null).getEligibleFollowUpNeeds());
    }

    @Test
    @DisplayName("TC11S-21 a need with two executed appointments counts once")
    void needWithTwoExecutedAppointmentsCountsOnce() throws Exception {
        followUp(List.of(need("NF1", LocalDate.of(2026, 11, 20), SchedulingNeedStatus.BOOKED)),
                List.of(appointmentOf("AF1", "NF1", AppointmentStatus.EXECUTED, LocalDate.of(2026, 11, 20)),
                        appointmentOf("AF2", "NF1", AppointmentStatus.EXECUTED, LocalDate.of(2026, 11, 21))));
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, null);
        assertAll(
                () -> assertEquals(1, report.getEligibleFollowUpNeeds()),
                () -> assertEquals(1, report.getExecutedFollowUpNeeds()));
    }

    @Test
    @DisplayName("TC11S-22 without eligible needs the adherence is null and the counts are 0")
    void noEligibleNeedsGivesNullAdherence() throws Exception {
        OwnMetricsReport report = service.getOwnMetrics(DOC, FROM, TO, null);
        assertAll(
                () -> assertEquals(0, report.getEligibleFollowUpNeeds()),
                () -> assertEquals(0, report.getExecutedFollowUpNeeds()),
                () -> assertNull(report.getFollowUpAdherencePercent()));
    }

    @Test
    @DisplayName("TC11S-23 audits OWN_METRICS_CONSULTED once, with the user as target, also when empty")
    void auditsTheConsultation() throws Exception {
        service.getOwnMetrics(DOC, FROM, TO, null);
        orders.ownOrders = List.of();
        service.getOwnMetrics(DOC, FROM, TO, null);
        assertEquals(List.of(new Audit(DOC, "OWN_METRICS_CONSULTED", "USER:doc1"),
                new Audit(DOC, "OWN_METRICS_CONSULTED", "USER:doc1")), audit.entries);
    }

    @Test
    @DisplayName("TC11S-24 a denial is never audited as a consultation")
    void denialIsNotAConsultation() {
        assertThrows(AccessDeniedException.class, () -> service.getOwnMetrics("staff", FROM, TO, null));
        assertFalse(audit.entries.stream().anyMatch(entry -> entry.action().equals("OWN_METRICS_CONSULTED")));
        assertEquals(PERMISSION, audit.entries.get(0).target());
    }

    @Test
    @DisplayName("TC11S-25 an unexpected error of C4 propagates and nothing is audited as consulted")
    void unexpectedErrorPropagates() {
        orders.failure = new IllegalStateException("C4 is down");
        assertThrows(IllegalStateException.class, () -> service.getOwnMetrics(DOC, FROM, TO, null));
        assertTrue(audit.entries.isEmpty());
    }

    @Test
    @DisplayName("TC11S-26 'today' for the adherence comes from the injected clock")
    void usesTheInjectedClock() throws Exception {
        followUp(List.of(need("NF1", LocalDate.of(2026, 11, 20), SchedulingNeedStatus.BOOKED)),
                List.of(appointmentOf("AF1", "NF1", AppointmentStatus.EXECUTED, LocalDate.of(2026, 11, 20))));
        Clock earlier = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneOffset.UTC);
        assertAll(
                () -> assertEquals(0, serviceWith(earlier).getOwnMetrics(DOC, FROM, TO, null)
                        .getEligibleFollowUpNeeds()),
                () -> assertEquals(1, serviceWith(TODAY).getOwnMetrics(DOC, FROM, TO, null)
                        .getEligibleFollowUpNeeds()));
    }
}
