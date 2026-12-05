package es.uclm.esi.iso2.server.reports.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.IIntegrationManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.reports.contracts.IDiagnosticReportService;
import es.uclm.esi.iso2.common.reports.contracts.IExecutionStatusReadService;
import es.uclm.esi.iso2.common.reports.contracts.IReportNoticeReader;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.reports.domain.ExecutionStatistics;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ReportWorkspaceView;
import es.uclm.esi.iso2.common.reports.domain.ReportableExecutionView;
import es.uclm.esi.iso2.common.reports.domain.ValidatedReportRef;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.reports.persistence.IAddendumRepository;
import es.uclm.esi.iso2.server.reports.persistence.IDiagnosticReportRepository;
import es.uclm.esi.iso2.server.reports.persistence.IProcedureExecutionRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryAddendumRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryDiagnosticReportRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Writes, validates and completes the diagnostic reports (UC09, Control_DiagnosticReports). Every operation needs
 * {@code WRITE_REPORTS}; denied attempts are registered as {@code ACCESS_DENIED} (D58). Only the physician of an
 * execution writes its report, another physician validates it as a second opinion (D65), and a validated report is only
 * completed with addenda (D66). The accesses and actions are registered as {@code REPORTS_ACCESSED},
 * {@code REPORT_SAVED}, {@code REPORT_VALIDATED} and {@code ADDENDUM_ADDED}. It also gives the state of the report of an
 * appointment to UC08 (C4), read-only: that read needs {@code ORDER_PROCEDURES} instead, C4 checks the ownership of
 * the order before it asks, and C7 answers only if the execution was recorded by the requester (empty otherwise).
 */
public class DiagnosticReportService
        implements IDiagnosticReportService, IExecutionStatusReadService, IReportNoticeReader {
    private static final String WRITE_REPORTS = "WRITE_REPORTS";
    private static final String ORDER_PROCEDURES = "ORDER_PROCEDURES";
    private static final String GENERATE_STATISTICS = "GENERATE_STATISTICS";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String REPORTS_ACCESSED = "REPORTS_ACCESSED";
    private static final String REPORT_SAVED = "REPORT_SAVED";
    private static final String REPORT_VALIDATED = "REPORT_VALIDATED";
    private static final String ADDENDUM_ADDED = "ADDENDUM_ADDED";
    private static final int MAX_REPORT_TEXT_LENGTH = 4000;
    private static final int MAX_ADDENDUM_LENGTH = 2000;

    private final IDiagnosticReportRepository reports;
    private final IAddendumRepository addenda;
    private final IProcedureExecutionRepository executions;
    private final IPatientService patientService;
    private final ISystemParameterService systemParameterService;
    private final IIntegrationManagementService integrationManagementService;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Clock clock;
    private final AtomicInteger lastReportNumber = new AtomicInteger();
    private final AtomicInteger lastAddendumNumber = new AtomicInteger();

    /**
     * Creates the service with the given repositories and clock.
     *
     * @param reports where the reports are kept
     * @param addenda where the addenda are kept
     * @param executions where UC10 keeps the executions
     * @param patientService the contract of C3, to read the name of the patient
     * @param systemParameterService the contract of C2, to read the name of the test type
     * @param integrationManagementService the contract of C2, to read the study of RIS/PACS
     * @param roleManagementService used to know the permissions of the requester (contract of C1)
     * @param auditRecorder where the accesses, the actions and the denied attempts are registered (contract of C1)
     * @param clock gives the moment of each action
     */
    public DiagnosticReportService(IDiagnosticReportRepository reports, IAddendumRepository addenda,
            IProcedureExecutionRepository executions, IPatientService patientService,
            ISystemParameterService systemParameterService,
            IIntegrationManagementService integrationManagementService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder, Clock clock) {
        this.reports = reports;
        this.addenda = addenda;
        this.executions = executions;
        this.patientService = patientService;
        this.systemParameterService = systemParameterService;
        this.integrationManagementService = integrationManagementService;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    /**
     * Creates the service with empty in-memory repositories of reports and addenda (D-030) and the clock of the system.
     *
     * @param executions the repository of executions; it must be the one that UC10 writes to
     * @param patientService the contract of C3
     * @param systemParameterService the contract of C2 for the test types
     * @param integrationManagementService the contract of C2 for RIS/PACS
     * @param roleManagementService the contract of C1 for the permissions
     * @param auditRecorder the contract of C1 for the audit log
     */
    public DiagnosticReportService(IProcedureExecutionRepository executions, IPatientService patientService,
            ISystemParameterService systemParameterService,
            IIntegrationManagementService integrationManagementService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder) {
        this(new InMemoryDiagnosticReportRepository(), new InMemoryAddendumRepository(), executions, patientService,
                systemParameterService, integrationManagementService, roleManagementService, auditRecorder,
                Clock.systemDefaultZone());
    }

    @Override
    public List<ReportableExecutionView> getMyReportableExecutions(String requester) throws AccessDeniedException {
        checkPermission(requester);
        List<ReportableExecutionView> rows = new ArrayList<>();
        List<ProcedureExecution> performed = executions.findByPhysician(requester).stream()
                .filter(ProcedureExecution::isPerformed)
                .sorted(Comparator.comparing(ProcedureExecution::getExecutedAt).reversed())
                .toList();
        for (ProcedureExecution execution : performed) {
            rows.add(row(requester, execution, reports.findByExecution(execution.getExecutionId())));
        }
        String patientIds = performed.stream()
                .map(ProcedureExecution::getPatientId)
                .distinct()
                .collect(Collectors.joining(","));
        auditRecorder.register(requester, REPORTS_ACCESSED, "PATIENTS:" + patientIds);
        return rows;
    }

    @Override
    public ReportWorkspaceView openReport(String requester, String executionId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        ProcedureExecution execution = findExecution(executionId);
        DiagnosticReport report = reports.findByExecution(executionId);
        boolean authorMode = Objects.equals(execution.getPhysician(), requester);
        boolean reviewMode = report != null && report.getStatus() == ReportStatus.DRAFT
                && !Objects.equals(report.getAuthor(), requester);
        List<String> errors = performedErrors(execution);
        if (!authorMode && !reviewMode) {
            errors.add(notAssigned("procedure " + executionId));
        }
        throwIfAny(errors);
        List<Addendum> reportAddenda = report == null ? List.of() : addenda.findByReport(report.getReportId());
        return new ReportWorkspaceView(execution, loadStudy(requester, execution), report, reportAddenda);
    }

    @Override
    public DiagnosticReport saveDraft(String requester, String executionId, String findings, String impression,
            List<String> imageReferences) throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        ProcedureExecution execution = findExecution(executionId);
        DiagnosticReport existing = reports.findByExecution(executionId);
        List<String> images = imageReferences == null ? List.of() : imageReferences;
        List<String> errors = performedErrors(execution);
        if (!Objects.equals(execution.getPhysician(), requester)) {
            errors.add(notAssigned("procedure " + executionId));
        }
        if (existing != null && existing.getStatus() == ReportStatus.VALIDATED) {
            errors.add("The report is validated and cannot be edited; add an addendum instead");
        }
        if (blank(findings)) {
            errors.add("The findings are required");
        } else if (findings.length() > MAX_REPORT_TEXT_LENGTH) {
            errors.add("The findings must be at most " + MAX_REPORT_TEXT_LENGTH + " characters");
        }
        if (blank(impression)) {
            errors.add("The impression is required");
        } else if (impression.length() > MAX_REPORT_TEXT_LENGTH) {
            errors.add("The impression must be at most " + MAX_REPORT_TEXT_LENGTH + " characters");
        }
        throwIfAny(errors);
        // Images go last: a rejected call must not read the study in RIS/PACS (D58)
        throwIfAny(imageErrors(requester, execution, images));
        DiagnosticReport draft = new DiagnosticReport(
                existing == null ? nextReportId() : existing.getReportId(),
                executionId,
                execution.getPatientId(),
                existing == null ? requester : existing.getAuthor(),
                existing == null ? LocalDateTime.now(clock) : existing.getCreatedAt(),
                findings, impression, images, ReportStatus.DRAFT, null, null);
        reports.save(draft);
        auditRecorder.register(requester, REPORT_SAVED, "REPORT:" + draft.getReportId());
        return draft;
    }

    @Override
    public List<ReportableExecutionView> getReportsToValidate(String requester) throws AccessDeniedException {
        checkPermission(requester);
        List<DiagnosticReport> drafts = reports.findByStatus(ReportStatus.DRAFT).stream()
                .filter(report -> !Objects.equals(report.getAuthor(), requester))
                .sorted(Comparator.comparing(DiagnosticReport::getCreatedAt))
                .toList();
        List<ReportableExecutionView> rows = new ArrayList<>();
        for (DiagnosticReport draft : drafts) {
            rows.add(row(requester, executions.findById(draft.getExecutionId()), draft));
        }
        String reportIds = drafts.stream()
                .map(DiagnosticReport::getReportId)
                .collect(Collectors.joining(","));
        auditRecorder.register(requester, REPORTS_ACCESSED, "REPORTS:" + reportIds);
        return rows;
    }

    @Override
    public DiagnosticReport validateReport(String requester, String reportId)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        DiagnosticReport report = findReport(reportId);
        List<String> errors = new ArrayList<>();
        if (report.getStatus() == ReportStatus.VALIDATED) {
            errors.add("The report " + reportId + " is already validated");
        }
        if (Objects.equals(report.getAuthor(), requester)) {
            errors.add("You cannot validate your own report; another physician must review it");
        }
        throwIfAny(errors);
        DiagnosticReport validated = report.validated(requester, LocalDateTime.now(clock));
        reports.save(validated);
        auditRecorder.register(requester, REPORT_VALIDATED, "REPORT:" + reportId);
        return validated;
    }

    @Override
    public Addendum addAddendum(String requester, String reportId, String text)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        DiagnosticReport report = findReport(reportId);
        List<String> errors = new ArrayList<>();
        if (report.getStatus() == ReportStatus.DRAFT) {
            errors.add("The report is still a draft; edit the draft instead");
        }
        if (!Objects.equals(executions.findById(report.getExecutionId()).getPhysician(), requester)) {
            errors.add(notAssigned("report " + reportId));
        }
        if (blank(text)) {
            errors.add("The addendum text is required");
        } else if (text.length() > MAX_ADDENDUM_LENGTH) {
            errors.add("The addendum must be at most " + MAX_ADDENDUM_LENGTH + " characters");
        }
        throwIfAny(errors);
        Addendum addendum = new Addendum(nextAddendumId(), reportId, requester, LocalDateTime.now(clock), text);
        addenda.save(addendum);
        auditRecorder.register(requester, ADDENDUM_ADDED, "REPORT:" + reportId);
        return addendum;
    }

    @Override
    public Optional<ReportStatus> getReportStatusByAppointment(String requester, String appointmentId)
            throws AccessDeniedException, ValidationException {
        if (!roleManagementService.hasPermission(requester, ORDER_PROCEDURES)) {
            auditRecorder.register(requester, DENIED, ORDER_PROCEDURES);
            throw new AccessDeniedException(requester);
        }
        if (blank(appointmentId)) {
            throw new ValidationException(List.of("The appointment is required"));
        }
        ProcedureExecution execution = executions.findByAppointment(appointmentId);
        if (execution == null || !requester.equals(execution.getPhysician())) {
            return Optional.empty();
        }
        return Optional.ofNullable(reports.findByExecution(execution.getExecutionId()))
                .map(DiagnosticReport::getStatus);
    }

    @Override
    public ExecutionStatistics getExecutionStatistics(String requester, LocalDate fromDate, LocalDate toDate)
            throws AccessDeniedException, ValidationException {
        if (!roleManagementService.hasPermission(requester, GENERATE_STATISTICS)) {
            auditRecorder.register(requester, DENIED, GENERATE_STATISTICS);
            throw new AccessDeniedException(requester);
        }
        if (fromDate == null || toDate == null) {
            throw new ValidationException(List.of("The period is required."));
        }
        if (toDate.isBefore(fromDate)) {
            throw new ValidationException(List.of("The end date cannot be before the start date."));
        }
        int performed = (int) executions.findAll().stream()
                .filter(ProcedureExecution::isPerformed)
                .filter(execution -> inPeriod(execution.getExecutedAt(), fromDate, toDate))
                .count();
        int validated = (int) reports.findByStatus(ReportStatus.VALIDATED).stream()
                .filter(report -> inPeriod(report.getValidatedAt(), fromDate, toDate))
                .count();
        return new ExecutionStatistics(performed, validated);
    }

    @Override
    public List<ValidatedReportRef> findValidatedReports() {
        return reports.findByStatus(ReportStatus.VALIDATED).stream()
                .sorted(Comparator.comparing(DiagnosticReport::getValidatedAt)
                        .thenComparing(DiagnosticReport::getReportId))
                .map(report -> new ValidatedReportRef(report.getReportId(), report.getPatientId(),
                        report.getValidatedAt()))
                .toList();
    }

    /** Tells whether the day of the moment is between the two dates, both included. */
    private static boolean inPeriod(LocalDateTime moment, LocalDate fromDate, LocalDate toDate) {
        LocalDate day = moment.toLocalDate();
        return !day.isBefore(fromDate) && !day.isAfter(toDate);
    }

    /** The requester must have WRITE_REPORTS; if not, the attempt is registered and denied. */
    private void checkPermission(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, WRITE_REPORTS)) {
            auditRecorder.register(requester, DENIED, WRITE_REPORTS);
            throw new AccessDeniedException(requester);
        }
    }

    /** Reads the execution; without it nothing else can be checked. */
    private ProcedureExecution findExecution(String executionId) throws ValidationException {
        if (blank(executionId)) {
            throw new ValidationException(List.of("The procedure is required"));
        }
        ProcedureExecution execution = executions.findById(executionId);
        if (execution == null) {
            throw new ValidationException(List.of("There is no procedure execution with the id " + executionId));
        }
        return execution;
    }

    /** Reads the report; without it nothing else can be checked. */
    private DiagnosticReport findReport(String reportId) throws ValidationException {
        if (blank(reportId)) {
            throw new ValidationException(List.of("The report is required"));
        }
        DiagnosticReport report = reports.findById(reportId);
        if (report == null) {
            throw new ValidationException(List.of("There is no report with the id " + reportId));
        }
        return report;
    }

    /** A row of the lists, with the names of the patient and of the test type. */
    private ReportableExecutionView row(String requester, ProcedureExecution execution, DiagnosticReport report)
            throws AccessDeniedException {
        try {
            return new ReportableExecutionView(execution,
                    patientService.getPatient(requester, execution.getPatientId()).getFullName(),
                    systemParameterService.getTestType(requester, execution.getTestTypeId()).getName(),
                    report);
        } catch (ValidationException e) {
            // Patients and test types are never deleted (D-022), so this can only be a programming error
            throw new IllegalStateException("Missing data of execution " + execution.getExecutionId(), e);
        }
    }

    /** The study of the execution, or null if RIS/PACS cannot give it. */
    private ImagingStudy loadStudy(String requester, ProcedureExecution execution) throws AccessDeniedException {
        try {
            return integrationManagementService.getStudy(requester, execution.getAppointmentId());
        } catch (ValidationException e) {
            return null;
        }
    }

    /** Checks that every image belongs to the study; RIS/PACS is not asked when there are no images. */
    private List<String> imageErrors(String requester, ProcedureExecution execution, List<String> images)
            throws AccessDeniedException {
        if (images.isEmpty()) {
            return List.of();
        }
        ImagingStudy study = loadStudy(requester, execution);
        if (study == null) {
            return List.of("The images could not be checked because RIS/PACS is not available; "
                    + "save the draft without images or try again later");
        }
        // The list of the study does not accept contains(null)
        return images.stream()
                .filter(image -> image == null || !study.getImageReferences().contains(image))
                .map(image -> "The image " + image + " does not belong to the study of this procedure")
                .toList();
    }

    /** The error of an execution that was not performed, if that is the case. */
    private static List<String> performedErrors(ProcedureExecution execution) {
        List<String> errors = new ArrayList<>();
        if (!execution.isPerformed()) {
            errors.add("The procedure " + execution.getExecutionId()
                    + " was not performed, so it cannot have a report");
        }
        return errors;
    }

    private static String notAssigned(String what) {
        return "The patient of " + what + " is not assigned to you";
    }

    private static void throwIfAny(List<String> errors) throws ValidationException {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private String nextReportId() {
        String id;
        do {
            id = String.format("REP-%04d", lastReportNumber.incrementAndGet());
        } while (reports.findById(id) != null);
        return id;
    }

    private String nextAddendumId() {
        String id;
        do {
            id = String.format("ADD-%04d", lastAddendumNumber.incrementAndGet());
        } while (addenda.findById(id) != null);
        return id;
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }
}
