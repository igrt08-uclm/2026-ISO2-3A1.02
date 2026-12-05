package es.uclm.esi.iso2.common.statistics.domain;

import java.time.LocalDate;

/**
 * The own metrics of a physician for a period (UC11, C9). It is a view: it is built on demand and it is not stored.
 * It echoes the period and the optional test type used as filter.
 */
public class OwnMetricsReport {
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final String testTypeId;
    private final int orderCount;
    private final WaitingTimeSummary waitingTime;
    private final long bookedMinutes;
    private final long offeredMinutes;
    private final Double resourceUtilisationPercent;
    private final int eligibleFollowUpNeeds;
    private final int executedFollowUpNeeds;
    private final Double followUpAdherencePercent;

    /**
     * Creates the report.
     *
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @param testTypeId test type used as filter, or null for all test types
     * @param orderCount number of orders of the requester in the period
     * @param waitingTime waiting-time summary
     * @param bookedMinutes minutes booked in the appointments of the orders
     * @param offeredMinutes minutes offered by the rooms of those appointments
     * @param resourceUtilisationPercent booked minutes over offered minutes, null without offered minutes
     * @param eligibleFollowUpNeeds follow-up needs due in the period and not cancelled
     * @param executedFollowUpNeeds eligible needs with an executed appointment
     * @param followUpAdherencePercent executed needs over eligible needs, null without eligible needs
     */
    public OwnMetricsReport(LocalDate fromDate, LocalDate toDate, String testTypeId, int orderCount,
            WaitingTimeSummary waitingTime, long bookedMinutes, long offeredMinutes,
            Double resourceUtilisationPercent, int eligibleFollowUpNeeds, int executedFollowUpNeeds,
            Double followUpAdherencePercent) {
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.testTypeId = testTypeId;
        this.orderCount = orderCount;
        this.waitingTime = waitingTime;
        this.bookedMinutes = bookedMinutes;
        this.offeredMinutes = offeredMinutes;
        this.resourceUtilisationPercent = resourceUtilisationPercent;
        this.eligibleFollowUpNeeds = eligibleFollowUpNeeds;
        this.executedFollowUpNeeds = executedFollowUpNeeds;
        this.followUpAdherencePercent = followUpAdherencePercent;
    }

    /** Returns the first day of the period. */
    public LocalDate getFromDate() {
        return fromDate;
    }

    /** Returns the last day of the period. */
    public LocalDate getToDate() {
        return toDate;
    }

    /** Returns the test type used as filter, or null for all test types. */
    public String getTestTypeId() {
        return testTypeId;
    }

    /** Returns the number of orders in the period. */
    public int getOrderCount() {
        return orderCount;
    }

    /** Returns the waiting-time summary. */
    public WaitingTimeSummary getWaitingTime() {
        return waitingTime;
    }

    /** Returns the minutes booked. */
    public long getBookedMinutes() {
        return bookedMinutes;
    }

    /** Returns the minutes offered by the rooms. */
    public long getOfferedMinutes() {
        return offeredMinutes;
    }

    /** Returns the resource utilisation in percent, or null when not available. */
    public Double getResourceUtilisationPercent() {
        return resourceUtilisationPercent;
    }

    /** Returns the number of eligible follow-up needs. */
    public int getEligibleFollowUpNeeds() {
        return eligibleFollowUpNeeds;
    }

    /** Returns the number of eligible needs with an executed appointment. */
    public int getExecutedFollowUpNeeds() {
        return executedFollowUpNeeds;
    }

    /** Returns the follow-up adherence in percent, or null when not available. */
    public Double getFollowUpAdherencePercent() {
        return followUpAdherencePercent;
    }
}
