package es.uclm.esi.iso2.server.orders.service;

import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentReadService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Test double of {@link IAppointmentReadService} (C5, #350). Only {@code findActiveAppointmentByNeed} is used by
 * {@link OrderTrackingService}; the other reads are not used by C4.
 */
class FakeAppointmentReadService implements IAppointmentReadService {
    private final Map<String, Appointment> activeByNeed = new HashMap<>();

    /** Sets the active appointment of a need. */
    void activeFor(String needId, Appointment appointment) {
        activeByNeed.put(needId, appointment);
    }

    @Override
    public Optional<Appointment> findActiveAppointmentByNeed(String requester, String needId) {
        return Optional.ofNullable(activeByNeed.get(needId));
    }

    @Override
    public List<Appointment> findAppointmentsByNeedIds(String requester, Collection<String> needIds) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public List<Appointment> findAppointmentsInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
            String testTypeId, String room) {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public Map<AppointmentStatus, Integer> countAppointmentsByStatus(String requester, LocalDate fromDate,
            LocalDate toDate) {
        throw new UnsupportedOperationException("Not used by C4");
    }
}
