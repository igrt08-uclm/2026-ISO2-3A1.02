package es.uclm.esi.iso2.common.reports.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.ScheduleEntry;
import es.uclm.esi.iso2.common.reports.domain.ExecutionFormView;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.time.LocalDate;
import java.util.List;

/**
 * Records the execution of the procedures and their incidents (UC10, C7). Every operation needs the permission
 * {@code RECORD_EXECUTIONS}, and a physician only works with the appointments of their own worklist.
 */
public interface IProcedureExecutionService {
    /**
     * Returns the appointments of a day that the physician still has to execute, in time order.
     *
     * @param requester the username of the physician
     * @param date the day of the worklist
     * @return the booked or rescheduled appointments of the physician that day; empty if there are none
     * @throws AccessDeniedException if the requester does not have {@code RECORD_EXECUTIONS}
     * @throws ValidationException if the day is not given, or the data of an appointment cannot be read
     */
    List<ScheduleEntry> getMyWorklist(String requester, LocalDate date)
            throws AccessDeniedException, ValidationException;

    /**
     * Returns the data of the form to record the execution of an appointment.
     *
     * @param requester the username of the physician
     * @param appointmentId the appointment to execute
     * @return the appointment, its patient and its test type
     * @throws AccessDeniedException if the requester does not have {@code RECORD_EXECUTIONS}
     * @throws ValidationException if the appointment does not exist, is not in the worklist of the requester, is
     *     cancelled or has already been executed
     */
    ExecutionFormView startExecution(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException;

    /**
     * Stores the execution of an appointment and marks the appointment as executed.
     *
     * @param requester the username of the physician
     * @param execution the data of the form
     * @return the stored execution, with its identifier
     * @throws AccessDeniedException if the requester does not have {@code RECORD_EXECUTIONS}
     * @throws ValidationException if the appointment cannot be executed or the data does not meet the requirements of
     *     the test type; nothing is stored
     */
    ProcedureExecution recordExecution(String requester, ProcedureExecution execution)
            throws AccessDeniedException, ValidationException;
}
