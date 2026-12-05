package es.uclm.esi.iso2.server.statistics.service;

import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IAuditStatisticsReadService;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.AuditActivitySummary;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentReadService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.contracts.IOrderStatisticsReadService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
import es.uclm.esi.iso2.common.orders.domain.OrderWithNeeds;
import es.uclm.esi.iso2.common.patients.contracts.IPatientStatisticsReadService;
import es.uclm.esi.iso2.common.patients.domain.PatientCounts;
import es.uclm.esi.iso2.common.reports.contracts.IExecutionStatusReadService;
import es.uclm.esi.iso2.common.reports.domain.ExecutionStatistics;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.lang.reflect.Proxy;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Hand-written fakes and builders shared by the tests of C9. Every fake records its calls. */
final class TestSupport {
    private TestSupport() {
    }

    /** One entry written to the audit recorder. */
    record Audit(String author, String action, String target) {
    }

    /** Audit recorder that keeps the entries in a list. */
    static final class AuditLog implements IAuditRecorder {
        final List<Audit> entries = new ArrayList<>();

        @Override
        public void register(String author, String action, String targetResource) {
            entries.add(new Audit(author, action, targetResource));
        }
    }

    /** Role service where only the given grants "user:PERMISSION" exist. */
    static IRoleManagementService roles(String... grants) {
        Set<String> allowed = Set.of(grants);
        return (IRoleManagementService) Proxy.newProxyInstance(IRoleManagementService.class.getClassLoader(),
                new Class<?>[] { IRoleManagementService.class }, (proxy, method, args) -> {
                    if (method.getName().equals("hasPermission")) {
                        return allowed.contains(args[0] + ":" + args[1]);
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    /** Fake of the order reads of C4. */
    static final class FakeOrders implements IOrderStatisticsReadService {
        List<OrderWithNeeds> ownOrders = List.of();
        Map<String, ClinicalOrder> ordersByNeed = Map.of();
        int count;
        RuntimeException failure;
        final List<String> calls = new ArrayList<>();
        final List<String> requestedNeedIds = new ArrayList<>();

        @Override
        public List<OrderWithNeeds> getOwnOrdersInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
                String testTypeId) {
            calls.add("getOwnOrdersInPeriod:" + requester + ":" + fromDate + ":" + toDate + ":" + testTypeId);
            if (failure != null) {
                throw failure;
            }
            return ownOrders;
        }

        @Override
        public Map<String, ClinicalOrder> getOrdersByNeedIds(String requester, Collection<String> needIds) {
            calls.add("getOrdersByNeedIds:" + requester);
            requestedNeedIds.addAll(needIds);
            Map<String, ClinicalOrder> found = new HashMap<>();
            for (String needId : needIds) {
                if (ordersByNeed.containsKey(needId)) {
                    found.put(needId, ordersByNeed.get(needId));
                }
            }
            return found;
        }

        @Override
        public int countOrdersInPeriod(String requester, LocalDate fromDate, LocalDate toDate) {
            calls.add("countOrdersInPeriod:" + requester + ":" + fromDate + ":" + toDate);
            if (failure != null) {
                throw failure;
            }
            return count;
        }
    }

    /** Fake of the appointment reads of C5. */
    static final class FakeAppointments implements IAppointmentReadService {
        List<Appointment> all = List.of();
        Map<AppointmentStatus, Integer> statusCounts = Map.of();
        RuntimeException failure;
        final List<String> calls = new ArrayList<>();

        @Override
        public Optional<Appointment> findActiveAppointmentByNeed(String requester, String needId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Appointment> findAppointmentsByNeedIds(String requester, Collection<String> needIds) {
            calls.add("findAppointmentsByNeedIds:" + requester);
            if (failure != null) {
                throw failure;
            }
            return all.stream().filter(a -> needIds.contains(a.getNeedId())).toList();
        }

        @Override
        public List<Appointment> findAppointmentsInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
                String testTypeId, String room) {
            calls.add("findAppointmentsInPeriod:" + requester + ":" + fromDate + ":" + toDate + ":" + testTypeId + ":"
                    + room);
            if (failure != null) {
                throw failure;
            }
            return all.stream()
                    .filter(a -> !a.getStart().toLocalDate().isBefore(fromDate)
                            && !a.getStart().toLocalDate().isAfter(toDate))
                    .filter(a -> testTypeId == null || testTypeId.equals(a.getTestTypeId()))
                    .filter(a -> room == null || room.equals(a.getRoom()))
                    .toList();
        }

        @Override
        public Map<AppointmentStatus, Integer> countAppointmentsByStatus(String requester, LocalDate fromDate,
                LocalDate toDate) {
            calls.add("countAppointmentsByStatus:" + requester + ":" + fromDate + ":" + toDate);
            if (failure != null) {
                throw failure;
            }
            return statusCounts;
        }
    }

    /** Fake of the parameter service of C2: only schedules and test types are used by C9. */
    static final class FakeParameters {
        List<Schedule> schedules = List.of();
        Map<String, TestType> testTypes = Map.of();
        final List<String> calls = new ArrayList<>();

        ISystemParameterService service() {
            return (ISystemParameterService) Proxy.newProxyInstance(ISystemParameterService.class.getClassLoader(),
                    new Class<?>[] { ISystemParameterService.class }, (proxy, method, args) -> {
                        calls.add(method.getName());
                        if (method.getName().equals("getSchedules")) {
                            return schedules;
                        }
                        if (method.getName().equals("getTestType")) {
                            TestType type = testTypes.get((String) args[1]);
                            if (type == null) {
                                throw new ValidationException(List.of("There is no test type with the id " + args[1]));
                            }
                            return type;
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });
        }
    }

    /** Fake of the patient counts of C3. */
    static final class FakePatients implements IPatientStatisticsReadService {
        PatientCounts counts = new PatientCounts(0, 0);
        RuntimeException failure;
        final List<String> calls = new ArrayList<>();

        @Override
        public PatientCounts countPatients(String requester) {
            calls.add("countPatients:" + requester);
            if (failure != null) {
                throw failure;
            }
            return counts;
        }
    }

    /** Fake of the execution statistics of C7. */
    static final class FakeExecution implements IExecutionStatusReadService {
        ExecutionStatistics statistics = new ExecutionStatistics(0, 0);
        final List<String> calls = new ArrayList<>();

        @Override
        public Optional<ReportStatus> getReportStatusByAppointment(String requester, String appointmentId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public ExecutionStatistics getExecutionStatistics(String requester, LocalDate fromDate, LocalDate toDate) {
            calls.add("getExecutionStatistics:" + requester + ":" + fromDate + ":" + toDate);
            return statistics;
        }
    }

    /** Fake of the audit statistics read of C1. */
    static final class FakeAuditReads implements IAuditStatisticsReadService {
        List<AuditActivitySummary> entries = List.of();
        final List<String> calls = new ArrayList<>();

        @Override
        public List<AuditActivitySummary> getAuditEntriesForStatistics(String requester, LocalDate fromDate,
                LocalDate toDate) {
            calls.add("getAuditEntriesForStatistics:" + requester + ":" + fromDate + ":" + toDate);
            return entries;
        }
    }

    /** Builds an appointment of one day, with its start and end hour. */
    static Appointment appointment(String id, String needId, String testTypeId, String room, LocalDate day,
            LocalTime start, LocalTime end, AppointmentStatus status) {
        return new Appointment(id, needId, "P1", testTypeId, room, "doc1", LocalDateTime.of(day, start),
                LocalDateTime.of(day, end), status);
    }

    /** Builds a diagnostic order created on the given day. */
    static ClinicalOrder order(String id, String testTypeId, String requester, LocalDate created) {
        return new DiagnosticOrder(id, "P1", testTypeId, requester, "Indication", "Justification", created, "PR1");
    }

    /** Builds an active schedule of a room. */
    static Schedule schedule(String room, Set<DayOfWeek> days, int startHour, int endHour) {
        return new Schedule(room, new TreeSet<>(days), LocalTime.of(startHour, 0), LocalTime.of(endHour, 0), true);
    }
}
