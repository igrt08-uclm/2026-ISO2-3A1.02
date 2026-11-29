package es.uclm.esi.iso2.server.reports.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.contracts.IDailyScheduleService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.ScheduleEntry;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.reports.contracts.IProcedureExecutionService;
import es.uclm.esi.iso2.common.reports.domain.ExecutionFormView;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.reports.persistence.IProcedureExecutionRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryProcedureExecutionRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Records the execution of the procedures and their incidents (UC10, Control_RecordExecution). Every operation needs
 * {@code RECORD_EXECUTIONS}; denied attempts are registered as {@code ACCESS_DENIED} (D58). A physician only executes
 * the appointments of their own worklist, and each appointment is executed once (D61); the appointment becomes
 * {@code EXECUTED} (D62). The accesses and actions are registered as {@code WORKLIST_ACCESSED},
 * {@code EXECUTION_RECORDED} and {@code INCIDENT_RECORDED}.
 */
public class ProcedureExecutionService implements IProcedureExecutionService {
    private static final String RECORD_EXECUTIONS = "RECORD_EXECUTIONS";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String WORKLIST_ACCESSED = "WORKLIST_ACCESSED";
    private static final String EXECUTION_RECORDED = "EXECUTION_RECORDED";
    private static final String INCIDENT_RECORDED = "INCIDENT_RECORDED";
    private static final int MAX_CONTRAST_LENGTH = 100;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;

    private final IProcedureExecutionRepository executions;
    private final IDailyScheduleService dailyScheduleService;
    private final IAppointmentService appointmentService;
    private final IPatientService patientService;
    private final ISystemParameterService systemParameterService;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Clock clock;
    private final AtomicInteger lastExecutionNumber = new AtomicInteger();

    /**
     * Creates the service with the given repository and clock.
     *
     * @param executions where the executions are kept
     * @param dailyScheduleService the contract of C5, to read the worklist of the physician
     * @param appointmentService the contract of C5, to read the appointment and mark it as executed
     * @param patientService the contract of C3, to read the patient
     * @param systemParameterService the contract of C2, to read the test type
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where the accesses, the executions and the denied attempts are registered (contract of C1)
     * @param clock gives the moment of the execution
     */
    public ProcedureExecutionService(IProcedureExecutionRepository executions,
            IDailyScheduleService dailyScheduleService, IAppointmentService appointmentService,
            IPatientService patientService, ISystemParameterService systemParameterService,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder, Clock clock) {
        this.executions = executions;
        this.dailyScheduleService = dailyScheduleService;
        this.appointmentService = appointmentService;
        this.patientService = patientService;
        this.systemParameterService = systemParameterService;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    /**
     * Creates the service with an empty in-memory repository (D-030) and the clock of the system.
     *
     * @param dailyScheduleService the contract of C5 for the worklist
     * @param appointmentService the contract of C5 for the appointments
     * @param patientService the contract of C3
     * @param systemParameterService the contract of C2
     * @param roleManagementService the contract of C1 for the permissions
     * @param auditRecorder the contract of C1 for the audit log
     */
    public ProcedureExecutionService(IDailyScheduleService dailyScheduleService,
            IAppointmentService appointmentService, IPatientService patientService,
            ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder) {
        this(new InMemoryProcedureExecutionRepository(), dailyScheduleService, appointmentService, patientService,
                systemParameterService, roleManagementService, auditRecorder, Clock.systemDefaultZone());
    }

    @Override
    public List<ScheduleEntry> getMyWorklist(String requester, LocalDate date)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        if (date == null) {
            throw new ValidationException(List.of("The date is required"));
        }
        List<ScheduleEntry> worklist = dailyScheduleService.getPhysicianWorklist(requester, date, requester).stream()
                .filter(entry -> isPending(entry.getAppointment()))
                .sorted(Comparator.comparing((ScheduleEntry entry) -> entry.getAppointment().getStart()))
                .toList();
        auditRecorder.register(requester, WORKLIST_ACCESSED, "WORKLIST:" + date);
        return worklist;
    }

    @Override
    public ExecutionFormView startExecution(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        Appointment appointment = findAppointment(requester, appointmentId);
        List<String> errors = appointmentErrors(requester, appointment);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Patient patient = patientService.getPatient(requester, appointment.getPatientId());
        TestType testType = systemParameterService.getTestType(requester, appointment.getTestTypeId());
        return new ExecutionFormView(appointment, patient, testType);
    }

    @Override
    public ProcedureExecution recordExecution(String requester, ProcedureExecution execution)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        if (execution == null) {
            throw new ValidationException(List.of("The execution data is required"));
        }
        Appointment appointment = findAppointment(requester, execution.getAppointmentId());
        TestType testType = systemParameterService.getTestType(requester, appointment.getTestTypeId());
        List<String> errors = appointmentErrors(requester, appointment);
        errors.addAll(dataErrors(execution, testType));
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        appointmentService.markAppointmentExecuted(requester, appointment.getAppointmentId());
        ProcedureExecution recorded = completed(requester, execution, appointment, testType);
        executions.save(recorded);
        String target = "EXECUTION:" + recorded.getExecutionId();
        auditRecorder.register(requester, EXECUTION_RECORDED, target);
        if (recorded.isIncident()) {
            auditRecorder.register(requester, INCIDENT_RECORDED, target);
        }
        return recorded;
    }

    /** The requester must have RECORD_EXECUTIONS; if not, the attempt is registered and denied. */
    private void checkPermission(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, RECORD_EXECUTIONS)) {
            auditRecorder.register(requester, DENIED, RECORD_EXECUTIONS);
            throw new AccessDeniedException(requester);
        }
    }

    /** Reads the appointment; without it nothing else can be checked. */
    private Appointment findAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        if (blank(appointmentId)) {
            throw new ValidationException(List.of("The appointment is required"));
        }
        Appointment appointment = appointmentService.getAppointment(requester, appointmentId);
        if (appointment == null) {
            throw new ValidationException(List.of("There is no appointment with the id " + appointmentId));
        }
        return appointment;
    }

    /** Every reason why the requester cannot execute the appointment. */
    private List<String> appointmentErrors(String requester, Appointment appointment) {
        String id = appointment.getAppointmentId();
        List<String> errors = new ArrayList<>();
        if (!Objects.equals(appointment.getPhysician(), requester)) {
            errors.add("The appointment " + id + " is not in your worklist");
        }
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            errors.add("The appointment " + id + " is cancelled");
        }
        if (appointment.getStatus() == AppointmentStatus.EXECUTED || executions.findByAppointment(id) != null) {
            errors.add("The appointment " + id + " has already been executed");
        }
        return errors;
    }

    /** Every error of the data of the form, according to the requirements of the test type. */
    private static List<String> dataErrors(ProcedureExecution execution, TestType testType) {
        List<String> errors = new ArrayList<>();
        if (execution.isPerformed()) {
            if (!blank(testType.getSafetyInfo()) && !execution.isSafetyChecked()) {
                errors.add("The safety checks must be confirmed");
            }
            if (testType.isRequiresConsent() && !execution.isConsentChecked()) {
                errors.add("The patient's consent must be confirmed");
            }
            if (testType.isRequiresContrast()) {
                checkText(errors, execution.getContrastSubstance(), "contrast substance", MAX_CONTRAST_LENGTH);
                checkText(errors, execution.getContrastDose(), "contrast dose", MAX_CONTRAST_LENGTH);
            }
        } else if (!execution.isIncident()) {
            errors.add("A procedure that was not performed needs an incident with the reason");
        }
        if (execution.isIncident()) {
            checkText(errors, execution.getIncidentDescription(), "incident description", MAX_DESCRIPTION_LENGTH);
        }
        return errors;
    }

    /** Adds the error of a mandatory text that is blank or too long. */
    private static void checkText(List<String> errors, String text, String name, int maxLength) {
        if (blank(text)) {
            errors.add("The " + name + " is required");
        } else if (text.length() > maxLength) {
            errors.add("The " + name + " must be at most " + maxLength + " characters");
        }
    }

    /** The execution to store: the server fills its own fields and empties the ones that do not apply. */
    private ProcedureExecution completed(String requester, ProcedureExecution execution, Appointment appointment,
            TestType testType) {
        boolean performed = execution.isPerformed();
        boolean withContrast = performed && testType.isRequiresContrast();
        return new ProcedureExecution(nextExecutionId(), appointment.getAppointmentId(), appointment.getPatientId(),
                appointment.getTestTypeId(), requester, LocalDateTime.now(clock), performed,
                performed && execution.isSafetyChecked(), performed && execution.isConsentChecked(),
                withContrast ? execution.getContrastSubstance() : "",
                withContrast ? execution.getContrastDose() : "",
                execution.isIncident(), execution.isIncident() ? execution.getIncidentDescription() : "");
    }

    private String nextExecutionId() {
        String id;
        do {
            id = String.format("EXE-%04d", lastExecutionNumber.incrementAndGet());
        } while (executions.findById(id) != null);
        return id;
    }

    private static boolean isPending(Appointment appointment) {
        return appointment.getStatus() == AppointmentStatus.BOOKED
                || appointment.getStatus() == AppointmentStatus.RESCHEDULED;
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }
}
