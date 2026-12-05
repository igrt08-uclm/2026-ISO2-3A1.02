package es.uclm.esi.iso2.common.statistics.domain;

/**
 * Waiting time between the order and the appointment, in days (UC11 and UC16, C9). It is a view: it is built when a
 * report is generated and it is not stored. With no samples the three figures are null.
 */
public class WaitingTimeSummary {
    private final int sampleCount;
    private final Double averageDays;
    private final Long minDays;
    private final Long maxDays;

    /**
     * Creates the summary.
     *
     * @param sampleCount number of waiting-time samples
     * @param averageDays mean waiting time in days, null without samples
     * @param minDays shortest waiting time in days, null without samples
     * @param maxDays longest waiting time in days, null without samples
     */
    public WaitingTimeSummary(int sampleCount, Double averageDays, Long minDays, Long maxDays) {
        this.sampleCount = sampleCount;
        this.averageDays = averageDays;
        this.minDays = minDays;
        this.maxDays = maxDays;
    }

    /** Returns the number of waiting-time samples. */
    public int getSampleCount() {
        return sampleCount;
    }

    /** Returns the mean waiting time in days, or null without samples. */
    public Double getAverageDays() {
        return averageDays;
    }

    /** Returns the shortest waiting time in days, or null without samples. */
    public Long getMinDays() {
        return minDays;
    }

    /** Returns the longest waiting time in days, or null without samples. */
    public Long getMaxDays() {
        return maxDays;
    }

    /**
     * Tells whether there is at least one sample, so the figures can be shown.
     *
     * @return true when the sample count is greater than zero
     */
    public boolean isAvailable() {
        return sampleCount > 0;
    }
}
