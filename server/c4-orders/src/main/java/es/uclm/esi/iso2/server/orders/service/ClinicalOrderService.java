package es.uclm.esi.iso2.server.orders.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.Priority;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.contracts.IClinicalOrderService;
import es.uclm.esi.iso2.common.orders.contracts.IOrderStatisticsReadService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderWithNeeds;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.orders.persistence.IClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.ISchedulingNeedRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemoryClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemorySchedulingNeedRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Orders diagnostic procedures and keeps their scheduling needs for C5 (UC06, Control_OrderProcedure). Ordering
 * needs an active user with the permission {@code ORDER_PROCEDURES} (D29). The order is only created for an active
 * patient (C3) and an active test type (C2), with one of the active priorities configured in C2, and with its
 * clinical indication and justification; every error is returned together. Reading the orders of a patient also
 * needs {@code ORDER_PROCEDURES}; the operations that C5 uses (the pending needs, one order, and marking a need as
 * booked or pending again) accept {@code ORDER_PROCEDURES} or {@code MANAGE_APPOINTMENTS} (D-037, D-041), and they are
 * not audited; only marking a need as pending again also accepts {@code USE_PATIENT_PORTAL}, so that a patient can
 * cancel an appointment (D53). Cancelling the pending needs of a discharged patient accepts only
 * {@code MANAGE_PATIENTS} (UC12, D77); the needs become {@code CANCELLED}, are never deleted, and the success is
 * registered by C3, not here (D78, D79). Each created order gets one pending
 * scheduling need, due on the day the order is created. A denied attempt is registered as
 * {@code ORDER_ACCESS_DENIED} (D30) and a created order as {@code ORDER_CREATED}. The server gives the ids
 * ({@code ORD-0001}, {@code NEED-0001}...). Orders are never edited, cancelled or deleted (D-039, D-022). It also reads
 * the orders for the metrics and the reports of C9, without changing them: the own orders of a period need
 * {@code CONSULT_OWN_METRICS} (UC11), the order of each need needs {@code GENERATE_REPORTS} (UC16) and the count of the
 * orders of a period needs {@code GENERATE_STATISTICS} (UC21); a denied attempt is registered like the others and a
 * success registers nothing.
 */
public class ClinicalOrderService implements IClinicalOrderService, IOrderStatisticsReadService {
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String MANAGE_APPOINTMENTS = "MANAGE_APPOINTMENTS";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String MANAGE_PATIENTS = "MANAGE_PATIENTS";
    private static final String CONSULT_OWN_METRICS = "CONSULT_OWN_METRICS";
    private static final String GENERATE_REPORTS = "GENERATE_REPORTS";
    private static final String GENERATE_STATISTICS = "GENERATE_STATISTICS";
    private static final String CREATED = "ORDER_CREATED";
    private static final String FOLLOW_UP_CREATED = "FOLLOW_UP_ORDER_CREATED";
    private static final String ACCESS_DENIED = "ORDER_ACCESS_DENIED";
    private static final String ORDERS = "orders";
    private static final String ORDER = "ORDER:";
    private static final String PATIENT = "PATIENT:";
    private static final String SCHEDULING_NEED = "SCHEDULING_NEED:";
    private static final int MAX_RECURRENCE_INTERVAL_MONTHS = 12;

    private final IClinicalOrderRepository orders;
    private final ISchedulingNeedRepository needs;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final ISystemParameterService systemParameterService;
    private final IPatientService patientService;
    private final Clock clock;
    private final AtomicInteger lastOrderNumber = new AtomicInteger();
    private final AtomicInteger lastNeedNumber = new AtomicInteger();

    /**
     * Creates the service with the given repositories and clock.
     *
     * @param orders where the orders are kept
     * @param needs where the scheduling needs are kept
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where the created orders and the denied attempts are registered (contract of C1)
     * @param systemParameterService used to read the test types and the priorities (contract of C2)
     * @param patientService used to read the patient (contract of C3)
     * @param clock gives today's date, the creation date of the orders
     */
    public ClinicalOrderService(IClinicalOrderRepository orders, ISchedulingNeedRepository needs,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
            ISystemParameterService systemParameterService, IPatientService patientService, Clock clock) {
        this.orders = orders;
        this.needs = needs;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.systemParameterService = systemParameterService;
        this.patientService = patientService;
        this.clock = clock;
    }

    /**
     * Creates the service with empty in-memory repositories (D-030) and the clock of the system.
     *
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where the created orders and the denied attempts are registered (contract of C1)
     * @param systemParameterService used to read the test types and the priorities (contract of C2)
     * @param patientService used to read the patient (contract of C3)
     */
    public ClinicalOrderService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
            ISystemParameterService systemParameterService, IPatientService patientService) {
        this(new InMemoryClinicalOrderRepository(), new InMemorySchedulingNeedRepository(), roleManagementService,
                auditRecorder, systemParameterService, patientService, Clock.systemDefaultZone());
    }

    /**
     * Loads four invented orders with their scheduling needs, only if the system starts with no data at all. It is
     * called when the program starts, not by a user, so it does not need a permission and it is not registered in
     * the audit log.
     */
    public void loadSeedData() {
        if (seedIdsFree()) {
            LocalDate day = LocalDate.now(clock);
            OrderSeedData.orders(day).forEach(orders::save);
            OrderSeedData.needs(day).forEach(needs::save);
        }
    }

    /**
     * True only when none of the eight seed ids exists in the repositories. There is no {@code findAll} in the
     * repositories (rule 2 of the task), so the seed is skipped as soon as any of its ids is already present.
     *
     * @return {@code true} if all of {@code ORD-0001..ORD-0004} and {@code NEED-0001..NEED-0004} are free
     */
    private boolean seedIdsFree() {
        return orders.findById("ORD-0001") == null && orders.findById("ORD-0002") == null
                && orders.findById("ORD-0003") == null && orders.findById("ORD-0004") == null
                && needs.findById("NEED-0001") == null && needs.findById("NEED-0002") == null
                && needs.findById("NEED-0003") == null && needs.findById("NEED-0004") == null;
    }

    @Override
    public DiagnosticOrder orderDiagnosticProcedure(String requester, DiagnosticOrder order)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, ORDERS);
        List<String> errors = validate(requester, order);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        DiagnosticOrder created = new DiagnosticOrder(nextOrderId(), order.getPatientId(), order.getTestTypeId(),
                requester, order.getIndication(), order.getJustification(), LocalDate.now(clock),
                order.getPriorityId());
        orders.save(created);
        createSchedulingNeeds(created);
        auditRecorder.register(requester, CREATED, ORDER + created.getOrderId());
        return created;
    }

    @Override
    public FollowUpOrder orderFollowUp(String requester, FollowUpOrder order)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, ORDERS);
        List<String> errors = validateFollowUp(requester, order);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        FollowUpOrder created = new FollowUpOrder(nextOrderId(), order.getPatientId(), order.getTestTypeId(),
                requester, order.getIndication(), order.getJustification(), LocalDate.now(clock),
                order.getRecurrenceIntervalMonths());
        orders.save(created);
        createFollowUpSchedulingNeeds(created);
        auditRecorder.register(requester, FOLLOW_UP_CREATED, ORDER + created.getOrderId());
        return created;
    }

    @Override
    public List<ClinicalOrder> getOrdersOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, ORDERS);
        if (blank(patientId)) {
            throw new ValidationException(List.of("The patient is required"));
        }
        return orders.findByPatient(patientId);
    }

    @Override
    public List<SchedulingNeed> getPendingSchedulingNeeds(String requester) throws AccessDeniedException {
        checkSchedulingPermission(requester, ORDERS);
        return needs.findPending();
    }

    @Override
    public void markSchedulingNeedBooked(String requester, String needId)
            throws AccessDeniedException, ValidationException {
        checkSchedulingPermission(requester, SCHEDULING_NEED + needId);
        changeStatus(needId, SchedulingNeedStatus.BOOKED);
    }

    @Override
    public ClinicalOrder getOrder(String requester, String orderId)
            throws AccessDeniedException, ValidationException {
        checkSchedulingPermission(requester, ORDER + orderId);
        ClinicalOrder order = orders.findById(orderId);
        if (order == null) {
            throw new ValidationException(List.of("There is no order with the id " + orderId));
        }
        return order;
    }

    @Override
    public void markSchedulingNeedPending(String requester, String needId)
            throws AccessDeniedException, ValidationException {
        checkPendingPermission(requester, SCHEDULING_NEED + needId);
        changeStatus(needId, SchedulingNeedStatus.PENDING);
    }

    @Override
    public List<SchedulingNeed> cancelPendingNeedsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException {
        checkDischargePermission(requester, PATIENT + patientId);
        if (blank(patientId)) {
            throw new ValidationException(List.of("The patient is required"));
        }
        List<SchedulingNeed> pending = new ArrayList<>();
        for (ClinicalOrder order : orders.findByPatient(patientId)) {
            for (SchedulingNeed need : needs.findByOrderId(order.getOrderId())) {
                if (need.getStatus() == SchedulingNeedStatus.PENDING) {
                    pending.add(need);
                }
            }
        }
        List<SchedulingNeed> cancelled = new ArrayList<>();
        for (SchedulingNeed need : pending) {
            SchedulingNeed changed = new SchedulingNeed(need.getNeedId(), need.getOrderId(), need.getDueDate(),
                    SchedulingNeedStatus.CANCELLED);
            needs.save(changed);
            cancelled.add(changed);
        }
        return List.copyOf(cancelled);
    }


    @Override
    public List<OrderWithNeeds> getOwnOrdersInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
            String testTypeId) throws AccessDeniedException, ValidationException {
        checkSpecificPermission(requester, CONSULT_OWN_METRICS);
        checkPeriod(fromDate, toDate);
        return orders.findByRequester(requester).stream()
                .filter(order -> !order.getCreationDate().isBefore(fromDate)
                        && !order.getCreationDate().isAfter(toDate))
                .filter(order -> blank(testTypeId) || Objects.equals(order.getTestTypeId(), testTypeId))
                .sorted(Comparator.comparing(ClinicalOrder::getCreationDate).thenComparing(ClinicalOrder::getOrderId))
                .map(order -> new OrderWithNeeds(order, needsOf(order)))
                .toList();
    }

    @Override
    public Map<String, ClinicalOrder> getOrdersByNeedIds(String requester, Collection<String> needIds)
            throws AccessDeniedException, ValidationException {
        checkSpecificPermission(requester, GENERATE_REPORTS);
        if (needIds == null) {
            throw new ValidationException(List.of("The scheduling needs are required"));
        }
        Map<String, ClinicalOrder> found = new LinkedHashMap<>();
        for (String needId : new LinkedHashSet<>(needIds)) {
            SchedulingNeed need = needs.findById(needId);
            ClinicalOrder order = need == null ? null : orders.findById(need.getOrderId());
            if (order != null) {
                found.put(needId, order);
            }
        }
        return found;
    }

    @Override
    public int countOrdersInPeriod(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException {
        checkSpecificPermission(requester, GENERATE_STATISTICS);
        checkPeriod(fromDate, toDate);
        return (int) orders.findAll().stream()
                .filter(order -> !order.getCreationDate().isBefore(fromDate)
                        && !order.getCreationDate().isAfter(toDate))
                .count();
    }

    /** The needs of an order by due date and then by id, so that the result is the same every time. */
    private List<SchedulingNeed> needsOf(ClinicalOrder order) {
        return needs.findByOrderId(order.getOrderId()).stream()
                .sorted(Comparator.comparing(SchedulingNeed::getDueDate).thenComparing(SchedulingNeed::getNeedId))
                .toList();
    }

    /** The requester must have the given permission; if not, the attempt is registered and denied. */
    private void checkSpecificPermission(String requester, String permission) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, permission)) {
            deny(requester, ORDERS);
        }
    }

    /** Both dates are required and the last one cannot be before the first. */
    private static void checkPeriod(LocalDate fromDate, LocalDate toDate) throws ValidationException {
        if (fromDate == null || toDate == null) {
            throw new ValidationException(List.of("The period is required."));
        }
        if (toDate.isBefore(fromDate)) {
            throw new ValidationException(List.of("The end date cannot be before the start date."));
        }
    }

    /** The requester must be an active user with ORDER_PROCEDURES; if not, it is registered and denied. */
    private void checkPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, ORDER_PROCEDURES)) {
            deny(requester, resource);
        }
    }

    /**
     * Checks an operation that C5 uses: the requester must be an active user with ORDER_PROCEDURES or
     * MANAGE_APPOINTMENTS; if not, it is registered and denied.
     */
    private void checkSchedulingPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, ORDER_PROCEDURES)
                && !roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)) {
            deny(requester, resource);
        }
    }

    /**
     * Checks marking a need as pending again (UC01, a patient cancels an appointment): like
     * {@link #checkSchedulingPermission}, and also USE_PATIENT_PORTAL (D53). Only this operation accepts the
     * portal permission, so a patient cannot read the pending needs or any order.
     */
    private void checkPendingPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, ORDER_PROCEDURES)
                && !roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)
                && !roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL)) {
            deny(requester, resource);
        }
    }

    /**
     * Checks the discharge of a patient (UC12): the requester must be an active user with MANAGE_PATIENTS, the
     * admissions staff (D77). ORDER_PROCEDURES and MANAGE_APPOINTMENTS are not enough. If not, it is registered
     * and denied.
     */
    private void checkDischargePermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, MANAGE_PATIENTS)) {
            deny(requester, resource);
        }
    }

    /** Registers the denied attempt on the resource and denies the access. */
    private void deny(String requester, String resource) throws AccessDeniedException {
        auditRecorder.register(requester, ACCESS_DENIED, resource);
        throw new AccessDeniedException(requester);
    }

    /**
     * Every reason why the order cannot be created, in this order: order, patient, test type, priority, clinical
     * indication and justification. The requester is needed to read the patient (C3) and the parameters (C2).
     */
    private List<String> validate(String requester, DiagnosticOrder order) throws AccessDeniedException {
        List<String> errors = new ArrayList<>();
        if (order == null) {
            errors.add("The order is required");
            return errors;
        }
        checkPatient(requester, order.getPatientId(), errors);
        checkTestType(requester, order.getTestTypeId(), errors);
        checkPriority(requester, order.getPriorityId(), errors);
        if (blank(order.getIndication())) {
            errors.add("The clinical indication is required");
        }
        if (blank(order.getJustification())) {
            errors.add("The justification is required");
        }
        return errors;
    }

    /** The patient must be given, exist in C3 and be active. */
    private void checkPatient(String requester, String patientId, List<String> errors)
            throws AccessDeniedException {
        if (blank(patientId)) {
            errors.add("The patient is required");
            return;
        }
        try {
            Patient patient = patientService.getPatient(requester, patientId);
            if (!patient.isActive()) {
                errors.add("The patient " + patientId + " is not active");
            }
        } catch (ValidationException unknown) {
            errors.addAll(unknown.getErrors());
        }
    }

    /** The test type must be given, exist in the catalogue of C2 and be active. */
    private void checkTestType(String requester, String testTypeId, List<String> errors)
            throws AccessDeniedException {
        if (blank(testTypeId)) {
            errors.add("The test type is required");
            return;
        }
        try {
            TestType testType = systemParameterService.getTestType(requester, testTypeId);
            if (!testType.isActive()) {
                errors.add("The test type " + testTypeId + " is not active");
            }
        } catch (ValidationException unknown) {
            errors.addAll(unknown.getErrors());
        }
    }

    /** The priority must be given, be one of the priorities configured in C2 and be active. */
    private void checkPriority(String requester, String priorityId, List<String> errors)
            throws AccessDeniedException {
        if (blank(priorityId)) {
            errors.add("The priority is required");
            return;
        }
        Priority priority = systemParameterService.getPriorities(requester).stream()
                .filter(configured -> priorityId.equals(configured.getId()))
                .findFirst()
                .orElse(null);
        if (priority == null) {
            errors.add("The priority " + priorityId + " is not one of the configured priorities");
        } else if (!priority.isActive()) {
            errors.add("The priority " + priorityId + " is not active");
        }
    }

    /** A diagnostic order generates one pending scheduling need, due on the day the order is created (D33). */
    private List<SchedulingNeed> createSchedulingNeeds(ClinicalOrder order) {
        SchedulingNeed need = new SchedulingNeed(nextNeedId(), order.getOrderId(), order.getCreationDate(),
                SchedulingNeedStatus.PENDING);
        needs.save(need);
        return List.of(need);
    }

    /**
     * Every reason why the follow-up order cannot be created, in this order: order, patient, test type, recurrence
     * interval, clinical indication and justification.
     */
    private List<String> validateFollowUp(String requester, FollowUpOrder order) throws AccessDeniedException {
        List<String> errors = new ArrayList<>();
        if (order == null) {
            errors.add("The order is required");
            return errors;
        }
        checkPatient(requester, order.getPatientId(), errors);
        checkFollowUpTestType(requester, order.getTestTypeId(), errors);
        if (order.getRecurrenceIntervalMonths() <= 0) {
            errors.add("The recurrence interval must be a positive number of months");
        } else if (order.getRecurrenceIntervalMonths() > MAX_RECURRENCE_INTERVAL_MONTHS) {
            errors.add("The recurrence interval cannot be more than 12 months");
        }
        if (blank(order.getIndication())) {
            errors.add("The clinical indication is required");
        }
        if (blank(order.getJustification())) {
            errors.add("The justification is required");
        }
        return errors;
    }

    /** The test type must be given, exist in the catalogue of C2, be active and be eligible for follow-up. */
    private void checkFollowUpTestType(String requester, String testTypeId, List<String> errors)
            throws AccessDeniedException {
        if (blank(testTypeId)) {
            errors.add("The test type is required");
            return;
        }
        try {
            TestType testType = systemParameterService.getTestType(requester, testTypeId);
            if (!testType.isActive()) {
                errors.add("The test type " + testTypeId + " is not active");
            } else if (!testType.isFollowUpEligible()) {
                errors.add("The test type " + testTypeId + " is not eligible for follow-up");
            }
        } catch (ValidationException unknown) {
            errors.addAll(unknown.getErrors());
        }
    }

    /**
     * A follow-up order generates the pending needs of the next 12 months at once, without a timer (D-040): one every
     * {@code recurrenceIntervalMonths} months, starting one interval after the creation date.
     */
    private List<SchedulingNeed> createFollowUpSchedulingNeeds(FollowUpOrder order) {
        List<SchedulingNeed> created = new ArrayList<>();
        for (int month = order.getRecurrenceIntervalMonths(); month <= 12;
                month += order.getRecurrenceIntervalMonths()) {
            SchedulingNeed need = new SchedulingNeed(nextNeedId(), order.getOrderId(),
                    order.getCreationDate().plusMonths(month), SchedulingNeedStatus.PENDING);
            needs.save(need);
            created.add(need);
        }
        return created;
    }

    /**
     * Saves the need with the new status, replacing the old one (the need has no setters). The need must exist, must
     * not be cancelled (D79) and must not have that status already.
     */
    private void changeStatus(String needId, SchedulingNeedStatus status) throws ValidationException {
        SchedulingNeed need = needs.findById(needId);
        if (need == null) {
            throw new ValidationException(List.of("There is no scheduling need with the id " + needId));
        }
        if (need.getStatus() == SchedulingNeedStatus.CANCELLED) {
            throw new ValidationException(List.of("The scheduling need " + needId + " is cancelled"));
        }
        if (need.getStatus() == status) {
            throw new ValidationException(List.of("The scheduling need " + needId + " is already "
                    + status.name().toLowerCase(Locale.ROOT)));
        }
        needs.save(new SchedulingNeed(need.getNeedId(), need.getOrderId(), need.getDueDate(), status));
    }

    /** The next free id {@code ORD-0001}, {@code ORD-0002}...; it skips the ids that the repository already has. */
    private String nextOrderId() {
        String id;
        do {
            id = String.format("ORD-%04d", lastOrderNumber.incrementAndGet());
        } while (orders.findById(id) != null);
        return id;
    }

    /** The next free id {@code NEED-0001}, {@code NEED-0002}...; it skips the ids that the repository already has. */
    private String nextNeedId() {
        String id;
        do {
            id = String.format("NEED-%04d", lastNeedNumber.incrementAndGet());
        } while (needs.findById(id) != null);
        return id;
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }
}
