package es.uclm.esi.iso2.server.portal.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineReadService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.orders.contracts.IPatientFollowUpReadService;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OpenFollowUpSchedule;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.portal.contracts.IPatientFollowUpService;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpNeedView;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Lets a patient consult the follow-up examinations ordered for them, with the scheduling needs still open, and the
 * clinical guidelines of a test type (UC05, Control of UC05, C6 1.3.0). Both operations need the {@code PATIENT} role
 * and {@code USE_PATIENT_PORTAL}; denied attempts are registered as {@code ACCESS_DENIED}. The follow-up list is read
 * from C4 for the patient linked to the requester (D48) and registered as {@code FOLLOW_UPS_ACCESSED}, even when it is
 * empty; the guideline is read from C2, which registers {@code GUIDELINES_ACCESSED} (D69, D74).
 */
public class PatientFollowUpService implements IPatientFollowUpService {
    private static final String PATIENT_ROLE = "PATIENT";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String ACCESSED = "FOLLOW_UPS_ACCESSED";
    private static final String PATIENT = "PATIENT:";
    private static final String NO_LINKED_PATIENT = "No patient record is linked to this user account";

    private final IPatientFollowUpReadService followUpReadService;
    private final IClinicalGuidelineReadService guidelineReadService;
    private final ISystemParameterService systemParameterService;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;

    /**
     * Creates the follow-up portal service with its cross-component dependencies (UC05).
     *
     * @param followUpReadService the contract of C4 to read the open follow-up schedules of the patient
     * @param guidelineReadService the contract of C2 to read the clinical guidelines of a test type
     * @param systemParameterService the contract of C2 to resolve the name of each test type
     * @param roleManagementService the contract of C1 to check permissions, roles and the linked patient
     * @param auditRecorder the contract of C1 to register consultations and denied attempts
     */
    public PatientFollowUpService(IPatientFollowUpReadService followUpReadService,
            IClinicalGuidelineReadService guidelineReadService, ISystemParameterService systemParameterService,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder) {
        this.followUpReadService = followUpReadService;
        this.guidelineReadService = guidelineReadService;
        this.systemParameterService = systemParameterService;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
    }

    /**
     * Returns the follow-up orders of the patient linked to the requester with their open scheduling needs, in the
     * order of C4 (UC05).
     *
     * @param requester the username of the patient
     * @return the follow-up orders of the patient with their open scheduling needs
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if the account is not linked to a patient
     */
    @Override
    public List<PatientFollowUpView> getMyFollowUps(String requester)
            throws AccessDeniedException, ValidationException {
        checkPortalAccess(requester);
        String patientId = linkedPatientId(requester);
        List<OpenFollowUpSchedule> schedules = followUpReadService.getOpenFollowUpSchedules(requester);
        List<PatientFollowUpView> views = new ArrayList<>();
        for (OpenFollowUpSchedule schedule : schedules) {
            FollowUpOrder order = schedule.getOrder();
            List<PatientFollowUpNeedView> needs = new ArrayList<>();
            for (SchedulingNeed need : schedule.getOpenNeeds()) {
                needs.add(new PatientFollowUpNeedView(need.getDueDate(),
                        need.getStatus() == SchedulingNeedStatus.BOOKED));
            }
            views.add(new PatientFollowUpView(order.getOrderId(), order.getTestTypeId(),
                    testTypeName(requester, order.getTestTypeId()), order.getRecurrenceIntervalMonths(), needs));
        }
        auditRecorder.register(requester, ACCESSED, PATIENT + patientId);
        return views;
    }

    /**
     * Returns the general clinical guideline of a test type, or an empty optional if it has none (UC05).
     *
     * @param requester the username of the patient
     * @param testTypeId the identifier of the test type
     * @return the clinical guideline of the test type, or empty if it has none
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if {@code testTypeId} is blank or there is no test type with that id
     */
    @Override
    public Optional<String> getClinicalGuidelines(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException {
        checkPortalAccess(requester);
        return guidelineReadService.getClinicalGuidelines(requester, testTypeId);
    }

    /** Checks the portal permission and the patient role, registering and throwing on denial. */
    private void checkPortalAccess(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL) || !hasPatientRole(requester)) {
            auditRecorder.register(requester, DENIED, USE_PATIENT_PORTAL);
            throw new AccessDeniedException(requester);
        }
    }

    /** Tells whether the requester has the {@code PATIENT} role in C1. */
    private boolean hasPatientRole(String requester) {
        return roleManagementService.getRoles(requester).stream()
                .anyMatch(role -> PATIENT_ROLE.equals(role.getId()));
    }

    /** Returns the id of the patient linked to the requester, or fails if none is linked. */
    private String linkedPatientId(String requester) throws ValidationException {
        String patientId = roleManagementService.getLinkedPatientId(requester);
        if (patientId == null || patientId.isBlank()) {
            throw new ValidationException(List.of(NO_LINKED_PATIENT));
        }
        return patientId;
    }

    /** Resolves the name of the test type from C2, returning an empty string if the catalogue rejects the id. */
    private String testTypeName(String requester, String testTypeId) throws AccessDeniedException {
        try {
            return systemParameterService.getTestType(requester, testTypeId).getName();
        } catch (ValidationException e) {
            // The follow-up is kept with an empty name when the catalogue cannot resolve the type (Design, #279).
            return "";
        }
    }
}
