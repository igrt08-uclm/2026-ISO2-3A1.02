package es.uclm.esi.iso2.server.orders.service;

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
 * Test double of {@link IAppointmentService} (C5). Only {@code getFreeSlots} is used by {@link OrderTrackingService};
 * it records the calls, so a test can check that C5 was (or was not) reached. The other methods are not used by C4.
 */
class FakeAppointmentService implements IAppointmentService {
    private final List<TimeSlot> freeSlots = new ArrayList<>();
    private AccessDeniedException denial;
    private int freeSlotCalls;
    private String lastTestTypeId;
    private LocalDate lastFromDate;
    private LocalDate lastToDate;

    @Override
    public List<TimeSlot> getFreeSlots(String requester, String testTypeId, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException {
        freeSlotCalls++;
        lastTestTypeId = testTypeId;
        lastFromDate = fromDate;
        lastToDate = toDate;
        if (denial != null) {
            throw denial;
        }
        return List.copyOf(freeSlots);
    }

    /** Sets the free slots that C5 answers. */
    void setFreeSlots(List<TimeSlot> slots) {
        freeSlots.clear();
        freeSlots.addAll(slots);
    }

    /** Makes C5 deny the read of the free slots. */
    void deny(AccessDeniedException exception) {
        denial = exception;
    }

    int freeSlotCalls() {
        return freeSlotCalls;
    }

    String lastTestTypeId() {
        return lastTestTypeId;
    }

    LocalDate lastFromDate() {
        return lastFromDate;
    }

    LocalDate lastToDate() {
        return lastToDate;
    }

    @Override
    public List<PendingNeedView> getPendingSchedulingNeeds(String requester) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public Appointment bookAppointment(String requester, String needId, TimeSlot slot) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public Appointment rescheduleAppointment(String requester, String appointmentId, TimeSlot newSlot) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public Appointment confirmAppointment(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public Appointment cancelAppointment(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public List<Appointment> getAppointments(String requester) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public List<Appointment> getAppointmentsOfPatient(String requester, String patientId) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public Appointment getAppointment(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public Appointment markAppointmentExecuted(String requester, String appointmentId) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public void restorePatientCancellation(String requester, PatientCancellation cancellation) {
        throw new UnsupportedOperationException("Not used by C4");
    }
}
