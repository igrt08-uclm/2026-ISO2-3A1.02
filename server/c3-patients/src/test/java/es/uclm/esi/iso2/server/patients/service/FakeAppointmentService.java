package es.uclm.esi.iso2.server.patients.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.PatientCancellation;
import es.uclm.esi.iso2.common.appointments.domain.PendingNeedView;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Test double of {@link IAppointmentService} (C5) for the discharge tests of {@link PatientService} (UC12, #282).
 * Only {@link #cancelAppointmentsOfPatient(String, String)} and
 * {@link #restorePatientCancellation(String, PatientCancellation)} are implemented; calls are appended to a shared
 * timeline and restore invocations are recorded with their exact arguments.
 */
class FakeAppointmentService implements IAppointmentService {
    /** One recorded call to {@link #restorePatientCancellation(String, PatientCancellation)}. */
    record RestoreCall(String requester, PatientCancellation cancellation) {
    }

    private final List<String> timeline;
    private final List<String> cancelCalls = new ArrayList<>();
    private final List<RestoreCall> restoreCalls = new ArrayList<>();

    private PatientCancellation nextCancellation;
    private ValidationException cancelValidationFailure;
    private AccessDeniedException cancelAccessDeniedFailure;

    FakeAppointmentService(List<String> timeline) {
        this.timeline = timeline;
    }

    void returnCancellation(PatientCancellation cancellation) {
        this.nextCancellation = cancellation;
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

    List<String> cancelCalls() {
        return cancelCalls;
    }

    List<RestoreCall> restoreCalls() {
        return restoreCalls;
    }

    void clearCalls() {
        cancelCalls.clear();
        restoreCalls.clear();
    }

    @Override
    public PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException {
        String call = "C5.cancelAppointmentsOfPatient(" + requester + "," + patientId + ")";
        cancelCalls.add(call);
        timeline.add(call);
        if (cancelValidationFailure != null) {
            throw cancelValidationFailure;
        }
        if (cancelAccessDeniedFailure != null) {
            throw cancelAccessDeniedFailure;
        }
        return nextCancellation != null ? nextCancellation : new PatientCancellation(patientId, List.of(), List.of());
    }

    @Override
    public void restorePatientCancellation(String requester, PatientCancellation cancellation) {
        restoreCalls.add(new RestoreCall(requester, cancellation));
        timeline.add("C5.restorePatientCancellation(" + requester + "," + cancellation.getPatientId() + ")");
    }

    @Override
    public List<PendingNeedView> getPendingSchedulingNeeds(String requester) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public List<TimeSlot> getFreeSlots(String requester, String testTypeId, LocalDate fromDate, LocalDate toDate) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public Appointment bookAppointment(String requester, String needId, TimeSlot slot) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public Appointment rescheduleAppointment(String requester, String appointmentId, TimeSlot newSlot) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public Appointment confirmAppointment(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public Appointment cancelAppointment(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public List<Appointment> getAppointments(String requester) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public List<Appointment> getAppointmentsOfPatient(String requester, String patientId) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public Appointment getAppointment(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public Appointment markAppointmentExecuted(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C3");
    }
}
