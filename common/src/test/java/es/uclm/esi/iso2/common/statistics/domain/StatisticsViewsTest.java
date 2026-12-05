package es.uclm.esi.iso2.common.statistics.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.patients.domain.PatientContact;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of the plain views of the statistics (C9) and of the patient contact (C3): they keep what they receive. */
class StatisticsViewsTest {
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);

    @Test
    @DisplayName("a waiting time summary is available only with samples")
    void waitingTimeSummary() {
        WaitingTimeSummary with = new WaitingTimeSummary(2, 1.5, 0L, 3L);
        WaitingTimeSummary without = new WaitingTimeSummary(0, null, null, null);
        assertAll(
                () -> assertTrue(with.isAvailable()),
                () -> assertEquals(2, with.getSampleCount()),
                () -> assertEquals(1.5, with.getAverageDays()),
                () -> assertEquals(0L, with.getMinDays()),
                () -> assertEquals(3L, with.getMaxDays()),
                () -> assertFalse(without.isAvailable()));
    }

    @Test
    @DisplayName("a room occupancy entry keeps its values")
    void roomOccupancyEntry() {
        RoomOccupancyEntry entry = new RoomOccupancyEntry("R1", 90L, 360L, 25.0);
        assertAll(
                () -> assertEquals("R1", entry.getRoom()),
                () -> assertEquals(90L, entry.getBookedMinutes()),
                () -> assertEquals(360L, entry.getOfferedMinutes()),
                () -> assertEquals(25.0, entry.getOccupancyPercent()));
    }

    @Test
    @DisplayName("the own metrics report keeps its values")
    void ownMetricsReport() {
        WaitingTimeSummary waiting = new WaitingTimeSummary(1, 2.0, 2L, 2L);
        OwnMetricsReport report = new OwnMetricsReport(FROM, TO, "T1", 3, waiting, 90L, 360L, 25.0, 2, 1, 50.0);
        assertAll(
                () -> assertEquals(FROM, report.getFromDate()),
                () -> assertEquals(TO, report.getToDate()),
                () -> assertEquals("T1", report.getTestTypeId()),
                () -> assertEquals(3, report.getOrderCount()),
                () -> assertEquals(waiting, report.getWaitingTime()),
                () -> assertEquals(90L, report.getBookedMinutes()),
                () -> assertEquals(360L, report.getOfferedMinutes()),
                () -> assertEquals(25.0, report.getResourceUtilisationPercent()),
                () -> assertEquals(2, report.getEligibleFollowUpNeeds()),
                () -> assertEquals(1, report.getExecutedFollowUpNeeds()),
                () -> assertEquals(50.0, report.getFollowUpAdherencePercent()));
    }

    @Test
    @DisplayName("the operational report keeps its values")
    void operationalReport() {
        WaitingTimeSummary waiting = new WaitingTimeSummary(0, null, null, null);
        RoomOccupancyEntry room = new RoomOccupancyEntry("R1", 60L, 120L, 50.0);
        OperationalReport report = new OperationalReport(FROM, TO, "T1", "R1", 4, 1, 25.0, 60L, 120L, 50.0,
                List.of(room), waiting);
        assertAll(
                () -> assertEquals(FROM, report.getFromDate()),
                () -> assertEquals(TO, report.getToDate()),
                () -> assertEquals("T1", report.getTestTypeId()),
                () -> assertEquals("R1", report.getRoomFilter()),
                () -> assertEquals(4, report.getTotalAppointments()),
                () -> assertEquals(1, report.getCancelledAppointments()),
                () -> assertEquals(25.0, report.getCancellationRatePercent()),
                () -> assertEquals(60L, report.getTotalBookedMinutes()),
                () -> assertEquals(120L, report.getTotalOfferedMinutes()),
                () -> assertEquals(50.0, report.getTotalOccupancyPercent()),
                () -> assertEquals(List.of(room), report.getRoomOccupancies()),
                () -> assertEquals(waiting, report.getWaitingTime()));
    }

    private static GlobalStatisticsReport global(int orders, int logins, Map<String, Integer> byType) {
        return new GlobalStatisticsReport(FROM, TO, 7, 3, orders, Map.of(AppointmentStatus.BOOKED, 0), 0, 0, logins, 0,
                Map.of(), byType);
    }

    @Test
    @DisplayName("the global statistics report keeps its values and the order of its maps")
    void globalStatisticsReport() {
        Map<String, Integer> byRole = new LinkedHashMap<>();
        byRole.put("ADMIN", 2);
        byRole.put("PHYSICIAN", 1);
        GlobalStatisticsReport report = new GlobalStatisticsReport(FROM, TO, 7, 3, 12,
                Map.of(AppointmentStatus.BOOKED, 5), 4, 3, 5, 2, byRole, Map.of("LOGIN_OK", 5));
        assertAll(
                () -> assertEquals(FROM, report.getFromDate()),
                () -> assertEquals(TO, report.getToDate()),
                () -> assertEquals(7, report.getActivePatients()),
                () -> assertEquals(3, report.getInactivePatients()),
                () -> assertEquals(12, report.getOrdersCreated()),
                () -> assertEquals(5, report.getAppointmentsByStatus().get(AppointmentStatus.BOOKED)),
                () -> assertEquals(4, report.getPerformedProcedures()),
                () -> assertEquals(3, report.getValidatedReports()),
                () -> assertEquals(5, report.getLogins()),
                () -> assertEquals(2, report.getFailedLogins()),
                () -> assertEquals(List.of("ADMIN", "PHYSICIAN"), List.copyOf(report.getActionsByRole().keySet())),
                () -> assertEquals(Map.of("LOGIN_OK", 5), report.getActionsByType()),
                () -> assertTrue(report.hasActivity()));
        assertThrows(UnsupportedOperationException.class, () -> report.getActionsByRole().put("X", 1));
    }

    @Test
    @DisplayName("the global statistics report has no activity when everything is zero, patients aside")
    void globalStatisticsWithoutActivity() {
        assertAll(
                () -> assertFalse(global(0, 0, Map.of()).hasActivity()),
                () -> assertTrue(global(1, 0, Map.of()).hasActivity()),
                () -> assertTrue(global(0, 0, Map.of("ORDER_CREATED", 1)).hasActivity()));
    }

    @Test
    @DisplayName("a patient contact keeps its values")
    void patientContact() {
        PatientContact contact = new PatientContact("P-0001", "Ana Perez", "ana@example.com", "600000000", true);
        assertAll(
                () -> assertEquals("P-0001", contact.getPatientId()),
                () -> assertEquals("Ana Perez", contact.getFullName()),
                () -> assertEquals("ana@example.com", contact.getEmail()),
                () -> assertEquals("600000000", contact.getPhone()),
                () -> assertTrue(contact.isActive()));
    }
}
