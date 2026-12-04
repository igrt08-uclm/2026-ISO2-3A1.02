package es.uclm.esi.iso2.server.reports.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.IValidatedReportImagingReader;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.reports.contracts.IPatientProcedureReadService;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.PerformedProcedureSummary;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ValidatedProcedureReport;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.reports.persistence.IAddendumRepository;
import es.uclm.esi.iso2.server.reports.persistence.IDiagnosticReportRepository;
import es.uclm.esi.iso2.server.reports.persistence.IProcedureExecutionRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Reads of C7 for the patient portal (UC03, D70): the procedures performed on the patient linked to the requester,
 * their validated reports and their imaging studies. Every operation requires the role {@code PATIENT} and the
 * permission {@code USE_PATIENT_PORTAL}; a denied attempt is registered as {@code ACCESS_DENIED}. A successful read
 * registers nothing here: the caller registers its own event, and C2 registers the read of a study. The reports and the
 * addenda must be the repositories that {@link DiagnosticReportService} writes to.
 */
public class PatientProcedureReadService implements IPatientProcedureReadService {
    private static final String PATIENT_ROLE = "PATIENT";
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String NO_LINKED_PATIENT = "No patient record is linked to this user account";
    private static final String UNAVAILABLE = "Procedure unavailable.";

    private final IProcedureExecutionRepository executions;
    private final IDiagnosticReportRepository reports;
    private final IAddendumRepository addenda;
    private final IValidatedReportImagingReader imagingReader;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;

    /**
     * Creates the service.
     *
     * @param executions where UC10 keeps the executions
     * @param reports where UC09 keeps the reports
     * @param addenda where UC09 keeps the addenda
     * @param imagingReader the contract of C2 that reads the study of a validated report
     * @param roleManagementService the contract of C1 for the roles, the permissions and the linked patient
     * @param auditRecorder the contract of C1 for the denied attempts
     */
    public PatientProcedureReadService(IProcedureExecutionRepository executions, IDiagnosticReportRepository reports,
            IAddendumRepository addenda, IValidatedReportImagingReader imagingReader,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder) {
        this.executions = executions;
        this.reports = reports;
        this.addenda = addenda;
        this.imagingReader = imagingReader;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
    }

    @Override
    public List<PerformedProcedureSummary> listPerformedProcedures(String requester)
            throws AccessDeniedException, ValidationException {
        String patientId = checkAccessAndFindPatient(requester);
        return executions.findAll().stream()
                .filter(execution -> execution.isPerformed() && patientId.equals(execution.getPatientId()))
                .sorted(Comparator.comparing(ProcedureExecution::getExecutedAt).reversed())
                .map(execution -> new PerformedProcedureSummary(execution.getExecutionId(), execution.getExecutedAt(),
                        execution.getTestTypeId(), execution.getPhysician(),
                        validatedReport(execution) != null))
                .toList();
    }

    @Override
    public Optional<ValidatedProcedureReport> readValidatedReport(String requester, String executionId)
            throws AccessDeniedException, ValidationException {
        String patientId = checkAccessAndFindPatient(requester);
        DiagnosticReport report = validatedReport(ownPerformedExecution(patientId, executionId));
        if (report == null) {
            return Optional.empty();
        }
        return Optional.of(new ValidatedProcedureReport(report, addenda.findByReport(report.getReportId())));
    }

    @Override
    public Optional<ImagingStudy> readProcedureStudy(String requester, String executionId)
            throws AccessDeniedException, ValidationException {
        String patientId = checkAccessAndFindPatient(requester);
        ProcedureExecution execution = ownPerformedExecution(patientId, executionId);
        if (validatedReport(execution) == null) {
            return Optional.empty();
        }
        try {
            return imagingReader.readStudyForValidatedReport(requester, execution.getAppointmentId());
        } catch (ValidationException e) {
            return Optional.empty();
        }
    }

    /** Checks the role and the permission, and returns the id of the linked patient. */
    private String checkAccessAndFindPatient(String requester) throws AccessDeniedException, ValidationException {
        if (!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL) || !hasPatientRole(requester)) {
            auditRecorder.register(requester, DENIED, USE_PATIENT_PORTAL);
            throw new AccessDeniedException(requester);
        }
        String patientId = roleManagementService.getLinkedPatientId(requester);
        if (patientId == null || patientId.isBlank()) {
            throw new ValidationException(List.of(NO_LINKED_PATIENT));
        }
        return patientId;
    }

    /** Tells whether the requester has the {@code PATIENT} role in C1. */
    private boolean hasPatientRole(String requester) {
        return roleManagementService.getRoles(requester).stream().anyMatch(role -> PATIENT_ROLE.equals(role.getId()));
    }

    /** Returns the performed execution of the patient; a missing, foreign or unperformed one gives the same error. */
    private ProcedureExecution ownPerformedExecution(String patientId, String executionId)
            throws ValidationException {
        if (executionId == null || executionId.isBlank()) {
            throw new ValidationException(List.of("The procedure is required"));
        }
        ProcedureExecution execution = executions.findById(executionId);
        if (execution == null || !execution.isPerformed() || !patientId.equals(execution.getPatientId())) {
            throw new ValidationException(List.of(UNAVAILABLE));
        }
        return execution;
    }

    /** Returns the validated report of the execution, or null if it has none or it is still a draft. */
    private DiagnosticReport validatedReport(ProcedureExecution execution) {
        DiagnosticReport report = reports.findByExecution(execution.getExecutionId());
        return report != null && report.getStatus() == ReportStatus.VALIDATED ? report : null;
    }
}
