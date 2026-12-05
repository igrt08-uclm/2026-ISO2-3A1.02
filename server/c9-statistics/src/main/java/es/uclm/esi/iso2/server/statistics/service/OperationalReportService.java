package es.uclm.esi.iso2.server.statistics.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentReadService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.orders.contracts.IOrderStatisticsReadService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IOperationalReportService;
import es.uclm.esi.iso2.common.statistics.domain.OperationalReport;
import es.uclm.esi.iso2.common.statistics.domain.RoomOccupancyEntry;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Generates the operational report of the appointments of a period (UC16, C9). The report is calculated on demand and
 * it is not stored. The requester must have {@code GENERATE_REPORTS}; a denied attempt is registered as
 * {@code ACCESS_DENIED}, and a successful generation is registered as {@code OPERATIONAL_REPORT_GENERATED}, also when
 * the report is empty.
 */
public class OperationalReportService implements IOperationalReportService {
    private static final String GENERATE_REPORTS = "GENERATE_REPORTS";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String GENERATED = "OPERATIONAL_REPORT_GENERATED";
    private static final Set<AppointmentStatus> COUNTED_STATES =
            EnumSet.of(AppointmentStatus.BOOKED, AppointmentStatus.RESCHEDULED, AppointmentStatus.EXECUTED);

    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final IOrderStatisticsReadService orderReads;
    private final IAppointmentReadService appointmentReads;
    private final ISystemParameterService systemParameters;

    /**
     * Creates the service.
     *
     * @param roleManagementService checks the active user and its permissions
     * @param auditRecorder registers the denials and the generated reports
     * @param orderReads reads the orders of the appointments (C4)
     * @param appointmentReads reads the appointments of the period (C5)
     * @param systemParameters reads the schedules and the test types (C2)
     */
    public OperationalReportService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
            IOrderStatisticsReadService orderReads, IAppointmentReadService appointmentReads,
            ISystemParameterService systemParameters) {
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.orderReads = orderReads;
        this.appointmentReads = appointmentReads;
        this.systemParameters = systemParameters;
    }

    /**
     * Generates the operational report of the period. The permission is checked before the dates.
     *
     * @param requester the username of who asks; it needs {@code GENERATE_REPORTS}
     * @param fromDate first day of the period, included
     * @param toDate last day of the period, included
     * @param testTypeId test type used as filter, or null
     * @param room room used as filter, or null
     * @return the operational report of the period
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_REPORTS}
     * @throws ValidationException if a date is missing or {@code toDate} is before {@code fromDate}
     */
    @Override
    public OperationalReport generateOperationalReport(String requester, LocalDate fromDate, LocalDate toDate,
            String testTypeId, String room) throws AccessDeniedException, ValidationException {
        if (!roleManagementService.hasPermission(requester, GENERATE_REPORTS)) {
            auditRecorder.register(requester, DENIED, GENERATE_REPORTS);
            throw new AccessDeniedException(requester);
        }
        StatisticsCalculator.validatePeriod(fromDate, toDate);
        String typeFilter = StatisticsCalculator.blankToNull(testTypeId);
        String roomFilter = StatisticsCalculator.blankToNull(room);
        List<Appointment> appointments =
                appointmentReads.findAppointmentsInPeriod(requester, fromDate, toDate, typeFilter, roomFilter);
        OperationalReport report = appointments.isEmpty()
                ? emptyReport(fromDate, toDate, typeFilter, roomFilter)
                : buildReport(requester, appointments, fromDate, toDate, typeFilter, roomFilter);
        auditRecorder.register(requester, GENERATED, "PERIOD:" + fromDate + ".." + toDate);
        return report;
    }

    /**
     * Returns the report of a period without appointments: zero counts, an empty room list and unavailable figures.
     *
     * @param fromDate first day of the period
     * @param toDate last day of the period
     * @param typeFilter test type used as filter, or null
     * @param roomFilter room used as filter, or null
     * @return the empty report
     */
    private static OperationalReport emptyReport(LocalDate fromDate, LocalDate toDate, String typeFilter,
            String roomFilter) {
        return new OperationalReport(fromDate, toDate, typeFilter, roomFilter, 0, 0, null, 0L, 0L, null,
                List.of(), StatisticsCalculator.summarize(List.of()));
    }

    /**
     * Builds the report of the appointments of the period: cancellations, waiting time and occupancy per room.
     *
     * @param requester the username who asks
     * @param appointments the appointments of every state in the period
     * @param fromDate first day of the period
     * @param toDate last day of the period
     * @param typeFilter test type used as filter, or null
     * @param roomFilter room used as filter, or null
     * @return the report
     * @throws AccessDeniedException if a read is not allowed
     * @throws ValidationException if the orders cannot be read with the need IDs
     */
    private OperationalReport buildReport(String requester, List<Appointment> appointments, LocalDate fromDate,
            LocalDate toDate, String typeFilter, String roomFilter) throws AccessDeniedException, ValidationException {
        List<Appointment> counted = appointments.stream()
                .filter(appointment -> COUNTED_STATES.contains(appointment.getStatus()))
                .toList();
        int cancelled = appointments.size() - counted.size();
        List<Schedule> schedules = systemParameters.getSchedules(requester);

        Map<String, Long> bookedByRoom = new HashMap<>();
        for (Appointment appointment : counted) {
            bookedByRoom.merge(appointment.getRoom(), StatisticsCalculator.bookedMinutes(appointment), Long::sum);
        }
        List<RoomOccupancyEntry> entries = new ArrayList<>();
        long totalBooked = 0L;
        long totalOffered = 0L;
        for (String room : targetRooms(requester, appointments, typeFilter, roomFilter)) {
            long booked = bookedByRoom.getOrDefault(room, 0L);
            long offered = StatisticsCalculator.offeredMinutes(schedules, Set.of(room), fromDate, toDate);
            entries.add(new RoomOccupancyEntry(room, booked, offered, StatisticsCalculator.percent(booked, offered)));
            totalBooked += booked;
            totalOffered += offered;
        }

        return new OperationalReport(fromDate, toDate, typeFilter, roomFilter, appointments.size(), cancelled,
                StatisticsCalculator.percent(cancelled, appointments.size()), totalBooked, totalOffered,
                StatisticsCalculator.percent(totalBooked, totalOffered), entries,
                StatisticsCalculator.summarize(waitingSamples(requester, counted)));
    }

    /**
     * Returns the rooms of the report, sorted alphabetically. With a room filter only that room counts. Otherwise the
     * rooms are those of the appointments plus the room of the test type (type filter) or the rooms with active
     * schedules (no filter).
     *
     * @param requester the username who asks
     * @param appointments the appointments of the period
     * @param typeFilter test type used as filter, or null
     * @param roomFilter room used as filter, or null
     * @return the rooms to report
     * @throws AccessDeniedException if the test types or the schedules cannot be read
     */
    private Set<String> targetRooms(String requester, List<Appointment> appointments, String typeFilter,
            String roomFilter) throws AccessDeniedException {
        Set<String> rooms = new TreeSet<>();
        if (roomFilter != null) {
            rooms.add(roomFilter);
            return rooms;
        }
        appointments.stream().map(Appointment::getRoom).filter(Objects::nonNull).forEach(rooms::add);
        if (typeFilter != null) {
            roomOfTestType(requester, typeFilter).ifPresent(rooms::add);
        } else {
            systemParameters.getSchedules(requester).stream()
                    .filter(Schedule::isActive)
                    .map(Schedule::getResource)
                    .forEach(rooms::add);
        }
        return rooms;
    }

    /**
     * Returns the room of a test type when the test type exists and has a room.
     *
     * @param requester the username who asks
     * @param testTypeId the id of the test type
     * @return the room, or empty when the test type does not exist or has no room
     * @throws AccessDeniedException if the requester cannot read the test types
     */
    private Optional<String> roomOfTestType(String requester, String testTypeId) throws AccessDeniedException {
        try {
            return Optional.ofNullable(systemParameters.getTestType(requester, testTypeId).getRoom());
        } catch (ValidationException notFound) {
            return Optional.empty();
        }
    }

    /**
     * Collects the waiting-time samples of the counted appointments whose order can be found.
     *
     * @param requester the username who asks
     * @param counted the appointments in state BOOKED, RESCHEDULED or EXECUTED
     * @return the waiting times in days; empty when there are no appointments
     * @throws AccessDeniedException if the orders cannot be read
     * @throws ValidationException if the orders cannot be read with the need IDs
     */
    private List<Long> waitingSamples(String requester, List<Appointment> counted)
            throws AccessDeniedException, ValidationException {
        List<Long> samples = new ArrayList<>();
        if (counted.isEmpty()) {
            return samples;
        }
        Collection<String> needIds = counted.stream().map(Appointment::getNeedId).distinct().toList();
        Map<String, ClinicalOrder> orders = orderReads.getOrdersByNeedIds(requester, needIds);
        for (Appointment appointment : counted) {
            ClinicalOrder order = orders.get(appointment.getNeedId());
            if (order != null) {
                samples.add(StatisticsCalculator.waitingDays(order.getCreationDate(), appointment.getStart()));
            }
        }
        return samples;
    }
}
