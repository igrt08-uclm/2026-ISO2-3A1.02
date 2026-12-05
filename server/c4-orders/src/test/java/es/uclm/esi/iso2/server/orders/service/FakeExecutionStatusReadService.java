package es.uclm.esi.iso2.server.orders.service;

import es.uclm.esi.iso2.common.reports.contracts.IExecutionStatusReadService;
import es.uclm.esi.iso2.common.reports.domain.ExecutionStatistics;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Test double of {@link IExecutionStatusReadService} (C7). Only {@code getReportStatusByAppointment} is used by
 * {@link OrderTrackingService}: an appointment without a report has no entry.
 */
class FakeExecutionStatusReadService implements IExecutionStatusReadService {
    private final Map<String, ReportStatus> reportByAppointment = new HashMap<>();

    /** Sets the report state of an appointment. */
    void reportFor(String appointmentId, ReportStatus status) {
        reportByAppointment.put(appointmentId, status);
    }

    @Override
    public Optional<ReportStatus> getReportStatusByAppointment(String requester, String appointmentId) {
        return Optional.ofNullable(reportByAppointment.get(appointmentId));
    }

    @Override
    public ExecutionStatistics getExecutionStatistics(String requester, LocalDate fromDate, LocalDate toDate) {
        throw new UnsupportedOperationException("Not used by C4");
    }
}
