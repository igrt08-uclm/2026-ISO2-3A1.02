package es.uclm.esi.iso2.server.orders.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentReadService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.contracts.IOrderTrackingService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderFulfilmentStatus;
import es.uclm.esi.iso2.common.orders.domain.OrderTrackingEntry;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.reports.contracts.IExecutionStatusReadService;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.orders.persistence.IClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.ISchedulingNeedRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Lets a physician track the own orders (UC08, C4 1.2.0). Read-only: it never books, moves or cancels an appointment.
 * Only {@code ORDER_PROCEDURES} is needed; the reads of C5 and C7 are done through their read contracts.
 */
public class OrderTrackingService implements IOrderTrackingService {
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String DENIED = "ORDER_ACCESS_DENIED";
    private static final String OWN_ORDERS_ACCESSED = "OWN_ORDERS_ACCESSED";
    private static final String EXECUTION_SCHEDULES_ACCESSED = "EXECUTION_SCHEDULES_ACCESSED";
    private static final int SCHEDULE_DAYS = 30;

    private final IClinicalOrderRepository orders;
    private final ISchedulingNeedRepository needs;
    private final IAppointmentReadService appointments;
    private final IExecutionStatusReadService reports;
    private final IPatientService patients;
    private final ISystemParameterService parameters;
    private final IAppointmentService schedules;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param orders the repository of the clinical orders
     * @param needs the repository of the scheduling needs
     * @param appointments the C5 read contract for the active appointment of a need
     * @param reports the C7 read contract for the report state of an appointment
     * @param patients the C3 service, for the patient name
     * @param parameters the C2 service, for the test type name
     * @param roleManagementService the C1 service, for the permission check
     * @param schedules the C5 service, for the free slots of the next 30 days
     * @param auditRecorder the audit log
     * @param clock the clock, for today's date
     */
    public OrderTrackingService(IClinicalOrderRepository orders, ISchedulingNeedRepository needs,
            IAppointmentReadService appointments, IExecutionStatusReadService reports, IPatientService patients,
            ISystemParameterService parameters, IAppointmentService schedules,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder, Clock clock) {
        this.orders = orders;
        this.needs = needs;
        this.appointments = appointments;
        this.reports = reports;
        this.patients = patients;
        this.parameters = parameters;
        this.schedules = schedules;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    @Override
    public List<OrderTrackingEntry> getOwnOrders(String requester) throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        List<OrderTrackingEntry> entries = new ArrayList<>();
        for (ClinicalOrder order : orders.findByRequester(requester)) {
            entries.addAll(entriesOf(requester, order));
        }
        // newest order first, then the nearest due date; the sort is stable, so ties keep the repository order
        entries.sort(Comparator.comparing(OrderTrackingEntry::getCreationDate, Comparator.reverseOrder())
                .thenComparing(OrderTrackingEntry::getDueDate));
        auditRecorder.register(requester, OWN_ORDERS_ACCESSED, "USER:" + requester);
        return entries;
    }

    @Override
    public List<TimeSlot> getExecutionSchedules(String requester, String orderId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        ClinicalOrder order = orderOfRequester(requester, orderId);
        TestType testType = parameters.getTestType(requester, order.getTestTypeId());
        if (!testType.isActive()) {
            throw new ValidationException(List.of(
                    "This test type is no longer active; no execution schedules are available."));
        }
        LocalDate today = LocalDate.now(clock);
        List<TimeSlot> slots = schedules.getFreeSlots(requester, order.getTestTypeId(), today,
                today.plusDays(SCHEDULE_DAYS));
        auditRecorder.register(requester, EXECUTION_SCHEDULES_ACCESSED, "ORDER:" + orderId);
        return slots;
    }

    private ClinicalOrder orderOfRequester(String requester, String orderId) throws ValidationException {
        ClinicalOrder order = orderId == null || orderId.isBlank() ? null : orders.findById(orderId);
        if (order == null || !requester.equals(order.getRequester())) {
            // The same message for a missing and a foreign order, so that nothing is disclosed.
            throw new ValidationException(List.of("Order not found."));
        }
        return order;
    }

    private List<OrderTrackingEntry> entriesOf(String requester, ClinicalOrder order)
            throws AccessDeniedException, ValidationException {
        Patient patient = patients.getPatient(requester, order.getPatientId());
        String testTypeName = testTypeNameOf(requester, order.getTestTypeId());
        List<OrderTrackingEntry> entries = new ArrayList<>();
        for (SchedulingNeed need : needs.findByOrderId(order.getOrderId())) {
            entries.add(entryOf(requester, order, patient, testTypeName, need));
        }
        return entries;
    }

    private OrderTrackingEntry entryOf(String requester, ClinicalOrder order, Patient patient, String testTypeName,
            SchedulingNeed need) throws AccessDeniedException, ValidationException {
        Appointment appointment = null;
        OrderFulfilmentStatus status = OrderFulfilmentStatus.CANCELLED;
        if (need.getStatus() == SchedulingNeedStatus.PENDING) {
            status = OrderFulfilmentStatus.PENDING_SCHEDULING;
        } else if (need.getStatus() == SchedulingNeedStatus.BOOKED) {
            Optional<Appointment> active = appointments.findActiveAppointmentByNeed(requester, need.getNeedId());
            status = OrderFulfilmentStatus.PENDING_SCHEDULING;
            if (active.isPresent()) {
                appointment = active.get();
                status = statusOf(requester, appointment);
            }
        }
        LocalDateTime start = appointment == null ? null : appointment.getStart();
        return new OrderTrackingEntry(order.getOrderId(), need.getNeedId(), order.getPatientId(),
                patient.getFullName(), order.getTestTypeId(), testTypeName, order.getCreationDate(),
                need.getDueDate(), status, start);
    }

    private OrderFulfilmentStatus statusOf(String requester, Appointment appointment)
            throws AccessDeniedException, ValidationException {
        if (appointment.getStatus() == AppointmentStatus.EXECUTED) {
            Optional<ReportStatus> report = reports.getReportStatusByAppointment(requester,
                    appointment.getAppointmentId());
            return report.filter(ReportStatus.VALIDATED::equals).isPresent()
                    ? OrderFulfilmentStatus.REPORT_VALIDATED
                    : OrderFulfilmentStatus.EXECUTED;
        }
        if (appointment.getStatus() == AppointmentStatus.BOOKED
                || appointment.getStatus() == AppointmentStatus.RESCHEDULED) {
            return OrderFulfilmentStatus.BOOKED;
        }
        return OrderFulfilmentStatus.PENDING_SCHEDULING;
    }

    private String testTypeNameOf(String requester, String testTypeId) throws AccessDeniedException {
        try {
            TestType testType = parameters.getTestType(requester, testTypeId);
            return testType.getName();
        } catch (ValidationException e) {
            // The design keeps the row with an empty name when the test type cannot be read.
            return "";
        }
    }

    private void checkPermission(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, ORDER_PROCEDURES)) {
            auditRecorder.register(requester, DENIED, ORDER_PROCEDURES);
            throw new AccessDeniedException(requester);
        }
    }
}
