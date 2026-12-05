package es.uclm.esi.iso2.server.statistics.service;

import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.domain.WaitingTimeSummary;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Shared calculations of the C9 statistics: waiting time, booked and offered minutes and percentages. It is used by
 * UC11 and UC16 and it is package-private, so only the services of this package can call it.
 */
final class StatisticsCalculator {
    private static final String PERIOD_REQUIRED = "The period is required.";
    private static final String END_BEFORE_START = "The end date cannot be before the start date.";

    /** Prevents instances: all the methods are static. */
    private StatisticsCalculator() {
    }

    /**
     * Returns the waiting time in days between the order and the appointment. It is never negative.
     *
     * @param orderCreation date when the order was created
     * @param appointmentStart start of the appointment
     * @return the days between both dates, or zero when the appointment is before the order
     */
    static long waitingDays(LocalDate orderCreation, LocalDateTime appointmentStart) {
        return Math.max(0L, ChronoUnit.DAYS.between(orderCreation, appointmentStart.toLocalDate()));
    }

    /**
     * Builds the waiting-time summary of a list of samples.
     *
     * @param samples waiting times in days
     * @return the summary; with no samples the three figures are null
     */
    static WaitingTimeSummary summarize(List<Long> samples) {
        if (samples.isEmpty()) {
            return new WaitingTimeSummary(0, null, null, null);
        }
        double average = samples.stream().mapToLong(Long::longValue).average().orElse(0.0);
        long min = samples.stream().mapToLong(Long::longValue).min().orElse(0L);
        long max = samples.stream().mapToLong(Long::longValue).max().orElse(0L);
        return new WaitingTimeSummary(samples.size(), average, min, max);
    }

    /**
     * Returns the minutes booked by an appointment.
     *
     * @param appointment the appointment, in state BOOKED, RESCHEDULED or EXECUTED
     * @return the minutes between its start and its end
     */
    static long bookedMinutes(Appointment appointment) {
        return Duration.between(appointment.getStart(), appointment.getEnd()).toMinutes();
    }

    /**
     * Returns the minutes offered by the active schedules of the given rooms. Each schedule adds its positive duration
     * on every date of the period that matches its days of the week; both dates are included.
     *
     * @param schedules all the schedules of the system
     * @param rooms rooms whose schedules count
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @return the offered minutes
     */
    static long offeredMinutes(List<Schedule> schedules, Collection<String> rooms, LocalDate fromDate,
            LocalDate toDate) {
        long total = 0L;
        for (Schedule schedule : schedules) {
            if (!schedule.isActive() || !rooms.contains(schedule.getResource())) {
                continue;
            }
            long dailyMinutes = Math.max(0L,
                    Duration.between(schedule.getStartTime(), schedule.getEndTime()).toMinutes());
            total += dailyMinutes * countMatchingDays(schedule.getDaysOfWeek(), fromDate, toDate);
        }
        return total;
    }

    /**
     * Counts the dates of the period whose day of the week is in the given set.
     *
     * @param days days of the week of a schedule
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @return the number of matching dates
     */
    private static long countMatchingDays(Set<DayOfWeek> days, LocalDate fromDate, LocalDate toDate) {
        long count = 0L;
        for (LocalDate date = fromDate; !date.isAfter(toDate); date = date.plusDays(1)) {
            if (days.contains(date.getDayOfWeek())) {
                count++;
            }
        }
        return count;
    }

    /**
     * Checks that both dates of a period are present and that the period is not reversed.
     *
     * @param fromDate first day of the period
     * @param toDate last day of the period
     * @throws ValidationException if a date is missing or the end is before the start
     */
    static void validatePeriod(LocalDate fromDate, LocalDate toDate) throws ValidationException {
        if (fromDate == null || toDate == null) {
            throw new ValidationException(List.of(PERIOD_REQUIRED));
        }
        if (toDate.isBefore(fromDate)) {
            throw new ValidationException(List.of(END_BEFORE_START));
        }
    }

    /**
     * Returns the optional filter as null when it is missing or blank.
     *
     * @param value the optional filter
     * @return the value, or null when it is null or blank
     */
    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /**
     * Calculates a percentage as {@code numerator * 100.0 / denominator}.
     *
     * @param numerator the part
     * @param denominator the whole
     * @return the percentage, or null when the denominator is zero
     */
    static Double percent(long numerator, long denominator) {
        if (denominator <= 0L) {
            return null;
        }
        return numerator * 100.0 / denominator;
    }
}
