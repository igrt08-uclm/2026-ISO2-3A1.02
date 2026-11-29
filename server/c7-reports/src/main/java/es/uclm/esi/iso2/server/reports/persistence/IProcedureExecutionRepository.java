package es.uclm.esi.iso2.server.reports.persistence;

import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import java.util.List;

/** Keeps the procedure executions (UC10). They are never removed (D-022). */
public interface IProcedureExecutionRepository {
    /**
     * Finds an execution by its identifier.
     *
     * @param executionId the identifier of the execution
     * @return the execution, or {@code null} if there is none
     */
    ProcedureExecution findById(String executionId);

    /**
     * Finds the execution of an appointment.
     *
     * @param appointmentId the identifier of the appointment
     * @return its execution, or {@code null} if it has none
     */
    ProcedureExecution findByAppointment(String appointmentId);

    /**
     * Finds the executions recorded by a physician.
     *
     * @param physician the username of the physician
     * @return their executions, in the order they were saved
     */
    List<ProcedureExecution> findByPhysician(String physician);

    /**
     * Returns every execution.
     *
     * @return the executions, in the order they were saved
     */
    List<ProcedureExecution> findAll();

    /**
     * Saves an execution.
     *
     * @param execution the execution to keep
     */
    void save(ProcedureExecution execution);
}
