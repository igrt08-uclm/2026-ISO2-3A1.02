package es.uclm.esi.iso2.server.statistics.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.contracts.IAuditStatisticsReadService;
import es.uclm.esi.iso2.common.access.domain.AuditActivitySummary;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentReadService;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.orders.contracts.IOrderStatisticsReadService;
import es.uclm.esi.iso2.common.patients.contracts.IPatientStatisticsReadService;
import es.uclm.esi.iso2.common.patients.domain.PatientCounts;
import es.uclm.esi.iso2.common.reports.contracts.IExecutionStatusReadService;
import es.uclm.esi.iso2.common.reports.domain.ExecutionStatistics;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IGlobalStatisticsService;
import es.uclm.esi.iso2.common.statistics.domain.GlobalStatisticsReport;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Generates the global statistics of the system (UC21, C9). The report is calculated on demand and it is not stored.
 * The requester must have {@code GENERATE_STATISTICS}; a denied attempt is registered as {@code ACCESS_DENIED}, and a
 * successful generation is registered as {@code GLOBAL_STATISTICS_GENERATED}, also when there is no activity. The
 * report does not use the waiting time or the occupancy (D100).
 */
public class GlobalStatisticsService implements IGlobalStatisticsService {
    private static final String GENERATE_STATISTICS = "GENERATE_STATISTICS";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String GENERATED = "GLOBAL_STATISTICS_GENERATED";
    private static final String LOGIN_OK = "LOGIN_OK";
    private static final String LOGIN_FAILED = "LOGIN_FAILED";
    private static final String UNKNOWN_ROLE = "UNKNOWN";

    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final IPatientStatisticsReadService patientReads;
    private final IOrderStatisticsReadService orderReads;
    private final IAppointmentReadService appointmentReads;
    private final IExecutionStatusReadService executionReads;
    private final IAuditStatisticsReadService auditReads;

    /**
     * Creates the service.
     *
     * @param roleManagementService checks the active user and its permissions
     * @param auditRecorder registers the denials and the generated statistics
     * @param patientReads counts the patients (C3)
     * @param orderReads counts the orders of the period (C4)
     * @param appointmentReads counts the appointments by status (C5)
     * @param executionReads counts the procedures and the validated reports (C7)
     * @param auditReads reads the audit entries of the period (C1)
     */
    public GlobalStatisticsService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
            IPatientStatisticsReadService patientReads, IOrderStatisticsReadService orderReads,
            IAppointmentReadService appointmentReads, IExecutionStatusReadService executionReads,
            IAuditStatisticsReadService auditReads) {
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.patientReads = patientReads;
        this.orderReads = orderReads;
        this.appointmentReads = appointmentReads;
        this.executionReads = executionReads;
        this.auditReads = auditReads;
    }

    /**
     * Returns the global statistics of the period. The permission is checked before the dates.
     *
     * @param requester the username of who asks; it needs {@code GENERATE_STATISTICS}
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @return the global statistics of the period
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_STATISTICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    @Override
    public GlobalStatisticsReport generateGlobalStatistics(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException {
        if (!roleManagementService.hasPermission(requester, GENERATE_STATISTICS)) {
            auditRecorder.register(requester, DENIED, GENERATE_STATISTICS);
            throw new AccessDeniedException(requester);
        }
        StatisticsCalculator.validatePeriod(fromDate, toDate);

        PatientCounts patients = patientReads.countPatients(requester);
        int orders = orderReads.countOrdersInPeriod(requester, fromDate, toDate);
        Map<AppointmentStatus, Integer> appointments =
                appointmentReads.countAppointmentsByStatus(requester, fromDate, toDate);
        ExecutionStatistics execution = executionReads.getExecutionStatistics(requester, fromDate, toDate);
        List<AuditActivitySummary> entries = auditReads.getAuditEntriesForStatistics(requester, fromDate, toDate);

        GlobalStatisticsReport report = new GlobalStatisticsReport(fromDate, toDate,
                patients.getActive(), patients.getInactive(), orders,
                allStatuses(appointments),
                execution.getPerformedProcedures(), execution.getValidatedReports(),
                countAction(entries, LOGIN_OK), countAction(entries, LOGIN_FAILED),
                actionsByRole(entries), actionsByType(entries));
        auditRecorder.register(requester, GENERATED, "PERIOD:" + fromDate + ".." + toDate);
        return report;
    }

    /**
     * Returns the appointments by status with every status present, zero included, in the order of the enum.
     *
     * @param counted the counts given by the appointment contract
     * @return the map with every status
     */
    private static Map<AppointmentStatus, Integer> allStatuses(Map<AppointmentStatus, Integer> counted) {
        Map<AppointmentStatus, Integer> all = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            all.put(status, counted.getOrDefault(status, 0));
        }
        return all;
    }

    /**
     * Counts the entries of the period with one action.
     *
     * @param entries the audit entries of the period
     * @param action the action to count
     * @return the number of entries with that action
     */
    private static int countAction(List<AuditActivitySummary> entries, String action) {
        return (int) entries.stream().filter(entry -> action.equals(entry.getAction())).count();
    }

    /**
     * Counts every entry under its action.
     *
     * @param entries the audit entries of the period
     * @return the counts by action, highest first and then by name
     */
    private static Map<String, Integer> actionsByType(List<AuditActivitySummary> entries) {
        return sortedByCount(entries.stream()
                .collect(Collectors.groupingBy(AuditActivitySummary::getAction,
                        Collectors.summingInt(entry -> 1))));
    }

    /**
     * Counts each entry once under each role of its author; an author without roles counts as UNKNOWN.
     *
     * @param entries the audit entries of the period
     * @return the counts by role, highest first and then by name
     */
    private static Map<String, Integer> actionsByRole(List<AuditActivitySummary> entries) {
        Map<String, Integer> counts = new HashMap<>();
        for (AuditActivitySummary entry : entries) {
            List<String> roles = entry.getAuthorRoles();
            if (roles == null || roles.isEmpty()) {
                counts.merge(UNKNOWN_ROLE, 1, Integer::sum);
            } else {
                for (String role : roles) {
                    counts.merge(role, 1, Integer::sum);
                }
            }
        }
        return sortedByCount(counts);
    }

    /**
     * Sorts a count map by its count, highest first, and then by its key.
     *
     * @param counts the counts to sort
     * @return an ordered copy of the counts
     */
    private static Map<String, Integer> sortedByCount(Map<String, Integer> counts) {
        Map<String, Integer> sorted = new LinkedHashMap<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
        return Collections.unmodifiableMap(sorted);
    }
}
