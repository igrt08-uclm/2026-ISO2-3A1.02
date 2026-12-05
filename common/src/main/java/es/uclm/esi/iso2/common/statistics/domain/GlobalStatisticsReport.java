package es.uclm.esi.iso2.common.statistics.domain;

import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The global statistics of the system for a period (UC21, C9). It is a view: it is built on demand and it is not
 * stored. The patients are the current counts; the other figures are counted in the period, both dates included.
 */
public class GlobalStatisticsReport {
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final int activePatients;
    private final int inactivePatients;
    private final int ordersCreated;
    private final Map<AppointmentStatus, Integer> appointmentsByStatus;
    private final int performedProcedures;
    private final int validatedReports;
    private final int logins;
    private final int failedLogins;
    private final Map<String, Integer> actionsByRole;
    private final Map<String, Integer> actionsByType;

    /**
     * Creates the report. The maps are copied and keep the order they are given in.
     *
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @param activePatients current number of active patients
     * @param inactivePatients current number of inactive patients
     * @param ordersCreated orders created in the period
     * @param appointmentsByStatus appointments of the period by status, with every status
     * @param performedProcedures procedures performed in the period
     * @param validatedReports reports validated in the period
     * @param logins successful logins in the period
     * @param failedLogins failed logins in the period
     * @param actionsByRole actions of the period counted once under each role of their author
     * @param actionsByType actions of the period counted by their type
     */
    public GlobalStatisticsReport(LocalDate fromDate, LocalDate toDate, int activePatients, int inactivePatients,
            int ordersCreated, Map<AppointmentStatus, Integer> appointmentsByStatus, int performedProcedures,
            int validatedReports, int logins, int failedLogins, Map<String, Integer> actionsByRole,
            Map<String, Integer> actionsByType) {
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.activePatients = activePatients;
        this.inactivePatients = inactivePatients;
        this.ordersCreated = ordersCreated;
        this.appointmentsByStatus = copy(appointmentsByStatus);
        this.performedProcedures = performedProcedures;
        this.validatedReports = validatedReports;
        this.logins = logins;
        this.failedLogins = failedLogins;
        this.actionsByRole = copy(actionsByRole);
        this.actionsByType = copy(actionsByType);
    }

    /**
     * Copies a map keeping its order, as an unmodifiable map.
     *
     * @param source the map to copy
     * @param <K> key type
     * @param <V> value type
     * @return an unmodifiable copy
     */
    private static <K, V> Map<K, V> copy(Map<K, V> source) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }

    /** Returns the first day of the period. */
    public LocalDate getFromDate() {
        return fromDate;
    }

    /** Returns the last day of the period. */
    public LocalDate getToDate() {
        return toDate;
    }

    /** Returns the current number of active patients. */
    public int getActivePatients() {
        return activePatients;
    }

    /** Returns the current number of inactive patients. */
    public int getInactivePatients() {
        return inactivePatients;
    }

    /** Returns the orders created in the period. */
    public int getOrdersCreated() {
        return ordersCreated;
    }

    /** Returns the appointments of the period by status, unmodifiable. */
    public Map<AppointmentStatus, Integer> getAppointmentsByStatus() {
        return appointmentsByStatus;
    }

    /** Returns the procedures performed in the period. */
    public int getPerformedProcedures() {
        return performedProcedures;
    }

    /** Returns the reports validated in the period. */
    public int getValidatedReports() {
        return validatedReports;
    }

    /** Returns the successful logins in the period. */
    public int getLogins() {
        return logins;
    }

    /** Returns the failed logins in the period. */
    public int getFailedLogins() {
        return failedLogins;
    }

    /** Returns the actions of the period by role, unmodifiable. */
    public Map<String, Integer> getActionsByRole() {
        return actionsByRole;
    }

    /** Returns the actions of the period by type, unmodifiable. */
    public Map<String, Integer> getActionsByType() {
        return actionsByType;
    }

    /**
     * Tells whether the period has any activity. The current patients do not count, because they are not per period.
     *
     * @return false when every count of the period is zero
     */
    public boolean hasActivity() {
        int appointments = appointmentsByStatus.values().stream().mapToInt(Integer::intValue).sum();
        return ordersCreated + appointments + performedProcedures + validatedReports + logins + failedLogins > 0
                || actionsByType.values().stream().anyMatch(count -> count > 0);
    }
}
