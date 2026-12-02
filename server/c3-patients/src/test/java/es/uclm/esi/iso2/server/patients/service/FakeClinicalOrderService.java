package es.uclm.esi.iso2.server.patients.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.orders.contracts.IClinicalOrderService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.ArrayList;
import java.util.List;

/**
 * Test double of {@link IClinicalOrderService} (C4) for the discharge tests of {@link PatientService} (UC12, #282).
 * Only {@link #cancelPendingNeedsOfPatient(String, String)} is implemented; calls are appended to a shared timeline
 * and an optional callback can inspect state right when C4 is reached.
 */
class FakeClinicalOrderService implements IClinicalOrderService {
    private final List<String> timeline;
    private final List<String> cancelCalls = new ArrayList<>();

    private List<SchedulingNeed> nextNeeds = List.of();
    private ValidationException cancelValidationFailure;
    private AccessDeniedException cancelAccessDeniedFailure;
    private Runnable onCancel;

    FakeClinicalOrderService(List<String> timeline) {
        this.timeline = timeline;
    }

    void returnNeeds(List<SchedulingNeed> needs) {
        this.nextNeeds = List.copyOf(needs);
        this.cancelValidationFailure = null;
        this.cancelAccessDeniedFailure = null;
    }

    void failCancelWith(ValidationException exception) {
        this.cancelValidationFailure = exception;
        this.cancelAccessDeniedFailure = null;
    }

    void failCancelWith(AccessDeniedException exception) {
        this.cancelAccessDeniedFailure = exception;
        this.cancelValidationFailure = null;
    }

    void onCancel(Runnable callback) {
        this.onCancel = callback;
    }

    List<String> cancelCalls() {
        return cancelCalls;
    }

    void clearCalls() {
        cancelCalls.clear();
    }

    @Override
    public List<SchedulingNeed> cancelPendingNeedsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException {
        String call = "C4.cancelPendingNeedsOfPatient(" + requester + "," + patientId + ")";
        cancelCalls.add(call);
        timeline.add(call);
        if (onCancel != null) {
            onCancel.run();
        }
        if (cancelValidationFailure != null) {
            throw cancelValidationFailure;
        }
        if (cancelAccessDeniedFailure != null) {
            throw cancelAccessDeniedFailure;
        }
        return nextNeeds;
    }

    @Override
    public DiagnosticOrder orderDiagnosticProcedure(String requester, DiagnosticOrder order) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public FollowUpOrder orderFollowUp(String requester, FollowUpOrder order) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public List<ClinicalOrder> getOrdersOfPatient(String requester, String patientId) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public List<SchedulingNeed> getPendingSchedulingNeeds(String requester) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public void markSchedulingNeedBooked(String requester, String needId) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public ClinicalOrder getOrder(String requester, String orderId) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public void markSchedulingNeedPending(String requester, String needId) {
        throw new UnsupportedOperationException("Not used by C3");
    }
}
