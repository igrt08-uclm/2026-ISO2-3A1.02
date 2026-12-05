package es.uclm.esi.iso2.server.statistics.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.WaitingTimeSummary;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link StatisticsCalculator}, from the cases TC11K of UC11-server-test-design.md. */
class StatisticsCalculatorTest {
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);

    @Test
    @DisplayName("TC11K-01 percentage 1 of 4 is 25.0")
    void percentOneOfFour() {
        assertEquals(25.0, StatisticsCalculator.percent(1, 4));
    }

    @Test
    @DisplayName("TC11K-02 percentage 1 of 3 is not rounded")
    void percentIsNotRounded() {
        assertEquals(1 * 100.0 / 3, StatisticsCalculator.percent(1, 3), 0.0000001);
    }

    @Test
    @DisplayName("TC11K-03 percentage 0 of 5 is 0.0 and 5 of 5 is 100.0")
    void percentLimits() {
        assertAll(
                () -> assertEquals(0.0, StatisticsCalculator.percent(0, 5)),
                () -> assertEquals(100.0, StatisticsCalculator.percent(5, 5)));
    }

    @Test
    @DisplayName("TC11K-04 percentage with denominator 0 is null")
    void percentWithZeroDenominatorIsNull() {
        assertNull(StatisticsCalculator.percent(3, 0));
        assertNull(StatisticsCalculator.percent(0, 0));
    }

    @Test
    @DisplayName("TC11K-05 summary of waiting times 3, 0 and 6 days")
    void summarizesWaitingTimes() {
        WaitingTimeSummary summary = StatisticsCalculator.summarize(List.of(3L, 0L, 6L));
        assertAll(
                () -> assertEquals(3, summary.getSampleCount()),
                () -> assertEquals(3.0, summary.getAverageDays()),
                () -> assertEquals(0L, summary.getMinDays()),
                () -> assertEquals(6L, summary.getMaxDays()),
                () -> assertEquals(true, summary.isAvailable()));
    }

    @Test
    @DisplayName("TC11K-06 an appointment before the order date gives 0 days, never negative")
    void waitingDaysIsNeverNegative() {
        assertEquals(0L, StatisticsCalculator.waitingDays(LocalDate.of(2026, 11, 10),
                LocalDateTime.of(2026, 11, 9, 9, 0)));
    }

    @Test
    @DisplayName("TC11K-07 an appointment on the day of the order gives 0 days; later days count")
    void waitingDaysOnSameDayAndLater() {
        assertAll(
                () -> assertEquals(0L, StatisticsCalculator.waitingDays(LocalDate.of(2026, 11, 10),
                        LocalDateTime.of(2026, 11, 10, 18, 0))),
                () -> assertEquals(3L, StatisticsCalculator.waitingDays(LocalDate.of(2026, 11, 2),
                        LocalDateTime.of(2026, 11, 5, 9, 0))));
    }

    @Test
    @DisplayName("TC11K-09 no samples give an unavailable summary")
    void emptySamplesAreUnavailable() {
        WaitingTimeSummary summary = StatisticsCalculator.summarize(List.of());
        assertAll(
                () -> assertEquals(0, summary.getSampleCount()),
                () -> assertNull(summary.getAverageDays()),
                () -> assertNull(summary.getMinDays()),
                () -> assertNull(summary.getMaxDays()),
                () -> assertFalse(summary.isAvailable()));
    }

    @Test
    @DisplayName("TC11K-10 booked minutes of an appointment from 09:00 to 10:30 are 90")
    void bookedMinutesOfOneAppointment() {
        assertEquals(90L, StatisticsCalculator.bookedMinutes(TestSupport.appointment("A1", "N1", "T1", "R1",
                LocalDate.of(2026, 11, 5), LocalTime.of(9, 0), LocalTime.of(10, 30), AppointmentStatus.BOOKED)));
    }

    @Test
    @DisplayName("TC11K-12 offered minutes: Monday 08:00-10:00 gives 240 with 2 Mondays; inactive or other day gives 0")
    void offeredMinutesBySchedule() {
        Schedule monday = TestSupport.schedule("R1", Set.of(DayOfWeek.MONDAY), 8, 10);
        Schedule inactive = new Schedule("R1", Set.of(DayOfWeek.MONDAY), LocalTime.of(8, 0), LocalTime.of(10, 0),
                false);
        LocalDate firstMonday = LocalDate.of(2026, 11, 2);
        LocalDate secondMonday = LocalDate.of(2026, 11, 9);
        assertAll(
                () -> assertEquals(240L, StatisticsCalculator.offeredMinutes(List.of(monday), List.of("R1"),
                        firstMonday, secondMonday)),
                () -> assertEquals(0L, StatisticsCalculator.offeredMinutes(List.of(inactive), List.of("R1"),
                        firstMonday, secondMonday)),
                () -> assertEquals(0L, StatisticsCalculator.offeredMinutes(List.of(monday), List.of("R1"),
                        LocalDate.of(2026, 11, 3), LocalDate.of(2026, 11, 8))),
                () -> assertEquals(0L, StatisticsCalculator.offeredMinutes(List.of(monday), List.of("R2"),
                        firstMonday, secondMonday)));
    }

    @Test
    @DisplayName("TC11K-13 a schedule whose end is not after its start adds nothing")
    void offeredMinutesIgnoresNonPositiveDurations() {
        Schedule sameHour = TestSupport.schedule("R1", Set.of(DayOfWeek.MONDAY), 9, 9);
        Schedule reversed = TestSupport.schedule("R1", Set.of(DayOfWeek.MONDAY), 10, 8);
        assertEquals(0L, StatisticsCalculator.offeredMinutes(List.of(sameHour, reversed), List.of("R1"), FROM, TO));
    }

    @Test
    @DisplayName("TC11K-14 a period of one day counts the schedule once if the weekday matches, else 0")
    void offeredMinutesInOneDay() {
        Schedule monday = TestSupport.schedule("R1", Set.of(DayOfWeek.MONDAY), 8, 10);
        LocalDate aMonday = LocalDate.of(2026, 11, 2);
        LocalDate aTuesday = LocalDate.of(2026, 11, 3);
        assertAll(
                () -> assertEquals(120L, StatisticsCalculator.offeredMinutes(List.of(monday), List.of("R1"),
                        aMonday, aMonday)),
                () -> assertEquals(0L, StatisticsCalculator.offeredMinutes(List.of(monday), List.of("R1"),
                        aTuesday, aTuesday)));
    }

    @Test
    @DisplayName("TC11K-15 validatePeriod: a missing date or a reversed period are rejected, limits are valid")
    void validatesThePeriod() throws Exception {
        ValidationException noFrom = assertThrows(ValidationException.class,
                () -> StatisticsCalculator.validatePeriod(null, TO));
        ValidationException noTo = assertThrows(ValidationException.class,
                () -> StatisticsCalculator.validatePeriod(FROM, null));
        ValidationException reversed = assertThrows(ValidationException.class,
                () -> StatisticsCalculator.validatePeriod(TO, FROM));
        assertAll(
                () -> assertEquals(List.of("The period is required."), noFrom.getErrors()),
                () -> assertEquals(List.of("The period is required."), noTo.getErrors()),
                () -> assertEquals(List.of("The end date cannot be before the start date."), reversed.getErrors()));
        StatisticsCalculator.validatePeriod(FROM, FROM);
        StatisticsCalculator.validatePeriod(FROM, TO);
    }

    @Test
    @DisplayName("TC11K-16 blankToNull turns null and blank text into null and keeps other text")
    void blankToNullNormalisesFilters() {
        assertAll(
                () -> assertNull(StatisticsCalculator.blankToNull(null)),
                () -> assertNull(StatisticsCalculator.blankToNull("")),
                () -> assertNull(StatisticsCalculator.blankToNull("  ")),
                () -> assertEquals("X", StatisticsCalculator.blankToNull("X")));
    }
}
