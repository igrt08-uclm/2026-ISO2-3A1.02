package es.uclm.esi.iso2.server.statistics.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentReadService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.orders.contracts.IOrderStatisticsReadService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderWithNeeds;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IOwnMetricsService;
import es.uclm.esi.iso2.common.statistics.domain.OwnMetricsReport;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Calculates the own metrics of a physician (UC11, C9). The report is calculated on demand and it is not stored. The
 * requester must have {@code CONSULT_OWN_METRICS}; a denied attempt is registered as {@code ACCESS_DENIED}, and a
 * successful consultation is registered as {@code OWN_METRICS_CONSULTED}, also when the report is empty.
 */
public class OwnMetricsService implements IOwnMetricsService {
    private static final String CONSULT_OWN_METRICS = "CONSULT_OWN_METRICS";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String CONSULTED = "OWN_METRICS_CONSULTED";
    private static final String PERIOD_REQUIRED = "The period is required.";
    private static final String END_BEFORE_START = "The end date cannot be before the start date.";
    private static final Set<AppointmentStatus> COUNTED_STATES =
            EnumSet.of(AppointmentStatus.BOOKED, AppointmentStatus.RESCHEDULED, AppointmentStatus.EXECUTED);

    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final IOrderStatisticsReadService orderReads;
    private final IAppointmentReadService appointmentReads;
    private final ISystemParameterService systemParameters;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param roleManagementService checks the active user and its permissions
     * @param auditRecorder registers the denials and the consultations
     * @param orderReads reads the orders of the requester (C4)
     * @param appointmentReads reads the appointments of the orders (C5)
     * @param systemParameters reads the schedules and the test types (C2)
     * @param clock gives today, to know which follow-up needs are due
     */
    public OwnMetricsService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
            IOrderStatisticsReadService orderReads, IAppointmentReadService appointmentReads,
            ISystemParameterService systemParameters, Clock clock) {
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.orderReads = orderReads;
        this.appointmentReads = appointmentReads;
        this.systemParameters = systemParameters;
        this.clock = clock;
    }

    /**
     * Returns the own metrics of the requester for the period. The permission is checked before the dates.
     *
     * @param requester the username of who asks; it needs {@code CONSULT_OWN_METRICS}
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @param testTypeId test type used as filter, or null for all test types
     * @return the own metrics of the period
     * @throws AccessDeniedException if the requester is not an active user with {@code CONSULT_OWN_METRICS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    @Override
    public OwnMetricsReport getOwnMetrics(String requester, LocalDate fromDate, LocalDate toDate, String testTypeId)
            throws AccessDeniedException, ValidationException {
        if (!roleManagementService.hasPermission(requester, CONSULT_OWN_METRICS)) {
            auditRecorder.register(requester, DENIED, CONSULT_OWN_METRICS);
            throw new AccessDeniedException(requester);
        }
        validatePeriod(fromDate, toDate);
        String filter = blankToNull(testTypeId);
        List<OrderWithNeeds> orders = orderReads.getOwnOrdersInPeriod(requester, fromDate, toDate, filter);
        OwnMetricsReport report = orders.isEmpty()
                ? emptyReport(fromDate, toDate, filter)
                : buildReport(requester, orders, fromDate, toDate, filter);
        auditRecorder.register(requester, CONSULTED, "USER:" + requester);
        return report;
    }

    /**
     * Checks that both dates are present and that the period is not reversed.
     *
     * @param fromDate first day of the period
     * @param toDate last day of the period
     * @throws ValidationException if a date is missing or the end is before the start
     */
    private static void validatePeriod(LocalDate fromDate, LocalDate toDate) throws ValidationException {
        if (fromDate == null || toDate == null) {
            throw new ValidationException(List.of(PERIOD_REQUIRED));
        }
        if (toDate.isBefore(fromDate)) {
            throw new ValidationException(List.of(END_BEFORE_START));
        }
    }

    /**
     * Returns the report of a requester without orders in the period: zero counts and unavailable figures.
     *
     * @param fromDate first day of the period
     * @param toDate last day of the period
     * @param filter test type used as filter, or null
     * @return the empty report
     */
    private static OwnMetricsReport emptyReport(LocalDate fromDate, LocalDate toDate, String filter) {
        return new OwnMetricsReport(fromDate, toDate, filter, 0, StatisticsCalculator.summarize(List.of()),
                0L, 0L, null, 0, 0, null);
    }

    /**
     * Builds the report of the orders of the period: waiting time, utilisation and follow-up adherence.
     *
     * @param requester the username who asks
     * @param orders the orders of the requester in the period, with their needs
     * @param fromDate first day of the period
     * @param toDate last day of the period
     * @param filter test type used as filter, or null
     * @return the report
     * @throws AccessDeniedException if the schedules or the appointments cannot be read
     * @throws ValidationException if the appointments cannot be read with the given need IDs
     */
    private OwnMetricsReport buildReport(String requester, List<OrderWithNeeds> orders, LocalDate fromDate,
            LocalDate toDate, String filter) throws AccessDeniedException, ValidationException {
        Map<String, ClinicalOrder> orderByNeed = new HashMap<>();
        List<String> needIds = new ArrayList<>();
        for (OrderWithNeeds item : orders) {
            for (SchedulingNeed need : item.getNeeds()) {
                orderByNeed.put(need.getNeedId(), item.getOrder());
                needIds.add(need.getNeedId());
            }
        }
        List<Appointment> appointments = appointmentReads.findAppointmentsByNeedIds(requester, needIds).stream()
                .filter(appointment -> COUNTED_STATES.contains(appointment.getStatus()))
                .toList();

        List<Long> samples = new ArrayList<>();
        long booked = 0L;
        Set<String> rooms = new HashSet<>();
        Set<String> executedNeeds = new HashSet<>();
        for (Appointment appointment : appointments) {
            booked += StatisticsCalculator.bookedMinutes(appointment);
            rooms.add(appointment.getRoom());
            ClinicalOrder order = orderByNeed.get(appointment.getNeedId());
            if (order != null) {
                samples.add(StatisticsCalculator.waitingDays(order.getCreationDate(), appointment.getStart()));
            }
            if (appointment.getStatus() == AppointmentStatus.EXECUTED) {
                executedNeeds.add(appointment.getNeedId());
            }
        }
        long offered = rooms.isEmpty() ? 0L
                : StatisticsCalculator.offeredMinutes(systemParameters.getSchedules(requester), rooms,
                        fromDate, toDate);

        Set<String> eligibleNeeds = eligibleFollowUpNeeds(orders, fromDate, toDate);
        long executed = eligibleNeeds.stream().filter(executedNeeds::contains).count();

        return new OwnMetricsReport(fromDate, toDate, filter, orders.size(),
                StatisticsCalculator.summarize(samples), booked, offered,
                StatisticsCalculator.percent(booked, offered),
                eligibleNeeds.size(), (int) executed,
                StatisticsCalculator.percent(executed, eligibleNeeds.size()));
    }

    /**
     * Returns the follow-up needs that count for adherence: needs of follow-up orders, not cancelled, due in the period
     * and on or before today.
     *
     * @param orders the orders of the requester in the period
     * @param fromDate first day of the period
     * @param toDate last day of the period
     * @return the need IDs that count
     */
    private Set<String> eligibleFollowUpNeeds(List<OrderWithNeeds> orders, LocalDate fromDate, LocalDate toDate) {
        LocalDate today = LocalDate.now(clock);
        Set<String> eligible = new HashSet<>();
        for (OrderWithNeeds item : orders) {
            if (!(item.getOrder() instanceof FollowUpOrder)) {
                continue;
            }
            for (SchedulingNeed need : item.getNeeds()) {
                LocalDate due = need.getDueDate();
                if (need.getStatus() != SchedulingNeedStatus.CANCELLED && !due.isBefore(fromDate)
                        && !due.isAfter(toDate) && !due.isAfter(today)) {
                    eligible.add(need.getNeedId());
                }
            }
        }
        return eligible;
    }

    /**
     * Returns the filter as null when it is missing or blank.
     *
     * @param value the optional filter
     * @return the value, or null when it is null or blank
     */
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
