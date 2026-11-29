package es.uclm.esi.iso2.server.portal.persistence;

import es.uclm.esi.iso2.common.portal.domain.RescheduleRequest;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Keeps the reschedule requests in memory (D-030), so they are lost when the program closes. */
public class InMemoryRescheduleRequestRepository implements IRescheduleRequestRepository {
    private final Map<String, RescheduleRequest> requests = new LinkedHashMap<>();

    @Override
    public RescheduleRequest findById(String requestId) {
        return requests.get(requestId);
    }

    @Override
    public List<RescheduleRequest> findPending() {
        return requests.values().stream()
                .filter(request -> request.getStatus() == RescheduleRequestStatus.PENDING)
                .toList();
    }

    @Override
    public RescheduleRequest findPendingByAppointment(String appointmentId) {
        return findPending().stream()
                .filter(request -> Objects.equals(request.getAppointmentId(), appointmentId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<RescheduleRequest> findAll() {
        return List.copyOf(requests.values());
    }

    @Override
    public void save(RescheduleRequest request) {
        requests.put(request.getRequestId(), request);
    }
}
