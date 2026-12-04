package es.uclm.esi.iso2.server.configuration.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineAdminService;
import es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineReadService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.contracts.ITestTypeReader;
import es.uclm.esi.iso2.common.configuration.domain.AppointmentPolicy;
import es.uclm.esi.iso2.common.configuration.domain.Priority;
import es.uclm.esi.iso2.common.configuration.domain.Protocol;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.configuration.persistence.IConfigurationRepository;
import es.uclm.esi.iso2.server.configuration.persistence.InMemoryConfigurationRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Manages the examination catalogue and the other parameters of the system (UC17). Every operation checks that the
 * requester is an active user with the permission {@code CONFIGURE_SYSTEM}, validates the data, deactivates instead
 * of deleting, and registers every change in the audit log. The reads of the test types, schedules, appointment
 * policies and priorities also accept an active user with {@code ORDER_PROCEDURES} (UC06 and UC07) or
 * {@code MANAGE_APPOINTMENTS} (UC13, UC15 and UC14). The reads of the test types and the schedules also accept
 * {@code CONSULT_OWN_METRICS} (UC11) and {@code GENERATE_REPORTS} (UC16), so that C9 reads them without
 * {@code CONFIGURE_SYSTEM}. Reading one test type also accepts {@code USE_PATIENT_PORTAL}
 * (UC01 and UC04), {@code RECORD_EXECUTIONS} (UC10) and {@code WRITE_REPORTS} (UC09). It also keeps one optional
 * clinical guideline per test type, apart from the test type (AN-C6 D74, #300): the administrator reads and changes it
 * with {@code CONFIGURE_SYSTEM} (UC17), and an active patient with {@code USE_PATIENT_PORTAL} reads it (UC05).
 */
public class SystemParameterService implements ISystemParameterService, IClinicalGuidelineReadService,
        IClinicalGuidelineAdminService, ITestTypeReader {
    private static final String CONFIGURE_SYSTEM = "CONFIGURE_SYSTEM";
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String MANAGE_APPOINTMENTS = "MANAGE_APPOINTMENTS";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String RECORD_EXECUTIONS = "RECORD_EXECUTIONS";
    private static final String WRITE_REPORTS = "WRITE_REPORTS";
    private static final String CONSULT_OWN_METRICS = "CONSULT_OWN_METRICS";
    private static final String GENERATE_REPORTS = "GENERATE_REPORTS";
    private static final String PATIENT_ROLE = "PATIENT";
    private static final String CREATED = "PARAMETER_CREATED";
    private static final String UPDATED = "PARAMETER_UPDATED";
    private static final String DEACTIVATED = "PARAMETER_DEACTIVATED";
    private static final String ACCESS_DENIED = "PARAMETER_ACCESS_DENIED";
    private static final String GUIDELINES_ACCESSED = "GUIDELINES_ACCESSED";
    private static final String TEST_TYPE = "TEST_TYPE";
    private static final String PROTOCOL = "PROTOCOL";
    private static final String SCHEDULE = "SCHEDULE";
    private static final String APPOINTMENT_POLICY = "APPOINTMENT_POLICY";
    private static final String PRIORITY = "PRIORITY";

    private final IConfigurationRepository<TestType> testTypes;
    private final IConfigurationRepository<Protocol> protocols;
    private final IConfigurationRepository<Schedule> schedules;
    private final IConfigurationRepository<AppointmentPolicy> policies;
    private final IConfigurationRepository<Priority> priorities;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Map<String, String> clinicalGuidelines;

    /**
     * Creates the service with the given repositories.
     *
     * @param testTypes where the test types are kept
     * @param protocols where the protocols are kept
     * @param schedules where the schedules are kept
     * @param policies where the appointment policies are kept
     * @param priorities where the priorities are kept
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where every change is registered (contract of C1)
     */
    public SystemParameterService(IConfigurationRepository<TestType> testTypes,
            IConfigurationRepository<Protocol> protocols, IConfigurationRepository<Schedule> schedules,
            IConfigurationRepository<AppointmentPolicy> policies, IConfigurationRepository<Priority> priorities,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder) {
        this(testTypes, protocols, schedules, policies, priorities, roleManagementService, auditRecorder,
                new HashMap<>());
    }

    /**
     * Creates the service with the given repositories.
     *
     * @param testTypes where the test types are kept
     * @param protocols where the protocols are kept
     * @param schedules where the schedules are kept
     * @param policies where the appointment policies are kept
     * @param priorities where the priorities are kept
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where every change is registered (contract of C1)
     * @param clinicalGuidelines where the clinical guidelines are kept, by the id of the test type; it is used as it
     *        is, not copied (D-030)
     */
    public SystemParameterService(IConfigurationRepository<TestType> testTypes,
            IConfigurationRepository<Protocol> protocols, IConfigurationRepository<Schedule> schedules,
            IConfigurationRepository<AppointmentPolicy> policies, IConfigurationRepository<Priority> priorities,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
            Map<String, String> clinicalGuidelines) {
        this.testTypes = testTypes;
        this.protocols = protocols;
        this.schedules = schedules;
        this.policies = policies;
        this.priorities = priorities;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clinicalGuidelines = clinicalGuidelines;
    }

    /**
     * Creates the service with empty in-memory repositories (D-030).
     *
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where every change is registered (contract of C1)
     */
    public SystemParameterService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder) {
        this(new InMemoryConfigurationRepository<>(TestType::getId),
                new InMemoryConfigurationRepository<>(Protocol::getId),
                new InMemoryConfigurationRepository<>(Schedule::getResource),
                new InMemoryConfigurationRepository<>(AppointmentPolicy::getId),
                new InMemoryConfigurationRepository<>(Priority::getId), roleManagementService, auditRecorder);
    }

    /**
     * Loads the examination catalogue, its clinical guidelines and the other initial data, only if the system starts
     * with no data at all (D-003). It is called when the program starts, not by a user, so it does not need a
     * permission and it is not registered in the audit log.
     */
    public void loadSeedData() {
        boolean noData = testTypes.findAll().isEmpty() && protocols.findAll().isEmpty()
                && schedules.findAll().isEmpty() && policies.findAll().isEmpty() && priorities.findAll().isEmpty();
        if (noData) {
            ConfigurationSeedData.priorities().forEach(priorities::save);
            ConfigurationSeedData.testTypes().forEach(testTypes::save);
            ConfigurationSeedData.protocols().forEach(protocols::save);
            ConfigurationSeedData.schedules().forEach(schedules::save);
            ConfigurationSeedData.policies().forEach(policies::save);
            clinicalGuidelines.putAll(ConfigurationSeedData.clinicalGuidelines());
        }
    }

    @Override
    public List<TestType> getTestTypes(String requester) throws AccessDeniedException {
        checkReadPermission(requester, TEST_TYPE);
        return testTypes.findAll();
    }

    @Override
    public TestType getTestType(String requester, String testTypeId) throws AccessDeniedException, ValidationException {
        checkTestTypeReadPermission(requester);
        return existing(testTypes, testTypeId, "test type");
    }

    @Override
    public TestType getTestTypeForNotifications(String testTypeId) {
        return blank(testTypeId) ? null : testTypes.findById(testTypeId);
    }

    @Override
    public TestType createTestType(String requester, TestType testType)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, TEST_TYPE);
        List<String> errors = validate(testType);
        if (testType != null && !blank(testType.getId()) && testTypes.findById(testType.getId()) != null) {
            errors.add("A test type with the id " + testType.getId() + " already exists");
        }
        return save(requester, TEST_TYPE, testType == null ? null : testType.getId(), testType, errors, testTypes);
    }

    @Override
    public TestType updateTestType(String requester, String testTypeId, TestType testType)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, TEST_TYPE);
        existing(testTypes, testTypeId, "test type");
        List<String> errors = validate(testType);
        if (testType != null && !testTypeId.equals(testType.getId())) {
            errors.add("The id of a test type cannot be changed");
        }
        return save(requester, TEST_TYPE, testTypeId, testType, errors, testTypes);
    }

    @Override
    public void deactivateTestType(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, TEST_TYPE);
        deactivate(requester, TEST_TYPE, testTypeId, testTypes, "test type", TestType::deactivated,
                TestType::isActive);
    }

    @Override
    public Optional<String> getClinicalGuidelines(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException {
        checkPortalPermission(requester);
        requireTestType(testTypeId);
        auditRecorder.register(requester, GUIDELINES_ACCESSED, TEST_TYPE + ":" + testTypeId);
        return storedGuideline(testTypeId);
    }

    @Override
    public Optional<String> getClinicalGuidelineForAdmin(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, TEST_TYPE);
        requireTestType(testTypeId);
        return storedGuideline(testTypeId);
    }

    @Override
    public Optional<String> saveClinicalGuideline(String requester, String testTypeId, String guideline)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, TEST_TYPE);
        requireTestType(testTypeId);
        String text = guideline == null ? "" : guideline.strip();
        if (text.isEmpty()) {
            clinicalGuidelines.remove(testTypeId);
        } else {
            clinicalGuidelines.put(testTypeId, text);
        }
        auditRecorder.register(requester, UPDATED, TEST_TYPE + ":" + testTypeId);
        return text.isEmpty() ? Optional.empty() : Optional.of(text);
    }

    @Override
    public List<Protocol> getProtocols(String requester) throws AccessDeniedException {
        checkPermission(requester, PROTOCOL);
        return protocols.findAll();
    }

    @Override
    public Protocol saveProtocol(String requester, Protocol protocol)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, PROTOCOL);
        List<String> errors = new ArrayList<>();
        if (protocol == null) {
            errors.add("The protocol is required");
        } else {
            requireText(errors, protocol.getId(), "The id");
            requireText(errors, protocol.getName(), "The name");
        }
        return save(requester, PROTOCOL, protocol == null ? null : protocol.getId(), protocol, errors, protocols);
    }

    @Override
    public void deactivateProtocol(String requester, String protocolId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, PROTOCOL);
        deactivate(requester, PROTOCOL, protocolId, protocols, "protocol", Protocol::deactivated, Protocol::isActive);
    }

    @Override
    public List<Schedule> getSchedules(String requester) throws AccessDeniedException {
        checkReadPermission(requester, SCHEDULE);
        return schedules.findAll();
    }

    @Override
    public Schedule saveSchedule(String requester, Schedule schedule)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, SCHEDULE);
        List<String> errors = new ArrayList<>();
        if (schedule == null) {
            errors.add("The schedule is required");
        } else {
            requireText(errors, schedule.getResource(), "The resource");
            if (schedule.getDaysOfWeek() == null || schedule.getDaysOfWeek().isEmpty()) {
                errors.add("At least one day of the week is required");
            }
            if (schedule.getStartTime() == null || schedule.getEndTime() == null) {
                errors.add("The start and the end time are required");
            } else if (!schedule.getEndTime().isAfter(schedule.getStartTime())) {
                errors.add("The end time must be after the start time");
            }
        }
        return save(requester, SCHEDULE, schedule == null ? null : schedule.getResource(), schedule, errors,
                schedules);
    }

    @Override
    public void deactivateSchedule(String requester, String resource)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, SCHEDULE);
        deactivate(requester, SCHEDULE, resource, schedules, "schedule", Schedule::deactivated, Schedule::isActive);
    }

    @Override
    public List<AppointmentPolicy> getAppointmentPolicies(String requester) throws AccessDeniedException {
        checkReadPermission(requester, APPOINTMENT_POLICY);
        return policies.findAll();
    }

    @Override
    public AppointmentPolicy saveAppointmentPolicy(String requester, AppointmentPolicy policy)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, APPOINTMENT_POLICY);
        List<String> errors = new ArrayList<>();
        if (policy == null) {
            errors.add("The appointment policy is required");
        } else {
            requireText(errors, policy.getId(), "The id");
            requireText(errors, policy.getName(), "The name");
        }
        return save(requester, APPOINTMENT_POLICY, policy == null ? null : policy.getId(), policy, errors, policies);
    }

    @Override
    public void deactivateAppointmentPolicy(String requester, String policyId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, APPOINTMENT_POLICY);
        deactivate(requester, APPOINTMENT_POLICY, policyId, policies, "appointment policy",
                AppointmentPolicy::deactivated, AppointmentPolicy::isActive);
    }

    @Override
    public List<Priority> getPriorities(String requester) throws AccessDeniedException {
        checkReadPermission(requester, PRIORITY);
        return priorities.findAll();
    }

    @Override
    public Priority savePriority(String requester, Priority priority)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, PRIORITY);
        List<String> errors = new ArrayList<>();
        if (priority == null) {
            errors.add("The priority is required");
        } else {
            requireText(errors, priority.getId(), "The id");
            requireText(errors, priority.getName(), "The name");
        }
        return save(requester, PRIORITY, priority == null ? null : priority.getId(), priority, errors, priorities);
    }

    @Override
    public void deactivatePriority(String requester, String priorityId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester, PRIORITY);
        deactivate(requester, PRIORITY, priorityId, priorities, "priority", Priority::deactivated,
                Priority::isActive);
    }

    /** The requester must exist, be active and have CONFIGURE_SYSTEM; if not, it is registered and denied. */
    private void checkPermission(String requester, String group) throws AccessDeniedException {
        if (!canConfigure(requester)) {
            auditRecorder.register(requester, ACCESS_DENIED, group);
            throw new AccessDeniedException(requester);
        }
    }

    /**
     * Checks a read of the test types, schedules, appointment policies or priorities: the requester must be an active
     * user with {@code CONFIGURE_SYSTEM}, {@code ORDER_PROCEDURES} or {@code MANAGE_APPOINTMENTS}; for the test types
     * and the schedules {@code CONSULT_OWN_METRICS} and {@code GENERATE_REPORTS} are also enough. If not, the denial is
     * registered with the group and the access is denied, as in {@link #checkPermission(String, String)}.
     *
     * @param requester the username of the user who reads; it may be {@code null}
     * @param group the group of parameters that is read, registered if the access is denied
     * @throws AccessDeniedException if the requester has none of the permissions that the group accepts
     */
    private void checkReadPermission(String requester, String group) throws AccessDeniedException {
        boolean metricsGroup = TEST_TYPE.equals(group) || SCHEDULE.equals(group);
        if (!canConfigure(requester)
                && !roleManagementService.hasPermission(requester, ORDER_PROCEDURES)
                && !roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)
                && !(metricsGroup && hasMetricsPermission(requester))) {
            auditRecorder.register(requester, ACCESS_DENIED, group);
            throw new AccessDeniedException(requester);
        }
    }

    /**
     * Checks the read of one test type: the permissions of {@link #checkReadPermission(String, String)} or
     * {@code USE_PATIENT_PORTAL}, {@code RECORD_EXECUTIONS} or {@code WRITE_REPORTS}; if the requester has none, the
     * denial is registered with the group of the test types and the access is denied.
     *
     * @param requester the username of the user who reads; it may be {@code null}
     * @throws AccessDeniedException if the requester has none of the permissions that a test type accepts
     */
    private void checkTestTypeReadPermission(String requester) throws AccessDeniedException {
        if (!canConfigure(requester)
                && !roleManagementService.hasPermission(requester, ORDER_PROCEDURES)
                && !roleManagementService.hasPermission(requester, MANAGE_APPOINTMENTS)
                && !hasMetricsPermission(requester)
                && !roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL)
                && !roleManagementService.hasPermission(requester, RECORD_EXECUTIONS)
                && !roleManagementService.hasPermission(requester, WRITE_REPORTS)) {
            auditRecorder.register(requester, ACCESS_DENIED, TEST_TYPE);
            throw new AccessDeniedException(requester);
        }
    }

    /** Tells whether the requester has CONSULT_OWN_METRICS (UC11) or GENERATE_REPORTS (UC16), the readers of C9. */
    private boolean hasMetricsPermission(String requester) {
        return roleManagementService.hasPermission(requester, CONSULT_OWN_METRICS)
                || roleManagementService.hasPermission(requester, GENERATE_REPORTS);
    }

    /** The requester must have USE_PATIENT_PORTAL and the PATIENT role; if not, it is registered and denied. */
    private void checkPortalPermission(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL) || !hasPatientRole(requester)) {
            auditRecorder.register(requester, ACCESS_DENIED, TEST_TYPE);
            throw new AccessDeniedException(requester);
        }
    }

    /** Tells whether the requester has the PATIENT role, by the role id used in C1. */
    private boolean hasPatientRole(String requester) {
        return roleManagementService.getRoles(requester).stream()
                .anyMatch(role -> PATIENT_ROLE.equals(role.getId()));
    }

    /** The id is required and must be the id of a test type, active or deactivated. */
    private void requireTestType(String testTypeId) throws ValidationException {
        if (blank(testTypeId)) {
            throw new ValidationException(List.of("The test type is required"));
        }
        existing(testTypes, testTypeId, "test type");
    }

    /** The stored guideline of the test type, or an empty optional if there is none. */
    private Optional<String> storedGuideline(String testTypeId) {
        return Optional.ofNullable(clinicalGuidelines.get(testTypeId)).filter(text -> !text.isBlank());
    }

    private boolean canConfigure(String requester) {
        if (requester == null) {
            return false;
        }
        boolean activeUser = roleManagementService.getUsers().stream()
                .anyMatch(user -> requester.equals(user.getUsername()) && user.isActive());
        return activeUser && roleManagementService.getPermissions(requester).stream()
                .anyMatch(permission -> CONFIGURE_SYSTEM.equals(permission.getCode()));
    }

    private List<String> validate(TestType testType) {
        List<String> errors = new ArrayList<>();
        if (testType == null) {
            errors.add("The test type is required");
            return errors;
        }
        requireText(errors, testType.getId(), "The id");
        requireText(errors, testType.getName(), "The name");
        requireText(errors, testType.getModality(), "The modality");
        requireText(errors, testType.getRoom(), "The room");
        requireText(errors, testType.getPriority(), "The priority");
        Priority priority = blank(testType.getPriority()) ? null : priorities.findById(testType.getPriority());
        if (!blank(testType.getPriority()) && priority == null) {
            errors.add("The priority " + testType.getPriority() + " does not exist");
        } else if (priority != null && !priority.isActive() && !blank(testType.getId())
                && testTypes.findById(testType.getId()) == null) {
            errors.add("The priority " + testType.getPriority() + " is deactivated");
        }
        if (testType.getDurationMinutes() <= 0) {
            errors.add("The duration must be greater than zero");
        }
        return errors;
    }

    private static void requireText(List<String> errors, String value, String field) {
        if (blank(value)) {
            errors.add(field + " is required");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private <T> T existing(IConfigurationRepository<T> repository, String id, String kind)
            throws ValidationException {
        T entry = id == null ? null : repository.findById(id);
        if (entry == null) {
            throw new ValidationException(List.of("There is no " + kind + " with the id " + id));
        }
        return entry;
    }

    /** Saves the entry if there are no errors, and registers whether it was created or changed. */
    private <T> T save(String requester, String group, String id, T entry, List<String> errors,
            IConfigurationRepository<T> repository) throws ValidationException {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        boolean isNew = repository.findById(id) == null;
        repository.save(entry);
        auditRecorder.register(requester, isNew ? CREATED : UPDATED, group + ":" + id);
        return entry;
    }

    /** Replaces the entry by its deactivated copy; an entry that is already inactive does not change. */
    private <T> void deactivate(String requester, String group, String id, IConfigurationRepository<T> repository,
            String kind, Function<T, T> deactivated, Predicate<T> isActive) throws ValidationException {
        T entry = existing(repository, id, kind);
        if (isActive.test(entry)) {
            repository.save(deactivated.apply(entry));
            auditRecorder.register(requester, DEACTIVATED, group + ":" + id);
        }
    }
}
