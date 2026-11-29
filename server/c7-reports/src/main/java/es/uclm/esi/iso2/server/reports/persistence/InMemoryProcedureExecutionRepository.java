package es.uclm.esi.iso2.server.reports.persistence;

import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Keeps the procedure executions in memory (D-030), so they are lost when the program closes. */
public class InMemoryProcedureExecutionRepository implements IProcedureExecutionRepository {
    private final Map<String, ProcedureExecution> executions = new LinkedHashMap<>();

    @Override
    public ProcedureExecution findById(String executionId) {
        return executions.get(executionId);
    }

    @Override
    public ProcedureExecution findByAppointment(String appointmentId) {
        return executions.values().stream()
                .filter(execution -> Objects.equals(execution.getAppointmentId(), appointmentId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<ProcedureExecution> findByPhysician(String physician) {
        return executions.values().stream()
                .filter(execution -> Objects.equals(execution.getPhysician(), physician))
                .toList();
    }

    @Override
    public List<ProcedureExecution> findAll() {
        return List.copyOf(executions.values());
    }

    @Override
    public void save(ProcedureExecution execution) {
        executions.put(execution.getExecutionId(), execution);
    }
}
