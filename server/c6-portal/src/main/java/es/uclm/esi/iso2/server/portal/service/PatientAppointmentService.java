package es.uclm.esi.iso2.server.portal.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.portal.contracts.IPatientAppointmentService;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequest;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.portal.persistence.IRescheduleRequestRepository;
import es.uclm.esi.iso2.server.portal.persistence.InMemoryRescheduleRequestRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lets a patient see, confirm, ask to reschedule and cancel their own upcoming appointments, and lets the admissions
 * staff read and handle the reschedule requests (UC01, Control_PatientAppointments). Patients need
 * {@code USE_PATIENT_PORTAL} and act only on the appointments of the patient linked to their account (D48);
 * admissions staff need {@code MANAGE_APPOINTMENTS}. Denied attempts are registered as {@code ACCESS_DENIED}, and the
 * actions as {@code APPOINTMENTS_ACCESSED}, {@code APPOINTMENT_CONFIRMED}, {@code RESCHEDULE_REQUESTED},
 * {@code APPOINTMENT_CANCELLED} and {@code RESCHEDULE_REQUEST_HANDLED}. Appointments are never deleted (D-022).
 */
public class PatientAppointmentService implements IPatientAppointmentService {
    private static final String MANAGE_APPOINTMENTS = "MANAGE_APPOINTMENTS";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String ACCESSED = "APPOINTMENTS_ACCESSED";
    private static final String CONFIRMED = "APPOINTMENT_CONFIRMED";
    private static final String CANCELLED = "APPOINTMENT_CANCELLED";
    private static final String REQUESTED = "RESCHEDULE_REQUESTED";
    private static final String HANDLED = "RESCHEDULE_REQUEST_HANDLED";
    private static final String PATIENT = "PATIENT:";
    private static final String APPOINTMENT = "APPOINTMENT:";
    private static final String RESCHEDULE_REQUEST = "RESCHEDULE_REQUEST:";
    private static final int MAX_TEXT_LENGTH = 500;

    private final IRescheduleRequestRepository requests;
    private final IAppointmentService appointmentService;
    private final ISystemParameterService systemParameterService;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Clock clock;

    /**
     * Creates the service with the given repository and clock.
     *
     * @param requests where the reschedule requests are kept
     * @param appointmentService the contract of C5, to read, confirm and cancel the appointments
     * @param systemParameterService the contract of C2, to read the test types
     * @param roleManagementService used to know the permissions and the linked patient of the requester (C1)
     * @param auditRecorder where the actions and the denied attempts are registered (contract of C1)
     * @param clock gives the current moment, to know which appointments are in the past
     */
    public PatientAppointmentService(IRescheduleRequestRepository requests, IAppointmentService appointmentService,
            ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder, Clock clock) {
        this.requests = requests;
        this.appointmentService = appointmentService;
        this.systemParameterService = systemParameterService;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    /**
     * Creates the service with an empty in-memory repository (D-030) and the clock of the system.
     *
     * @param appointmentService the contract of C5
     * @param systemParameterService the contract of C2
     * @param roleManagementService the contract of C1 for the permissions and the linked patient
     * @param auditRecorder the contract of C1 for the audit log
     */
    public PatientAppointmentService(IAppointmentService appointmentService,
            ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder) {
        this(new InMemoryRescheduleRequestRepository(), appointmentService, systemParameterService,
                roleManagementService, auditRecorder, Clock.systemDefaultZone());
    }

    /**
     * Lists the upcoming booked or rescheduled appointments of the patient linked to the requester (UC01). If the test
     * type of an appointment cannot be read (access denied or invalid), the appointment is still listed, with an empty
     * name and preparation.
     */
    @Override
    public List<PatientAppointmentView> getMyUpcomingAppointments(String requester)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, USE_PATIENT_PORTAL);
        String patientId = linkedPatientId(requester);
        LocalDateTime now = LocalDateTime.now(clock);
        List<Appointment> upcoming = appointmentService.getAppointmentsOfPatient(requester, patientId).stream()
                .filter(appointment -> isListable(appointment.getStatus()))
                .filter(appointment -> appointment.getStart().isAfter(now))
                .sorted(Comparator.comparing(Appointment::getStart))
                .toList();
        List<PatientAppointmentView> views = new ArrayList<>();
        for (Appointment appointment : upcoming) {
            String name = "";
            String preparation = "";
            try {
                TestType testType = systemParameterService.getTestType(requester, appointment.getTestTypeId());
                name = testType.getName();
                preparation = testType.getPreparation();
            } catch (AccessDeniedException | ValidationException e) {
                // The appointment is listed anyway, with an empty name and preparation.
            }
            boolean pending = requests.findPendingByAppointment(appointment.getAppointmentId()) != null;
            views.add(new PatientAppointmentView(appointment, name, preparation, pending));
        }
        auditRecorder.register(requester, ACCESSED, PATIENT + patientId);
        return views;
    }

    @Override
    public Appointment confirmAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, USE_PATIENT_PORTAL);
        Appointment current = findManageable(requester, linkedPatientId(requester), appointmentId);
        boolean alreadyConfirmed = current.isConfirmedByPatient();
        Appointment confirmed = appointmentService.confirmAppointment(requester, appointmentId);
        if (!alreadyConfirmed) {
            auditRecorder.register(requester, CONFIRMED, APPOINTMENT + appointmentId);
        }
        return confirmed;
    }

    @Override
    public RescheduleRequest requestReschedule(String requester, String appointmentId, String preferredDates,
            String reason) throws AccessDeniedException, ValidationException {
        checkPermission(requester, USE_PATIENT_PORTAL);
        String patientId = linkedPatientId(requester);
        findManageable(requester, patientId, appointmentId);
        String dates = preferredDates == null ? null : preferredDates.strip();
        String why = reason == null ? null : reason.strip();
        List<String> errors = new ArrayList<>();
        checkText(dates, "Preferred dates", "Preferred dates are required", errors);
        checkText(why, "The reason", "The reason is required", errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        if (requests.findPendingByAppointment(appointmentId) != null) {
            throw fail("There is already a pending reschedule request for this appointment");
        }
        String requestId = String.format("REQ-%04d", requests.findAll().size() + 1);
        RescheduleRequest request = new RescheduleRequest(requestId, appointmentId, patientId,
                LocalDateTime.now(clock), dates, why, RescheduleRequestStatus.PENDING);
        requests.save(request);
        auditRecorder.register(requester, REQUESTED, RESCHEDULE_REQUEST + requestId);
        return request;
    }

    @Override
    public Appointment cancelAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, USE_PATIENT_PORTAL);
        findManageable(requester, linkedPatientId(requester), appointmentId);
        Appointment cancelled = appointmentService.cancelAppointment(requester, appointmentId);
        auditRecorder.register(requester, CANCELLED, APPOINTMENT + appointmentId);
        return cancelled;
    }

    @Override
    public List<RescheduleRequest> getPendingRescheduleRequests(String requester) throws AccessDeniedException {
        checkPermission(requester, MANAGE_APPOINTMENTS);
        return requests.findPending();
    }

    @Override
    public RescheduleRequest markRescheduleRequestHandled(String requester, String requestId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, MANAGE_APPOINTMENTS);
        if (requestId == null || requestId.isBlank()) {
            throw fail("The reschedule request is required");
        }
        RescheduleRequest request = requests.findById(requestId);
        if (request == null) {
            throw fail("There is no reschedule request with the id " + requestId);
        }
        if (request.getStatus() != RescheduleRequestStatus.PENDING) {
            throw fail("The reschedule request " + requestId + " is already handled");
        }
        RescheduleRequest handled = request.handled();
        requests.save(handled);
        auditRecorder.register(requester, HANDLED, RESCHEDULE_REQUEST + requestId);
        return handled;
    }

    /** Registers the denial and throws if the requester does not have the permission. */
    private void checkPermission(String requester, String permission) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, permission)) {
            auditRecorder.register(requester, DENIED, permission);
            throw new AccessDeniedException(requester);
        }
    }

    /** Returns the id of the patient linked to the requester, or fails if there is none (D48). */
    private String linkedPatientId(String requester) throws ValidationException {
        String patientId = roleManagementService.getLinkedPatientId(requester);
        if (patientId == null || patientId.isBlank()) {
            throw fail("No patient record is linked to this user account");
        }
        return patientId;
    }

    /** Returns the appointment of the patient with that id if it can be modified, or fails with the reason. */
    private Appointment findManageable(String requester, String patientId, String appointmentId)
            throws AccessDeniedException, ValidationException {
        if (appointmentId == null || appointmentId.isBlank()) {
            throw fail("The appointment is required");
        }
        Appointment found = appointmentService.getAppointmentsOfPatient(requester, patientId).stream()
                .filter(appointment -> appointmentId.equals(appointment.getAppointmentId()))
                .findFirst()
                .orElseThrow(() -> fail("The appointment " + appointmentId + " was not found for your account"));
        if (found.getStatus() == AppointmentStatus.CANCELLED) {
            throw fail("Cancelled appointments cannot be modified");
        }
        if (!found.getStart().isAfter(LocalDateTime.now(clock))) {
            throw fail("Past appointments cannot be modified");
        }
        if (!isListable(found.getStatus())) {
            throw fail("Executed appointments cannot be modified");
        }
        return found;
    }

    /** Only booked and rescheduled appointments are listed and can be managed by the patient. */
    private static boolean isListable(AppointmentStatus status) {
        return status == AppointmentStatus.BOOKED || status == AppointmentStatus.RESCHEDULED;
    }

    /** Adds to the errors the reasons why a free text of a reschedule request is not valid. */
    private static void checkText(String text, String label, String requiredMessage, List<String> errors) {
        if (text == null || text.isBlank()) {
            errors.add(requiredMessage);
        } else if (text.length() > MAX_TEXT_LENGTH) {
            errors.add(label + " must be at most " + MAX_TEXT_LENGTH + " characters");
        }
    }

    /** Creates the exception with one reason. */
    private static ValidationException fail(String message) {
        return new ValidationException(List.of(message));
    }
}
