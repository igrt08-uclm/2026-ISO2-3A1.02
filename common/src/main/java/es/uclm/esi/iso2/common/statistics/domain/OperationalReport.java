package es.uclm.esi.iso2.common.statistics.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * The operational report of the appointments of a period (UC16, C9). It is a view: it is built on demand and it is not
 * stored. It echoes the period and the optional test type and room filters.
 */
public class OperationalReport {
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final String testTypeId;
    private final String roomFilter;
    private final int totalAppointments;
    private final int cancelledAppointments;
    private final Double cancellationRatePercent;
    private final long totalBookedMinutes;
    private final long totalOfferedMinutes;
    private final Double totalOccupancyPercent;
    private final List<RoomOccupancyEntry> roomOccupancies;
    private final WaitingTimeSummary waitingTime;

    /**
     * Creates the report. The list of rooms is copied, so the report cannot be changed from outside.
     *
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @param testTypeId test type used as filter, or null
     * @param roomFilter room used as filter, or null
     * @param totalAppointments number of appointments of every state in the period
     * @param cancelledAppointments number of cancelled appointments
     * @param cancellationRatePercent cancelled over total appointments, null without appointments
     * @param totalBookedMinutes minutes booked in all the rooms
     * @param totalOfferedMinutes minutes offered by all the rooms
     * @param totalOccupancyPercent total booked over total offered minutes, null without offered minutes
     * @param roomOccupancies occupancy of each room
     * @param waitingTime waiting-time summary
     */
    public OperationalReport(LocalDate fromDate, LocalDate toDate, String testTypeId, String roomFilter,
            int totalAppointments, int cancelledAppointments, Double cancellationRatePercent,
            long totalBookedMinutes, long totalOfferedMinutes, Double totalOccupancyPercent,
            List<RoomOccupancyEntry> roomOccupancies, WaitingTimeSummary waitingTime) {
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.testTypeId = testTypeId;
        this.roomFilter = roomFilter;
        this.totalAppointments = totalAppointments;
        this.cancelledAppointments = cancelledAppointments;
        this.cancellationRatePercent = cancellationRatePercent;
        this.totalBookedMinutes = totalBookedMinutes;
        this.totalOfferedMinutes = totalOfferedMinutes;
        this.totalOccupancyPercent = totalOccupancyPercent;
        this.roomOccupancies = List.copyOf(roomOccupancies);
        this.waitingTime = waitingTime;
    }

    /** Returns the first day of the period. */
    public LocalDate getFromDate() {
        return fromDate;
    }

    /** Returns the last day of the period. */
    public LocalDate getToDate() {
        return toDate;
    }

    /** Returns the test type used as filter, or null. */
    public String getTestTypeId() {
        return testTypeId;
    }

    /** Returns the room used as filter, or null. */
    public String getRoomFilter() {
        return roomFilter;
    }

    /** Returns the number of appointments of every state in the period. */
    public int getTotalAppointments() {
        return totalAppointments;
    }

    /** Returns the number of cancelled appointments. */
    public int getCancelledAppointments() {
        return cancelledAppointments;
    }

    /** Returns the cancellation rate in percent, or null when not available. */
    public Double getCancellationRatePercent() {
        return cancellationRatePercent;
    }

    /** Returns the minutes booked in all the rooms. */
    public long getTotalBookedMinutes() {
        return totalBookedMinutes;
    }

    /** Returns the minutes offered by all the rooms. */
    public long getTotalOfferedMinutes() {
        return totalOfferedMinutes;
    }

    /** Returns the total occupancy in percent, or null when not available. */
    public Double getTotalOccupancyPercent() {
        return totalOccupancyPercent;
    }

    /** Returns an unmodifiable list with the occupancy of each room. */
    public List<RoomOccupancyEntry> getRoomOccupancies() {
        return roomOccupancies;
    }

    /** Returns the waiting-time summary. */
    public WaitingTimeSummary getWaitingTime() {
        return waitingTime;
    }
}
