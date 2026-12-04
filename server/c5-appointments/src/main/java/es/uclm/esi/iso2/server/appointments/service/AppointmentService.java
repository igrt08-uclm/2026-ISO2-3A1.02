package es.uclm.esi.iso2.server.appointments.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentReadService;
import es.uclm.esi.iso2.common.appointments.contracts.IReminderAppointmentReader;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.PatientCancellation;
import es.uclm.esi.iso2.common.appointments.domain.PendingNeedView;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.appointments.domain.WaitlistEntry;
import es.uclm.esi.iso2.common.appointments.domain.WaitlistStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.contracts.IClinicalOrderService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.appointments.persistence.IAppointmentRepository;
import es.uclm.esi.iso2.server.appointments.persistence.IWaitlistRepository;
import es.uclm.esi.iso2.server.appointments.persistence.InMemoryAppointmentRepository;
import es.uclm.esi.iso2.server.appointments.persistence.InMemoryWaitlistRepository;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Books, moves, confirms, executes and cancels the appointments of the patients (UC13, Control_ManageAppointments).
 * Admissions staff use {@code MANAGE_APPOINTMENTS}; patients with {@code USE_PATIENT_PORTAL} can read, confirm and
 * cancel only the appointments of their linked patient (D48, D51, D53); staff with {@code RECORD_EXECUTIONS} can read
 * an appointment and mark it as {@code EXECUTED} (D62). The discharge of a patient (UC12) accepts only
 * {@code MANAGE_PATIENTS}: it cancels the {@code BOOKED} and {@code RESCHEDULED} appointments and removes the
 * {@code WAITING} entries of the shared waitlist, all or nothing, and can be undone; its success is registered by C3,
 * not here (D77, D78). Denied attempts are registered as {@code APPOINTMENT_ACCESS_DENIED}, and state changes as
 * {@code APPOINTMENT_BOOKED}, {@code APPOINTMENT_RESCHEDULED}, {@code APPOINTMENT_CONFIRMED},
 * {@code APPOINTMENT_CANCELLED} and {@code APPOINTMENT_EXECUTED}. The free slots come from the schedule of the room of
 * the test type and from the appointments that are not cancelled (so {@code EXECUTED} keeps its slot). Appointments are
 * never deleted (D-022). It also reads the appointments for UC08, UC11, UC16 and UC21 without changing them: the free slots
 * and the current appointment of a need need {@code ORDER_PROCEDURES} or {@code MANAGE_APPOINTMENTS}, those of some
 * needs need {@code CONSULT_OWN_METRICS}, those of a period need {@code GENERATE_REPORTS} and the count by status of
 * a period needs {@code GENERATE_STATISTICS} (UC21).
 */
public class AppointmentService implements IAppointmentService, IAppointmentReadService, IReminderAppointmentReader {
    private static final String MANAGE_APPOINTMENTS = "MANAGE_APPOINTMENTS";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String RECORD_EXECUTIONS = "RECORD_EXECUTIONS";
    private static final String MANAGE_PATIENTS = "MANAGE_PATIENTS";
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String CONSULT_OWN_METRICS = "CONSULT_OWN_METRICS";
    private static final String GENERATE_REPORTS = "GENERATE_REPORTS";
    private static final String GENERATE_STATISTICS = "GENERATE_STATISTICS";
    private static final String DENIED = "APPOINTMENT_ACCESS_DENIED";
    private static final String ACCESSED = "APPOINTMENT_ACCESSED";
    private static final String BOOKED = "APPOINTMENT_BOOKED";
    private static final String RESCHEDULED = "APPOINTMENT_RESCHEDULED";
    private static final String CONFIRMED = "APPOINTMENT_CONFIRMED";
    private static final String CANCELLED = "APPOINTMENT_CANCELLED";
    private static final String EXECUTED = "APPOINTMENT_EXECUTED";
    private static final String APPOINTMENTS = "appointments";
    private static final String APPOINTMENT = "APPOINTMENT:";
    private static final String PATIENT = "PATIENT:";
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int MAX_RANGE_DAYS = 31;

    private final IAppointmentRepository appointments;
    private final IWaitlistRepository waitlist;
    private final IClinicalOrderService orderService;
    private final IPatientService patientService;
    private final ISystemParameterService systemParameterService;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Clock clock;
    private final AtomicInteger lastAppointmentNumber = new AtomicInteger();

    /**
     * Creates the service with the given repositories and clock. The waitlist repository must be the same one that
     * {@code WaitlistService} uses, so that the discharge of a patient removes their entries (UC12).
     *
     * @param appointments where the appointments are kept
     * @param waitlist where the waitlist entries are kept (shared with WaitlistService)
     * @param orderService the contract of C4, to read the needs and their orders and to mark them
     * @param patientService the contract of C3, to read the patient
     * @param systemParameterService the contract of C2, to read the test types and the schedules
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where the accesses, the bookings and the denied attempts are registered (contract of C1)
     * @param clock gives the current moment, to reject the slots of the past
     */
    public AppointmentService(IAppointmentRepository appointments, IWaitlistRepository waitlist,
            IClinicalOrderService orderService, IPatientService patientService,
            ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder, Clock clock) {
        this.appointments = appointments;
        this.waitlist = waitlist;
        this.orderService = orderService;
        this.patientService = patientService;
        this.systemParameterService = systemParameterService;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    /**
     * Creates the service with the given repository and clock and its own empty in-memory waitlist (D-030).
     *
     * @param appointments where the appointments are kept
     * @param orderService the contract of C4, to read the needs and their orders and to mark them
     * @param patientService the contract of C3, to read the patient
     * @param systemParameterService the contract of C2, to read the test types and the schedules
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where the accesses, the bookings and the denied attempts are registered (contract of C1)
     * @param clock gives the current moment, to reject the slots of the past
     */
    public AppointmentService(IAppointmentRepository appointments, IClinicalOrderService orderService,
            IPatientService patientService, ISystemParameterService systemParameterService,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder, Clock clock) {
        this(appointments, new InMemoryWaitlistRepository(), orderService, patientService, systemParameterService,
                roleManagementService, auditRecorder, clock);
    }

    /**
     * Creates the service with an empty in-memory repository (D-030) and the clock of the system.
     *
     * @param orderService the contract of C4
     * @param patientService the contract of C3
     * @param systemParameterService the contract of C2
     * @param roleManagementService the contract of C1 for the permissions
     * @param auditRecorder the contract of C1 for the audit log
     */
    public AppointmentService(IClinicalOrderService orderService, IPatientService patientService,
            ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder) {
        this(new InMemoryAppointmentRepository(), orderService, patientService, systemParameterService,
                roleManagementService, auditRecorder, Clock.systemDefaultZone());
    }

    /**
     * Loads four invented appointments (including a past one for {@code P-0001}), only if the system starts with no
     * appointments at all. It is called when the program starts, not by a user, so it does not need a permission and
     * it is not registered in the audit log.
     */
    public void loadSeedData() {
        if (appointments.findAll().isEmpty()) {
            AppointmentSeedData.appointments(nextWorkingDay(LocalDate.now(clock))).forEach(appointments::save);
        }
    }

    /** The first working day (Monday to Friday) after {@code day}. */
    static LocalDate nextWorkingDay(LocalDate day) {
        LocalDate next = day.plusDays(1);
        while (next.getDayOfWeek() == DayOfWeek.SATURDAY || next.getDayOfWeek() == DayOfWeek.SUNDAY) {
            next = next.plusDays(1);
        }
        return next;
    }

    @Override
    public List<PendingNeedView> getPendingSchedulingNeeds(String requester)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, APPOINTMENTS);
        List<PendingNeedView> views = new ArrayList<>();
        for (SchedulingNeed need : orderService.getPendingSchedulingNeeds(requester)) {
            ClinicalOrder order = orderService.getOrder(requester, need.getOrderId());
            Patient patient = patientService.getPatient(requester, order.getPatientId());
            TestType testType = systemParameterService.getTestType(requester, order.getTestTypeId());
            String priorityId = order instanceof DiagnosticOrder diagnostic ? diagnostic.getPriorityId() : "";
            views.add(new PendingNeedView(need.getNeedId(), order.getOrderId(), order.getPatientId(),
                    patient.getFullName(), order.getTestTypeId(), testType.getName(), priorityId,
                    order.getCreationDate(), need.getDueDate()));
        }
        return views;
    }

    @Override
    public List<TimeSlot> getFreeSlots(String requester, String testTypeId, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException {
        checkAnyPermission(requester, APPOINTMENTS, MANAGE_APPOINTMENTS, ORDER_PROCEDURES);
        TestType testType = readActiveTestType(requester, testTypeId);
        List<String> errors = new ArrayList<>();
        if (fromDate == null || toDate == null) {
            errors.add("The date range is required");
        } else if (toDate.isBefore(fromDate)) {
            errors.add("The last date cannot be before the first one");
        } else if (toDate.isAfter(fromDate.plusDays(MAX_RANGE_DAYS - 1))) {
            errors.add("The range cannot be longer than " + MAX_RANGE_DAYS + " days");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        List<TimeSlot> free = new ArrayList<>();
        for (Schedule schedule : schedulesOf(testType.getRoom(), requester)) {
            LocalDate day = fromDate;
            while (!day.isAfter(toDate)) {
                addFreeSlotsOfTheDay(free, schedule, day, testType);
                day = day.plusDays(1);
            }
        }
        return free;
    }

    private void addFreeSlotsOfTheDay(List<TimeSlot> free, Schedule schedule, LocalDate day, TestType testType) {
        if (!schedule.getDaysOfWeek().contains(day.getDayOfWeek())) {
            return;
        }
        LocalDateTime start = LocalDateTime.of(day, schedule.getStartTime());
        LocalDateTime endOfDay = LocalDateTime.of(day, schedule.getEndTime());
        while (!start.plusMinutes(testType.getDurationMinutes()).isAfter(endOfDay)) {
            TimeSlot candidate = new TimeSlot(testType.getRoom(), start,
                    start.plusMinutes(testType.getDurationMinutes()));
            if (!start.isBefore(LocalDateTime.now(clock)) && isFree(candidate, null)) {
                free.add(candidate);
            }
            start = start.plusMinutes(testType.getDurationMinutes());
        }
    }

    @Override
    public Appointment bookAppointment(String requester, String needId, TimeSlot slot)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, APPOINTMENTS);
        List<String> errors = new ArrayList<>();
        if (blank(needId)) {
            errors.add("The scheduling need is required");
        }
        if (slot == null) {
            errors.add("The slot is required");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        SchedulingNeed need = findPendingNeed(requester, needId);
        ClinicalOrder order = orderService.getOrder(requester, need.getOrderId());
        TestType testType = readActiveTestType(requester, order.getTestTypeId());
        Patient patient = patientService.getPatient(requester, order.getPatientId());
        if (!patient.isActive()) {
            errors.add("The patient " + order.getPatientId() + " is not active");
        }
        errors.addAll(slotErrors(slot, testType, null, requester));
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Appointment created = new Appointment(nextAppointmentId(), needId, order.getPatientId(),
                order.getTestTypeId(), testType.getRoom(), order.getRequester(), slot.getStart(), slot.getEnd(),
                AppointmentStatus.BOOKED);
        appointments.save(created);
        orderService.markSchedulingNeedBooked(requester, needId);
        auditRecorder.register(requester, BOOKED, APPOINTMENT + created.getAppointmentId());
        return created;
    }

    @Override
    public Appointment rescheduleAppointment(String requester, String appointmentId, TimeSlot newSlot)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, APPOINTMENTS);
        if (blank(appointmentId)) {
            throw new ValidationException(List.of("The appointment is required"));
        }
        if (newSlot == null) {
            throw new ValidationException(List.of("The slot is required"));
        }
        Appointment current = findAppointment(appointmentId);
        if (current.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " is cancelled"));
        }
        if (current.getStatus() == AppointmentStatus.EXECUTED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " has already been executed"));
        }
        TestType testType = readActiveTestType(requester, current.getTestTypeId());
        List<String> errors = slotErrors(newSlot, testType, current.getAppointmentId(), requester);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Appointment moved = new Appointment(current.getAppointmentId(), current.getNeedId(), current.getPatientId(),
                current.getTestTypeId(), testType.getRoom(), current.getPhysician(), newSlot.getStart(),
                newSlot.getEnd(), AppointmentStatus.RESCHEDULED);
        appointments.save(moved);
        auditRecorder.register(requester, RESCHEDULED, APPOINTMENT + moved.getAppointmentId());
        return moved;
    }

    @Override
    public Appointment confirmAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        boolean staff = checkPortalOrStaffPermission(requester, APPOINTMENTS);
        if (blank(appointmentId)) {
            throw new ValidationException(List.of("The appointment is required"));
        }
        Appointment current = findAppointment(appointmentId);
        if (!staff) {
            checkPatientOwnership(requester, current.getPatientId(), APPOINTMENT + appointmentId);
        }
        if (current.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " is cancelled"));
        }
        if (current.getStatus() == AppointmentStatus.EXECUTED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " has already been executed"));
        }
        if (current.getStart().isBefore(LocalDateTime.now(clock))) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " is in the past"));
        }
        if (current.isConfirmedByPatient()) {
            return current;
        }
        Appointment confirmed = new Appointment(current.getAppointmentId(), current.getNeedId(),
                current.getPatientId(), current.getTestTypeId(), current.getRoom(), current.getPhysician(),
                current.getStart(), current.getEnd(), current.getStatus(), true);
        appointments.save(confirmed);
        auditRecorder.register(requester, CONFIRMED, APPOINTMENT + confirmed.getAppointmentId());
        return confirmed;
    }

    @Override
    public Appointment cancelAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        boolean staff = checkPortalOrStaffPermission(requester, APPOINTMENTS);
        if (blank(appointmentId)) {
            throw new ValidationException(List.of("The appointment is required"));
        }
        Appointment current = findAppointment(appointmentId);
        if (!staff) {
            checkPatientOwnership(requester, current.getPatientId(), APPOINTMENT + appointmentId);
        }
        if (current.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " is already cancelled"));
        }
        if (current.getStatus() == AppointmentStatus.EXECUTED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " has already been executed"));
        }
        Appointment cancelled = new Appointment(current.getAppointmentId(), current.getNeedId(),
                current.getPatientId(), current.getTestTypeId(), current.getRoom(), current.getPhysician(),
                current.getStart(), current.getEnd(), AppointmentStatus.CANCELLED);
        appointments.save(cancelled);
        releaseNeed(requester, current.getNeedId(), staff);
        auditRecorder.register(requester, CANCELLED, APPOINTMENT + cancelled.getAppointmentId());
        return cancelled;
    }

    @Override
    public List<Appointment> getAppointments(String requester) throws AccessDeniedException {
        checkPermission(requester, APPOINTMENTS);
        auditRecorder.register(requester, ACCESSED, APPOINTMENTS);
        return appointments.findAll();
    }

    @Override
    public List<Appointment> getAppointmentsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException {
        boolean staff = checkPortalOrStaffPermission(requester, APPOINTMENTS);
        if (blank(patientId)) {
            throw new ValidationException(List.of("The patient is required"));
        }
        if (!staff) {
            checkPatientOwnership(requester, patientId, "PATIENT:" + patientId);
        }
        auditRecorder.register(requester, ACCESSED, "PATIENT:" + patientId);
        return appointments.findByPatient(patientId);
    }

    @Override
    public Appointment getAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        checkExecutionOrStaffPermission(requester, APPOINTMENTS);
        if (blank(appointmentId)) {
            throw new ValidationException(List.of("The appointment is required"));
        }
        Appointment found = findAppointment(appointmentId);
        auditRecorder.register(requester, ACCESSED, APPOINTMENT + found.getAppointmentId());
        return found;
    }

    @Override
    public Appointment markAppointmentExecuted(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        checkExecutionOrStaffPermission(requester, APPOINTMENTS);
        if (blank(appointmentId)) {
            throw new ValidationException(List.of("The appointment is required"));
        }
        Appointment current = findAppointment(appointmentId);
        if (current.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " is cancelled"));
        }
        if (current.getStatus() == AppointmentStatus.EXECUTED) {
            throw new ValidationException(List.of("The appointment " + appointmentId + " has already been executed"));
        }
        Appointment executed = new Appointment(current.getAppointmentId(), current.getNeedId(),
                current.getPatientId(), current.getTestTypeId(), current.getRoom(), current.getPhysician(),
                current.getStart(), current.getEnd(), AppointmentStatus.EXECUTED, current.isConfirmedByPatient());
        appointments.save(executed);
        auditRecorder.register(requester, EXECUTED, APPOINTMENT + executed.getAppointmentId());
        return executed;
    }

    @Override
    public PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException {
        checkDischargePermission(requester, PATIENT + patientId);
        if (blank(patientId)) {
            throw new ValidationException(List.of("The patient is required"));
        }
        List<Appointment> scheduled = new ArrayList<>();
        for (Appointment appointment : appointments.findByPatient(patientId)) {
            if (appointment.getStatus() == AppointmentStatus.BOOKED
                    || appointment.getStatus() == AppointmentStatus.RESCHEDULED) {
                scheduled.add(appointment);
            }
        }
        List<WaitlistEntry> waiting = new ArrayList<>();
        for (WaitlistEntry entry : waitlist.findAll()) {
            if (patientId.equals(entry.getPatientId()) && entry.getStatus() == WaitlistStatus.WAITING) {
                waiting.add(entry);
            }
        }
        List<Appointment> done = new ArrayList<>();
        try {
            for (Appointment current : scheduled) {
                releaseNeed(requester, current.getNeedId(), true);
                appointments.save(new Appointment(current.getAppointmentId(), current.getNeedId(),
                        current.getPatientId(), current.getTestTypeId(), current.getRoom(), current.getPhysician(),
                        current.getStart(), current.getEnd(), AppointmentStatus.CANCELLED));
                done.add(current);
            }
        } catch (AccessDeniedException | ValidationException e) {
            putBack(requester, done);
            throw e;
        }
        for (WaitlistEntry entry : waiting) {
            waitlist.save(new WaitlistEntry(entry.getEntryId(), entry.getNeedId(), entry.getPatientId(),
                    entry.getTestTypeId(), entry.getPriorityId(), entry.getAddedAt(), WaitlistStatus.REMOVED));
        }
        return new PatientCancellation(patientId, scheduled, waiting);
    }

    @Override
    public void restorePatientCancellation(String requester, PatientCancellation cancellation)
            throws AccessDeniedException, ValidationException {
        checkDischargePermission(requester, cancellation == null ? APPOINTMENTS
                : PATIENT + cancellation.getPatientId());
        if (cancellation == null) {
            throw new ValidationException(List.of("The cancellation is required"));
        }
        putBack(requester, cancellation.getCancelledAppointments());
        for (WaitlistEntry entry : cancellation.getRemovedEntries()) {
            waitlist.save(entry);
        }
    }

    @Override
    public Optional<Appointment> findActiveAppointmentByNeed(String requester, String needId)
            throws AccessDeniedException, ValidationException {
        checkAnyPermission(requester, APPOINTMENTS, ORDER_PROCEDURES, MANAGE_APPOINTMENTS);
        if (blank(needId)) {
            throw new ValidationException(List.of("The scheduling need is required"));
        }
        boolean manager = roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS);
        return appointments.findByNeedId(needId).stream()
                .filter(appointment -> appointment.getStatus() != AppointmentStatus.CANCELLED)
                .filter(appointment -> manager || requester.equals(appointment.getPhysician()))
                .findFirst();
    }

    @Override
    public List<Appointment> findAppointmentsByNeedIds(String requester, Collection<String> needIds)
            throws AccessDeniedException, ValidationException {
        checkAnyPermission(requester, APPOINTMENTS, CONSULT_OWN_METRICS);
        if (needIds == null) {
            throw new ValidationException(List.of("The scheduling needs are required"));
        }
        List<Appointment> found = new ArrayList<>();
        for (String needId : new LinkedHashSet<>(needIds)) {
            for (Appointment appointment : appointments.findByNeedId(needId)) {
                if (appointment.getStatus() != AppointmentStatus.CANCELLED
                        && requester.equals(appointment.getPhysician())) {
                    found.add(appointment);
                }
            }
        }
        return byStartAndId(found);
    }

    @Override
    public List<Appointment> findAppointmentsInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
            String testTypeId, String room) throws AccessDeniedException, ValidationException {
        checkAnyPermission(requester, APPOINTMENTS, GENERATE_REPORTS);
        checkPeriod(fromDate, toDate);
        List<Appointment> found = appointments.findAll().stream()
                .filter(appointment -> !appointment.getStart().toLocalDate().isBefore(fromDate)
                        && !appointment.getStart().toLocalDate().isAfter(toDate))
                .filter(appointment -> blank(testTypeId) || Objects.equals(appointment.getTestTypeId(), testTypeId))
                .filter(appointment -> blank(room) || Objects.equals(appointment.getRoom(), room))
                .toList();
        return byStartAndId(found);
    }

    @Override
    public Map<AppointmentStatus, Integer> countAppointmentsByStatus(String requester, LocalDate fromDate,
            LocalDate toDate) throws AccessDeniedException, ValidationException {
        checkAnyPermission(requester, APPOINTMENTS, GENERATE_STATISTICS);
        checkPeriod(fromDate, toDate);
        Map<AppointmentStatus, Integer> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            counts.put(status, 0);
        }
        for (Appointment appointment : appointments.findAll()) {
            LocalDate day = appointment.getStart().toLocalDate();
            if (!day.isBefore(fromDate) && !day.isAfter(toDate)) {
                counts.merge(appointment.getStatus(), 1, Integer::sum);
            }
        }
        return counts;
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

    @Override
    public List<Appointment> findAppointmentsStartingBetween(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return List.of();
        }
        List<Appointment> found = appointments.findAll().stream()
                .filter(appointment -> appointment.getStatus() == AppointmentStatus.BOOKED
                        || appointment.getStatus() == AppointmentStatus.RESCHEDULED)
                .filter(appointment -> !appointment.getStart().isBefore(from) && appointment.getStart().isBefore(to))
                .toList();
        return byStartAndId(found);
    }

    /** The appointments by start and then by id, so that the result is the same every time. */
    private static List<Appointment> byStartAndId(List<Appointment> found) {
        return found.stream()
                .sorted(Comparator.comparing(Appointment::getStart).thenComparing(Appointment::getAppointmentId))
                .toList();
    }

    /** The requester must have one of the given permissions; if not, the attempt is registered and denied. */
    private void checkAnyPermission(String requester, String resource, String... permissions)
            throws AccessDeniedException {
        for (String permission : permissions) {
            if (roleManagementService.hasPermission(requester, permission)) {
                return;
            }
        }
        auditRecorder.register(requester, DENIED, resource);
        throw new AccessDeniedException(requester);
    }

    /** The requester must have MANAGE_APPOINTMENTS; if not, the attempt is registered and denied. */
    private void checkPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)) {
            auditRecorder.register(requester, DENIED, resource);
            throw new AccessDeniedException(requester);
        }
    }

    /** Returns {@code true} if the requester has MANAGE_APPOINTMENTS, {@code false} if only USE_PATIENT_PORTAL. */
    private boolean checkPortalOrStaffPermission(String requester, String resource) throws AccessDeniedException {
        if (roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)) {
            return true;
        }
        if (roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL)) {
            return false;
        }
        auditRecorder.register(requester, DENIED, resource);
        throw new AccessDeniedException(requester);
    }

    /** The requester must have MANAGE_APPOINTMENTS or RECORD_EXECUTIONS; if not, denied. */
    private void checkExecutionOrStaffPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)
                && !roleManagementService.hasPermission(requester, RECORD_EXECUTIONS)) {
            auditRecorder.register(requester, DENIED, resource);
            throw new AccessDeniedException(requester);
        }
    }

    /**
     * Checks the discharge of a patient (UC12): the requester must have MANAGE_PATIENTS, the admissions staff (D77).
     * MANAGE_APPOINTMENTS, USE_PATIENT_PORTAL and RECORD_EXECUTIONS are not enough. If not, it is registered and
     * denied.
     */
    private void checkDischargePermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, MANAGE_PATIENTS)) {
            auditRecorder.register(requester, DENIED, resource);
            throw new AccessDeniedException(requester);
        }
    }

    /** Ensures a patient-portal user only acts on the appointments of their own linked patient (D48). */
    private void checkPatientOwnership(String requester, String patientId, String resource)
            throws AccessDeniedException {
        String linkedPatientId = roleManagementService.getLinkedPatientId(requester);
        if (blank(linkedPatientId) || !linkedPatientId.equals(patientId)) {
            auditRecorder.register(requester, DENIED, resource);
            throw new AccessDeniedException(requester);
        }
    }

    private TestType readActiveTestType(String requester, String testTypeId) throws ValidationException,
            AccessDeniedException {
        if (blank(testTypeId)) {
            throw new ValidationException(List.of("The test type is required"));
        }
        TestType testType = systemParameterService.getTestType(requester, testTypeId);
        if (!testType.isActive()) {
            throw new ValidationException(List.of("The test type " + testTypeId + " is not active"));
        }
        if (testType.getDurationMinutes() <= 0) {
            throw new ValidationException(List.of("The test type " + testTypeId + " has no duration"));
        }
        return testType;
    }

    private SchedulingNeed findPendingNeed(String requester, String needId)
            throws AccessDeniedException, ValidationException {
        for (SchedulingNeed need : orderService.getPendingSchedulingNeeds(requester)) {
            if (needId.equals(need.getNeedId())) {
                return need;
            }
        }
        throw new ValidationException(List.of("The scheduling need " + needId + " is not pending"));
    }

    private Appointment findAppointment(String appointmentId) throws ValidationException {
        Appointment found = appointments.findById(appointmentId);
        if (found == null) {
            throw new ValidationException(List.of("There is no appointment with the id " + appointmentId));
        }
        return found;
    }

    /** Every reason why the slot cannot be used for that test type, ignoring the appointment that is being moved. */
    private List<String> slotErrors(TimeSlot slot, TestType testType, String ignoredAppointmentId,
            String requester) throws AccessDeniedException {
        List<String> errors = new ArrayList<>();
        if (slot.getStart() == null || slot.getEnd() == null) {
            errors.add("The start and the end of the slot are required");
            return errors;
        } else if (!slot.getEnd().isAfter(slot.getStart())) {
            errors.add("The end of the slot must be after its start");
        } else if (!slot.getStart().toLocalDate().equals(slot.getEnd().toLocalDate())) {
            errors.add("The slot must be inside a single day");
        } else if (!slot.getEnd().equals(slot.getStart().plusMinutes(testType.getDurationMinutes()))) {
            errors.add("The duration of the slot must match the duration of the test type "
                    + testType.getId());
        } else if (!startOnGrid(slot.getStart(), testType, requester)) {
            errors.add("The start of the slot must be on the grid of the schedule of the room "
                    + testType.getRoom());
        }
        if (!testType.getRoom().equals(slot.getRoom())) {
            errors.add("The room " + slot.getRoom() + " is not the room of the test type " + testType.getId());
        }
        if (slot.getStart().isBefore(LocalDateTime.now(clock))) {
            errors.add("The slot " + MOMENT.format(slot.getStart()) + " is in the past");
        }
        if (!insideSchedule(slot, testType.getRoom(), requester)) {
            errors.add("The slot " + MOMENT.format(slot.getStart()) + " is not inside the schedule of the room "
                    + testType.getRoom());
        }
        if (!isFree(slot, ignoredAppointmentId)) {
            errors.add("The slot " + MOMENT.format(slot.getStart()) + " is not free");
        }
        return errors;
    }

    /**
     * True if the start of the slot is a multiple of the duration of the test type from the start of the schedule of
     * the room, for at least one active schedule of that room. The requester is used to read the schedules of C2.
     *
     * @param start the start of the slot
     * @param testType the test type whose room and duration define the grid
     * @param requester the user asking for the schedules
     * @return {@code true} if the start is on the grid of some active schedule of the room
     */
    private boolean startOnGrid(LocalDateTime start, TestType testType, String requester) throws AccessDeniedException {
        for (Schedule schedule : schedulesOf(testType.getRoom(), requester)) {
            if (schedule.getDaysOfWeek().contains(start.getDayOfWeek())) {
                LocalDateTime gridStart = LocalDateTime.of(start.toLocalDate(), schedule.getStartTime());
                long minutesFromGrid = start.toLocalTime().toSecondOfDay() / 60
                        - gridStart.toLocalTime().toSecondOfDay() / 60;
                if (minutesFromGrid >= 0
                        && minutesFromGrid % testType.getDurationMinutes() == 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean insideSchedule(TimeSlot slot, String room, String requester) throws AccessDeniedException {
        for (Schedule schedule : schedulesOf(room, requester)) {
            if (schedule.getDaysOfWeek().contains(slot.getStart().getDayOfWeek())
                    && !slot.getStart().toLocalTime().isBefore(schedule.getStartTime())
                    && !slot.getEnd().toLocalTime().isAfter(schedule.getEndTime())) {
                return true;
            }
        }
        return false;
    }

    private List<Schedule> schedulesOf(String room, String requester) throws AccessDeniedException {
        List<Schedule> schedules = systemParameterService.getSchedules(requester);
        return schedules.stream()
                .filter(schedule -> room.equals(schedule.getResource()) && schedule.isActive())
                .toList();
    }

    private boolean isFree(TimeSlot slot, String ignoredAppointmentId) {
        return appointments.findByDateAndRoom(slot.getStart().toLocalDate(), slot.getRoom()).stream()
                .filter(appointment -> appointment.getStatus() != AppointmentStatus.CANCELLED)
                .filter(appointment -> !appointment.getAppointmentId().equals(ignoredAppointmentId))
                .noneMatch(appointment -> overlaps(appointment, slot));
    }

    private static boolean overlaps(Appointment appointment, TimeSlot slot) {
        return appointment.getStart().isBefore(slot.getEnd()) && slot.getStart().isBefore(appointment.getEnd());
    }

    private String nextAppointmentId() {
        String id;
        do {
            id = String.format("APT-%04d", lastAppointmentNumber.incrementAndGet());
        } while (appointments.findById(id) != null);
        return id;
    }

    /**
     * Saves each appointment again as it was before being cancelled and marks its need as booked in C4 (UC12, D78).
     * First every appointment is saved, then every need is marked, in the same order.
     *
     * @param requester the admissions staff member who discharges the patient
     * @param originals the appointments as they were before the cancellation
     * @throws AccessDeniedException when C4 denies the requester
     * @throws ValidationException when C4 rejects the change of a need
     */
    private void putBack(String requester, List<Appointment> originals)
            throws AccessDeniedException, ValidationException {
        for (Appointment original : originals) {
            appointments.save(original);
        }
        for (Appointment original : originals) {
            orderService.markSchedulingNeedBooked(requester, original.getNeedId());
        }
    }

    /**
     * Puts the need of a cancelled appointment back to pending in C4. Admissions staff check first whether C4 already
     * lists it as pending; a patient relying on {@code USE_PATIENT_PORTAL} calls {@code markSchedulingNeedPending}
     * directly because C4 only accepts {@code USE_PATIENT_PORTAL} on that method (D53).
     *
     * @param requester the user who cancels
     * @param needId the id of the scheduling need of the appointment
     * @param staff {@code true} if the requester has {@code MANAGE_APPOINTMENTS}
     * @throws AccessDeniedException when C4 denies the requester
     * @throws ValidationException when C4 rejects the change
     */
    private void releaseNeed(String requester, String needId, boolean staff)
            throws AccessDeniedException, ValidationException {
        if (staff) {
            for (SchedulingNeed pending : orderService.getPendingSchedulingNeeds(requester)) {
                if (needId.equals(pending.getNeedId())) {
                    return;
                }
            }
        }
        orderService.markSchedulingNeedPending(requester, needId);
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }
}
