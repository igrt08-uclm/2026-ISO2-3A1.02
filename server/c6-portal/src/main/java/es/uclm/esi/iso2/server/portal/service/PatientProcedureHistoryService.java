package es.uclm.esi.iso2.server.portal.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.portal.contracts.IPatientProcedureHistoryService;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureDetail;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureSummary;
import es.uclm.esi.iso2.common.portal.domain.PatientReportAddendum;
import es.uclm.esi.iso2.common.reports.contracts.IPatientProcedureReadService;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.PerformedProcedureSummary;
import es.uclm.esi.iso2.common.reports.domain.ValidatedProcedureReport;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Lets a patient consult the history of their completed diagnostic procedures and open one of them (UC03, C6 1.4.0).
 * Both operations need the {@code PATIENT} role and {@code USE_PATIENT_PORTAL}; denied attempts are registered as
 * {@code ACCESS_DENIED}. The procedures are read from C7 for the patient linked to the requester and each consultation
 * is registered as {@code PROCEDURE_HISTORY_ACCESSED} or {@code PROCEDURE_ACCESSED} (D69). The images come from C7,
 * which checks the ownership and the validated status before asking C2 for them (D70).
 */
public class PatientProcedureHistoryService implements IPatientProcedureHistoryService {
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String HISTORY_ACCESSED = "PROCEDURE_HISTORY_ACCESSED";
    private static final String PROCEDURE_ACCESSED = "PROCEDURE_ACCESSED";
    private static final String PATIENT = "PATIENT:";

    private final IPatientProcedureReadService procedureReadService;
    private final PatientPortalSupport portalSupport;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;

    /**
     * Creates the procedure history portal service with its cross-component dependencies (UC03).
     *
     * @param procedureReadService the contract of C7 to read the performed procedures, reports and studies of the patient
     * @param systemParameterService the contract of C2 to resolve the name of each test type
     * @param roleManagementService the contract of C1 to check permissions, roles and the linked patient
     * @param auditRecorder the contract of C1 to register consultations and denied attempts
     */
    public PatientProcedureHistoryService(IPatientProcedureReadService procedureReadService,
            ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder) {
        this.procedureReadService = procedureReadService;
        this.portalSupport = new PatientPortalSupport(roleManagementService, systemParameterService);
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
    }

    /**
     * Returns the completed procedures of the patient linked to the requester, newest first (UC03).
     *
     * @param requester the username of the patient
     * @return the procedures performed on the patient, newest first; empty if there are none
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if the account is not linked to a patient
     */
    @Override
    public List<PatientProcedureSummary> getCompletedProcedureHistory(String requester)
            throws AccessDeniedException, ValidationException {
        checkPortalAccess(requester);
        String patientId = portalSupport.linkedPatientId(requester);
        List<PerformedProcedureSummary> rows = new ArrayList<>(procedureReadService.listPerformedProcedures(requester));
        rows.sort(Comparator.comparing(PerformedProcedureSummary::getExecutedAt).reversed());
        List<PatientProcedureSummary> entries = new ArrayList<>();
        for (PerformedProcedureSummary row : rows) {
            entries.add(new PatientProcedureSummary(row.getExecutionId(), row.getExecutedAt(),
                    portalSupport.testTypeName(requester, row.getTestTypeId()), row.getPhysician(),
                    row.isValidatedReportAvailable()));
        }
        auditRecorder.register(requester, HISTORY_ACCESSED, PATIENT + patientId);
        return entries;
    }

    /**
     * Returns the report of one completed procedure of the patient linked to the requester, or an empty optional if
     * its report is not validated yet (UC03). Images are requested only for a validated report.
     *
     * @param requester the username of the patient
     * @param executionId the identifier of the execution
     * @return the report, addenda and image references of the procedure, or empty if its report is not validated yet
     * @throws AccessDeniedException if the requester is not an active user with the {@code PATIENT} role and
     *         {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if the user account has no linked patient record, or {@code executionId} is blank,
     *         or the execution is missing, belongs to another patient or was not performed ("Procedure
     *         unavailable.")
     */
    @Override
    public Optional<PatientProcedureDetail> openProcedure(String requester, String executionId)
            throws AccessDeniedException, ValidationException {
        checkPortalAccess(requester);
        portalSupport.linkedPatientId(requester);
        Optional<ValidatedProcedureReport> validated = procedureReadService.readValidatedReport(requester, executionId);
        auditRecorder.register(requester, PROCEDURE_ACCESSED, executionId);
        if (validated.isEmpty()) {
            return Optional.empty();
        }
        Optional<ImagingStudy> study = procedureReadService.readProcedureStudy(requester, executionId);
        List<String> imageReferences = study.map(ImagingStudy::getImageReferences).orElse(List.of());
        DiagnosticReport report = validated.get().getReport();
        List<PatientReportAddendum> addenda = new ArrayList<>();
        for (Addendum addendum : validated.get().getAddenda()) {
            addenda.add(new PatientReportAddendum(addendum.getAddedAt(), addendum.getAuthor(), addendum.getText()));
        }
        return Optional.of(new PatientProcedureDetail(executionId, report.getFindings(), report.getImpression(),
                addenda, imageReferences, study.isEmpty()));
    }

    /** Checks the portal permission and the patient role, registering and throwing on denial. */
    private void checkPortalAccess(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL)
                || !portalSupport.hasPatientRole(requester)) {
            auditRecorder.register(requester, DENIED, USE_PATIENT_PORTAL);
            throw new AccessDeniedException(requester);
        }
    }
}
