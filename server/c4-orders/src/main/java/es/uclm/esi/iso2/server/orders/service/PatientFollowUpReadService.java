package es.uclm.esi.iso2.server.orders.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.orders.contracts.IPatientFollowUpReadService;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.OpenFollowUpSchedule;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.orders.persistence.IClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.ISchedulingNeedRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemoryClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemorySchedulingNeedRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Reads the follow-up orders of the patient linked to the requester for the patient portal (UC05, C4 1.1.2). The
 * requester must be an active user with the {@code PATIENT} role and {@code USE_PATIENT_PORTAL}; the patient is
 * resolved from the account, never from a client-supplied id. A denied attempt is registered as
 * {@code ORDER_ACCESS_DENIED} (D30), following the existing C4 service. A successful read is not registered here:
 * C6 owns the {@code FOLLOW_UPS_ACCESSED} entry.
 *
 * <p>The read returns every follow-up order of the patient, even one with no open needs. A need is open when it is
 * {@code PENDING} at any date or {@code BOOKED} with a due date today or later; an overdue {@code BOOKED} need and a
 * {@code CANCELLED} need are excluded (D73). The booked state is read from the need, so this service does not depend
 * on C5 or read an appointment.</p>
 */
public class PatientFollowUpReadService implements IPatientFollowUpReadService {
    private static final String PATIENT_ROLE = "PATIENT";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String DENIED = "ORDER_ACCESS_DENIED";

    private final IClinicalOrderRepository orders;
    private final ISchedulingNeedRepository needs;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Clock clock;

    /**
     * Creates the service with the given repositories and clock.
     *
     * @param orders where the clinical orders are kept
     * @param needs where the scheduling needs are kept
     * @param roleManagementService used to check the role and permission and to resolve the linked patient (C1)
     * @param auditRecorder where the denied attempts are registered (C1)
     * @param clock gives today's date, read once per read
     */
    public PatientFollowUpReadService(IClinicalOrderRepository orders, ISchedulingNeedRepository needs,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder, Clock clock) {
        this.orders = orders;
        this.needs = needs;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    /**
     * Creates the service with empty in-memory repositories (D-030) and the clock of the system.
     *
     * @param roleManagementService used to check the role and permission and to resolve the linked patient (C1)
     * @param auditRecorder where the denied attempts are registered (C1)
     */
    public PatientFollowUpReadService(IRoleManagementService roleManagementService, IAuditRecorder auditRecorder) {
        this(new InMemoryClinicalOrderRepository(), new InMemorySchedulingNeedRepository(), roleManagementService,
                auditRecorder, Clock.systemDefaultZone());
    }

    @Override
    public List<OpenFollowUpSchedule> getOpenFollowUpSchedules(String requester)
            throws AccessDeniedException, ValidationException {
        checkPortalAccess(requester);
        String patientId = linkedPatientId(requester);
        LocalDate today = LocalDate.now(clock);
        return orders.findByPatient(patientId).stream()
                .filter(FollowUpOrder.class::isInstance)
                .map(FollowUpOrder.class::cast)
                .map(order -> new OpenFollowUpSchedule(order, openNeeds(order.getOrderId(), today)))
                .toList();
    }

    /** Checks the permission and the patient role; a failure is registered and denied. */
    private void checkPortalAccess(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL) || !hasPatientRole(requester)) {
            auditRecorder.register(requester, DENIED, USE_PATIENT_PORTAL);
            throw new AccessDeniedException(requester);
        }
    }

    /** Tells whether the requester has the PATIENT role, by the role id used in C1. */
    private boolean hasPatientRole(String requester) {
        return roleManagementService.getRoles(requester).stream()
                .anyMatch(role -> PATIENT_ROLE.equals(role.getId()));
    }

    /** Returns the patient linked to the requester, or fails with the portal validation text. */
    private String linkedPatientId(String requester) throws ValidationException {
        String patientId = roleManagementService.getLinkedPatientId(requester);
        if (patientId == null || patientId.isBlank()) {
            throw new ValidationException(List.of("No patient record is linked to this user account"));
        }
        return patientId;
    }

    /** Returns the open needs of the order, with the D73 filter applied to the service clock's today. */
    private List<SchedulingNeed> openNeeds(String orderId, LocalDate today) {
        return needs.findByOrderId(orderId).stream()
                .filter(need -> isOpen(need, today))
                .toList();
    }

    /**
     * A need is open when it is pending at any date, or booked and due today or later. A cancelled need, when #301
     * adds the status, is not pending or booked and is therefore excluded.
     */
    private static boolean isOpen(SchedulingNeed need, LocalDate today) {
        if (need.getStatus() == SchedulingNeedStatus.PENDING) {
            return true;
        }
        return need.getStatus() == SchedulingNeedStatus.BOOKED && !need.getDueDate().isBefore(today);
    }
}
