package es.uclm.esi.iso2.server.patients.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.PatientCancellation;
import es.uclm.esi.iso2.common.appointments.domain.WaitlistEntry;
import es.uclm.esi.iso2.common.orders.contracts.IClinicalOrderService;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.patients.contracts.DuplicatePatientException;
import es.uclm.esi.iso2.common.patients.contracts.IPatientContactReader;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.contracts.IPatientStatisticsReadService;
import es.uclm.esi.iso2.common.patients.domain.DischargeResult;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.PatientContact;
import es.uclm.esi.iso2.common.patients.domain.PatientCounts;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.patients.persistence.IPatientRepository;
import es.uclm.esi.iso2.server.patients.persistence.InMemoryPatientRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Manages the demographic data of the patients (UC12), including patient discharge. Every operation checks that the
 * requester is an active user with the permission {@code MANAGE_PATIENTS}, validates the data, never deletes, and
 * registers every access, change, cancellation and discharge in the audit log (D26). Discharging a patient cancels
 * their scheduled appointments, waitlist entries and pending scheduling needs through C5 and C4 (all or nothing)
 * before deactivating the patient record ({@code active = false}). The search and the read of a patient also accept
 * an active user with {@code ORDER_PROCEDURES} (UC06 and UC07) or {@code MANAGE_APPOINTMENTS} (UC13, UC15 and UC14);
 * the read of a patient also accepts {@code RECORD_EXECUTIONS} (UC10) and {@code WRITE_REPORTS} (UC09). The server
 * gives each patient its id ({@code P-0001}, {@code P-0002}...). Two reads for other components are the exception:
 * {@code getPatientContact} needs no permission and writes no audit entry (internal read of the reminder timer, D93),
 * and {@code countPatients} needs {@code GENERATE_STATISTICS}, audits a denial and writes nothing on success.
 */
public final class PatientService
        implements IPatientService, IPatientContactReader, IPatientStatisticsReadService {
    private static final String MANAGE_PATIENTS = "MANAGE_PATIENTS";
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String MANAGE_APPOINTMENTS = "MANAGE_APPOINTMENTS";
    private static final String RECORD_EXECUTIONS = "RECORD_EXECUTIONS";
    private static final String WRITE_REPORTS = "WRITE_REPORTS";
    private static final String GENERATE_STATISTICS = "GENERATE_STATISTICS";
    private static final String ACCESSED = "PATIENT_ACCESSED";
    private static final String REGISTERED = "PATIENT_REGISTERED";
    private static final String MODIFIED = "PATIENT_MODIFIED";
    private static final String ACCESS_DENIED = "PATIENT_ACCESS_DENIED";
    private static final String APPOINTMENT_CANCELLED = "APPOINTMENT_CANCELLED";
    private static final String WAITLIST_REMOVED = "WAITLIST_REMOVED";
    private static final String SCHEDULING_NEED_CANCELLED = "SCHEDULING_NEED_CANCELLED";
    private static final String PATIENT_DISCHARGED = "PATIENT_DISCHARGED";
    private static final String PATIENTS = "patients";
    private static final String PATIENT = "PATIENT:";
    private static final String APPOINTMENTS_RESOURCE = "APPOINTMENTS:";
    private static final String WAITLIST_RESOURCE = "WAITLIST:";
    private static final String NEEDS_RESOURCE = "NEEDS:";
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+$");
    private static final LocalDate EARLIEST_BIRTH = LocalDate.of(1900, 1, 1);
    private static final Pattern PHONE_DIGITS = Pattern.compile("\\d{9,15}");

    private final IPatientRepository patients;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final IAppointmentService appointmentService;
    private final IClinicalOrderService clinicalOrderService;
    private int lastNumber;

    /**
     * Creates the service with the given repository.
     *
     * @param patients where the patients are kept
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where every access and change is registered (contract of C1)
     */
    public PatientService(IPatientRepository patients, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder) {
        this(patients, roleManagementService, auditRecorder, null, null);
    }

    /**
     * Creates the service with the given repository and the C5 and C4 services needed for patient discharge (UC12).
     *
     * @param patients where the patients are kept
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where every access and change is registered (contract of C1)
     * @param appointmentService used to cancel or restore the patient's appointments and waitlist entries (contract of
     *        C5)
     * @param clinicalOrderService used to cancel the patient's pending scheduling needs (contract of C4)
     */
    public PatientService(IPatientRepository patients, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder, IAppointmentService appointmentService,
            IClinicalOrderService clinicalOrderService) {
        this.patients = patients;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.appointmentService = appointmentService;
        this.clinicalOrderService = clinicalOrderService;
        this.lastNumber = highestNumber(patients);
    }

    /** The highest number of the ids {@code P-0001}... that the repository already has, or 0 if there are none. */
    private static int highestNumber(IPatientRepository repository) {
        int highest = 0;
        for (Patient existing : repository.search("")) {
            String id = existing.getPatientId();
            if (id != null && id.startsWith("P-") && id.substring(2).chars().allMatch(Character::isDigit)
                    && id.length() > 2 && id.length() <= 10) {
                highest = Math.max(highest, Integer.parseInt(id.substring(2)));
            }
        }
        return highest;
    }

    /**
     * Creates the service with an empty in-memory repository (D-030).
     *
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where every access and change is registered (contract of C1)
     */
    public PatientService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder) {
        this(new InMemoryPatientRepository(), roleManagementService, auditRecorder);
    }

    /**
     * Creates the service with an empty in-memory repository (D-030) and the C5 and C4 services needed for patient
     * discharge (UC12).
     *
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where every access and change is registered (contract of C1)
     * @param appointmentService used to cancel or restore the patient's appointments and waitlist entries (contract of
     *        C5)
     * @param clinicalOrderService used to cancel the patient's pending scheduling needs (contract of C4)
     */
    public PatientService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
            IAppointmentService appointmentService, IClinicalOrderService clinicalOrderService) {
        this(new InMemoryPatientRepository(), roleManagementService, auditRecorder, appointmentService,
                clinicalOrderService);
    }

    /**
     * Loads three invented example patients, only if the system starts with no patients at all. It is called when the
     * program starts, not by a user, so it does not need a permission and it is not registered in the audit log.
     */
    public void loadSeedData() {
        if (patients.search("").isEmpty()) {
            PatientSeedData.patients().forEach(this::saveNew);
        }
    }

    @Override
    public List<Patient> searchPatients(String requester, String filters) throws AccessDeniedException {
        checkReadPermission(requester, PATIENTS);
        List<Patient> found = patients.search(filters);
        auditRecorder.register(requester, ACCESSED, PATIENTS);
        return found;
    }

    @Override
    public Patient getPatient(String requester, String patientId) throws AccessDeniedException, ValidationException {
        checkPatientReadPermission(requester, resourceOf(patientId));
        Patient patient = existing(patientId);
        auditRecorder.register(requester, ACCESSED, resourceOf(patientId));
        return patient;
    }

    @Override
    public Patient registerPatient(String requester, Patient patient)
            throws AccessDeniedException, ValidationException, DuplicatePatientException {
        checkPermission(requester, PATIENTS);
        List<String> errors = validate(patient);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Patient duplicate = findDuplicate(patient.getIdentifier());
        if (duplicate != null) {
            auditRecorder.register(requester, ACCESSED, resourceOf(duplicate.getPatientId()));
            throw new DuplicatePatientException(duplicate);
        }
        Patient saved = saveNew(patient);
        auditRecorder.register(requester, REGISTERED, resourceOf(saved.getPatientId()));
        return saved;
    }

    @Override
    public Patient modifyPatient(String requester, String patientId, Patient patient)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, resourceOf(patientId));
        Patient current = existing(patientId);
        List<String> errors = validate(patient);
        if (patient != null && !identifierKey(current.getIdentifier()).equals(identifierKey(patient.getIdentifier()))) {
            errors.add("The identifier cannot be changed");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Patient saved = new Patient(current.getPatientId(), current.getIdentifier(), clean(patient.getNationalId()),
                clean(patient.getFullName()), patient.getDateOfBirth(), patient.getSex(), clean(patient.getAddress()),
                clean(patient.getPhone()), clean(patient.getEmail()), current.isActive());
        patients.save(saved);
        auditRecorder.register(requester, MODIFIED, resourceOf(saved.getPatientId()));
        return saved;
    }

    @Override
    public DischargeResult dischargePatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, resourceOf(patientId));
        if (patientId == null || patientId.isBlank()) {
            throw new ValidationException(List.of("The patient is required"));
        }
        Patient current = existing(patientId);
        if (!current.isActive()) {
            throw new ValidationException(List.of("The patient " + patientId + " is already discharged"));
        }
        if (appointmentService == null || clinicalOrderService == null) {
            throw new IllegalStateException("Appointment and clinical order services are required");
        }
        PatientCancellation cancellation = cancelAppointments(requester, patientId);
        List<SchedulingNeed> cancelledNeeds = cancelPendingNeeds(requester, patientId, cancellation);
        Patient discharged = new Patient(current.getPatientId(), current.getIdentifier(), current.getNationalId(),
                current.getFullName(), current.getDateOfBirth(), current.getSex(), current.getAddress(),
                current.getPhone(), current.getEmail(), false);
        List<String> cancelledAppointmentIds = cancellation.getCancelledAppointments().stream()
                .map(Appointment::getAppointmentId).toList();
        List<String> removedWaitlistEntryIds = cancellation.getRemovedEntries().stream()
                .map(WaitlistEntry::getEntryId).toList();
        List<String> cancelledNeedIds = cancelledNeeds.stream()
                .map(SchedulingNeed::getNeedId).toList();
        DischargeResult result = new DischargeResult(discharged, cancelledAppointmentIds, removedWaitlistEntryIds,
                cancelledNeedIds);
        patients.save(discharged);
        registerIfNotEmpty(requester, APPOINTMENT_CANCELLED, APPOINTMENTS_RESOURCE, cancelledAppointmentIds);
        registerIfNotEmpty(requester, WAITLIST_REMOVED, WAITLIST_RESOURCE, removedWaitlistEntryIds);
        registerIfNotEmpty(requester, SCHEDULING_NEED_CANCELLED, NEEDS_RESOURCE, cancelledNeedIds);
        auditRecorder.register(requester, PATIENT_DISCHARGED, resourceOf(discharged.getPatientId()));
        return result;
    }

    /** Cancels the patient's scheduled appointments and waitlist entries in C5, wrapping failures (UC12). */
    private PatientCancellation cancelAppointments(String requester, String patientId) throws ValidationException {
        try {
            return appointmentService.cancelAppointmentsOfPatient(requester, patientId);
        } catch (AccessDeniedException | ValidationException e) {
            throw dischargeFailed(patientId, e);
        }
    }

    /** Cancels the patient's pending scheduling needs in C4, rolling back C5 on failure (UC12). */
    private List<SchedulingNeed> cancelPendingNeeds(String requester, String patientId,
            PatientCancellation cancellation) throws ValidationException {
        try {
            return clinicalOrderService.cancelPendingNeedsOfPatient(requester, patientId);
        } catch (AccessDeniedException | ValidationException e) {
            ValidationException thrown = dischargeFailed(patientId, e);
            restoreSilently(requester, cancellation, thrown);
            throw thrown;
        }
    }

    /** Undoes the C5 cancellation and attaches any rollback failure as suppressed on the discharge error (UC12). */
    private void restoreSilently(String requester, PatientCancellation cancellation, ValidationException thrown) {
        try {
            appointmentService.restorePatientCancellation(requester, cancellation);
        } catch (AccessDeniedException | ValidationException restoreEx) {
            thrown.addSuppressed(restoreEx);
        }
    }

    /** Builds the discharge failure exception with the design message from the C5/C4 cause (UC12). */
    private static ValidationException dischargeFailed(String patientId, Exception cause) {
        String reason = cause.getMessage() == null ? "" : cause.getMessage();
        return new ValidationException(List.of("The patient " + patientId
                + " could not be discharged because their appointments could not be cancelled: " + reason));
    }

    /** Registers a discharge cancellation event in the audit log only when the id list is non-empty (UC12). */
    private void registerIfNotEmpty(String requester, String action, String prefix, List<String> ids) {
        if (!ids.isEmpty()) {
            auditRecorder.register(requester, action, prefix + String.join(",", ids));
        }
    }

    /** Gives the patient the next id, cleans its text and saves it. It is the way to add a patient, also for the seed. */
    Patient saveNew(Patient data) {
        lastNumber++;
        Patient saved = new Patient(String.format("P-%04d", lastNumber), clean(data.getIdentifier()),
                clean(data.getNationalId()), clean(data.getFullName()), data.getDateOfBirth(), data.getSex(),
                clean(data.getAddress()), clean(data.getPhone()), clean(data.getEmail()), true);
        patients.save(saved);
        return saved;
    }

    /** The patient with the same identifier, ignoring case, every space and {@code -} (R-02), or {@code null}. */
    private Patient findDuplicate(String identifier) {
        String wanted = identifierKey(identifier);
        for (Patient existing : patients.search("")) {
            if (identifierKey(existing.getIdentifier()).equals(wanted)) {
                return existing;
            }
        }
        return null;
    }

    /** The identifier as it is compared: without case, spaces or {@code -}, so {@code HC 1} and {@code hc-1} match. */
    private static String identifierKey(String identifier) {
        return clean(identifier).replaceAll("[\\s-]", "").toLowerCase(Locale.ROOT);
    }

    @Override
    public PatientContact getPatientContact(String patientId) {
        Patient patient = patientId == null || patientId.isBlank() ? null : patients.findById(patientId);
        if (patient == null) {
            return null;
        }
        return new PatientContact(patient.getPatientId(), patient.getFullName(), patient.getEmail(),
                patient.getPhone(), patient.isActive());
    }

    @Override
    public PatientCounts countPatients(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, GENERATE_STATISTICS)) {
            auditRecorder.register(requester, ACCESS_DENIED, PATIENTS);
            throw new AccessDeniedException(requester);
        }
        List<Patient> all = patients.findAll();
        int active = (int) all.stream().filter(Patient::isActive).count();
        return new PatientCounts(active, all.size() - active);
    }

    /** The requester must exist, be active and have MANAGE_PATIENTS; if not, it is registered and denied. */
    private void checkPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, MANAGE_PATIENTS)) {
            auditRecorder.register(requester, ACCESS_DENIED, resource);
            throw new AccessDeniedException(requester);
        }
    }

    /**
     * Checks a search or a read of a patient: the requester must be an active user with {@code MANAGE_PATIENTS},
     * {@code ORDER_PROCEDURES} or {@code MANAGE_APPOINTMENTS}; if not, the denial is registered with the resource and
     * the access is denied, as in {@link #checkPermission(String, String)}.
     *
     * @param requester the username of the user who reads; it may be {@code null}
     * @param resource the resource that is read, registered if the access is denied
     * @throws AccessDeniedException if the requester has none of the three permissions
     */
    private void checkReadPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, MANAGE_PATIENTS)
                && !roleManagementService.hasPermission(requester, ORDER_PROCEDURES)
                && !roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)) {
            auditRecorder.register(requester, ACCESS_DENIED, resource);
            throw new AccessDeniedException(requester);
        }
    }

    /**
     * Checks the read of one patient: the requester must be an active user with {@code MANAGE_PATIENTS},
     * {@code ORDER_PROCEDURES}, {@code MANAGE_APPOINTMENTS}, {@code RECORD_EXECUTIONS} (UC10) or
     * {@code WRITE_REPORTS} (UC09); if not, the denial is registered with the resource and the access is denied. The
     * search does not accept the last two ({@link #checkReadPermission(String, String)}).
     *
     * @param requester the username of the user who reads; it may be {@code null}
     * @param resource the resource that is read, registered if the access is denied
     * @throws AccessDeniedException if the requester has none of the five permissions
     */
    private void checkPatientReadPermission(String requester, String resource) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, MANAGE_PATIENTS)
                && !roleManagementService.hasPermission(requester, ORDER_PROCEDURES)
                && !roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)
                && !roleManagementService.hasPermission(requester, RECORD_EXECUTIONS)
                && !roleManagementService.hasPermission(requester, WRITE_REPORTS)) {
            auditRecorder.register(requester, ACCESS_DENIED, resource);
            throw new AccessDeniedException(requester);
        }
    }

    private Patient existing(String patientId) throws ValidationException {
        Patient patient = patientId == null ? null : patients.findById(patientId);
        if (patient == null) {
            throw new ValidationException(List.of("There is no patient with the id " + patientId));
        }
        return patient;
    }

    private static String resourceOf(String patientId) {
        return patientId == null ? PATIENTS : PATIENT + patientId;
    }

    private List<String> validate(Patient patient) {
        List<String> errors = new ArrayList<>();
        if (patient == null) {
            errors.add("The patient is required");
            return errors;
        }
        if (clean(patient.getIdentifier()).isEmpty()) {
            errors.add("The identifier is required");
        }
        if (clean(patient.getFullName()).isEmpty()) {
            errors.add("The full name is required");
        }
        if (patient.getDateOfBirth() == null) {
            errors.add("The date of birth is required");
        } else if (patient.getDateOfBirth().isAfter(LocalDate.now())) {
            errors.add("The date of birth cannot be in the future");
        } else if (patient.getDateOfBirth().isBefore(EARLIEST_BIRTH)) {
            errors.add("The date of birth cannot be before 01/01/1900");
        }
        if (patient.getSex() == null) {
            errors.add("The sex is required");
        }
        String email = clean(patient.getEmail());
        if (!email.isEmpty() && !EMAIL.matcher(email).matches()) {
            errors.add("The e-mail must have the form name@domain.ext");
        }
        String phone = clean(patient.getPhone());
        if (!phone.isEmpty() && !PHONE_DIGITS.matcher(digitsOf(phone)).matches()) {
            errors.add("The phone must have 9 to 15 digits");
        }
        return errors;
    }

    /** The phone without its spaces and without a leading plus sign. */
    private static String digitsOf(String phone) {
        String withoutSpaces = phone.replace(" ", "");
        return withoutSpaces.startsWith("+") ? withoutSpaces.substring(1) : withoutSpaces;
    }

    private static String clean(String text) {
        return text == null ? "" : text.strip();
    }
}
