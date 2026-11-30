package es.uclm.esi.iso2.server.portal.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.portal.contracts.IPatientFeedbackService;
import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import es.uclm.esi.iso2.common.portal.domain.SurveyAspect;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.portal.persistence.IIncidentReportRepository;
import es.uclm.esi.iso2.server.portal.persistence.ISatisfactionSurveyRepository;
import es.uclm.esi.iso2.server.portal.persistence.InMemoryIncidentReportRepository;
import es.uclm.esi.iso2.server.portal.persistence.InMemorySatisfactionSurveyRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Lets a patient list their own appointments, report an incident about one of them and answer a satisfaction survey
 * about a past one (UC04, Control_PatientFeedback). Every operation needs {@code USE_PATIENT_PORTAL} and acts only on
 * the appointments of the patient linked to the account (D48). Denied attempts are registered as
 * {@code ACCESS_DENIED}, and the actions as {@code APPOINTMENTS_ACCESSED}, {@code INCIDENT_REPORTED} and
 * {@code SURVEY_SUBMITTED}. Reports and surveys are never edited or deleted (D55, D-022).
 */
public class PatientFeedbackService implements IPatientFeedbackService {
    private static final String USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL";
    private static final String DENIED = "ACCESS_DENIED";
    private static final String ACCESSED = "APPOINTMENTS_ACCESSED";
    private static final String INCIDENT_REPORTED = "INCIDENT_REPORTED";
    private static final String SURVEY_SUBMITTED = "SURVEY_SUBMITTED";
    private static final String PATIENT = "PATIENT:";
    private static final String INCIDENT_REPORT = "INCIDENT_REPORT:";
    private static final String SATISFACTION_SURVEY = "SATISFACTION_SURVEY:";
    private static final int MAX_TEXT_LENGTH = 1000;
    private static final int MIN_RATING = 1;
    private static final int MAX_RATING = 5;

    private final IIncidentReportRepository reports;
    private final ISatisfactionSurveyRepository surveys;
    private final IAppointmentService appointmentService;
    private final ISystemParameterService systemParameterService;
    private final IRoleManagementService roleManagementService;
    private final IAuditRecorder auditRecorder;
    private final Clock clock;

    /**
     * Creates the service with the given repositories and clock.
     *
     * @param reports where the incident reports are kept
     * @param surveys where the satisfaction surveys are kept
     * @param appointmentService the contract of C5, to read the appointments
     * @param systemParameterService the contract of C2, to read the test types
     * @param roleManagementService used to know the permissions and the linked patient of the requester (C1)
     * @param auditRecorder where the actions and the denied attempts are registered (contract of C1)
     * @param clock gives the current moment, to know which appointments are in the past
     */
    public PatientFeedbackService(IIncidentReportRepository reports, ISatisfactionSurveyRepository surveys,
            IAppointmentService appointmentService, ISystemParameterService systemParameterService,
            IRoleManagementService roleManagementService, IAuditRecorder auditRecorder, Clock clock) {
        this.reports = reports;
        this.surveys = surveys;
        this.appointmentService = appointmentService;
        this.systemParameterService = systemParameterService;
        this.roleManagementService = roleManagementService;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    /**
     * Creates the service with empty in-memory repositories (D-030) and the clock of the system.
     *
     * @param appointmentService the contract of C5
     * @param systemParameterService the contract of C2
     * @param roleManagementService the contract of C1 for the permissions and the linked patient
     * @param auditRecorder the contract of C1 for the audit log
     */
    public PatientFeedbackService(IAppointmentService appointmentService,
            ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
            IAuditRecorder auditRecorder) {
        this(new InMemoryIncidentReportRepository(), new InMemorySatisfactionSurveyRepository(), appointmentService,
                systemParameterService, roleManagementService, auditRecorder, Clock.systemDefaultZone());
    }

    /**
     * Lists all the appointments of the patient linked to the requester, latest first (UC04). If the test type of an
     * appointment cannot be read (access denied or invalid), the appointment is still listed, with an empty name and
     * preparation.
     *
     * @param requester the username of the patient
     * @return the appointments sorted by start time, latest first
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if no patient is linked to the requester or the data cannot be read
     */
    @Override
    public List<PatientAppointmentView> getMyAppointments(String requester)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        String patientId = linkedPatientId(requester);
        List<Appointment> appointments = appointmentService.getAppointmentsOfPatient(requester, patientId).stream()
                .sorted(Comparator.comparing(Appointment::getStart).reversed())
                .toList();
        List<PatientAppointmentView> views = new ArrayList<>();
        for (Appointment appointment : appointments) {
            String name = "";
            String preparation = "";
            try {
                TestType testType = systemParameterService.getTestType(requester, appointment.getTestTypeId());
                name = testType.getName();
                preparation = testType.getPreparation();
            } catch (AccessDeniedException | ValidationException e) {
                // The appointment is listed anyway, with an empty name and preparation.
            }
            views.add(new PatientAppointmentView(appointment, name, preparation, false));
        }
        auditRecorder.register(requester, ACCESSED, PATIENT + patientId);
        return views;
    }

    /**
     * Saves an incident report about any appointment of the patient linked to the requester (UC04). The description
     * is trimmed before it is validated and saved.
     *
     * @param requester the username of the patient
     * @param appointmentId the id of the appointment
     * @param description what happened, at most 1000 characters
     * @return the saved report
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if no patient is linked, the appointment is not given or is not of the patient, or
     *         the description is not valid; nothing is saved
     */
    @Override
    public IncidentReport submitIncidentReport(String requester, String appointmentId, String description)
            throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        String patientId = linkedPatientId(requester);
        findOwn(requester, patientId, appointmentId);
        String text = description == null ? null : description.strip();
        if (text == null || text.isBlank()) {
            throw fail("The incident description is required");
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw fail("The incident description must be at most " + MAX_TEXT_LENGTH + " characters");
        }
        String reportId = String.format("INC-%04d", reports.findAll().size() + 1);
        IncidentReport report = new IncidentReport(reportId, appointmentId, patientId, LocalDateTime.now(clock),
                text);
        reports.save(report);
        auditRecorder.register(requester, INCIDENT_REPORTED, INCIDENT_REPORT + reportId);
        return report;
    }

    /**
     * Saves the satisfaction survey of the patient linked to the requester about one of their past appointments that
     * is not cancelled (UC04). The ratings and comments errors are reported together; the comments are trimmed and a
     * null comment is saved as an empty text.
     *
     * @param requester the username of the patient
     * @param appointmentId the id of the appointment
     * @param ratings a rating from 1 to 5 for every aspect of the survey
     * @param comments free comments, at most 1000 characters; may be null
     * @return the saved survey
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException with every reason if no patient is linked, the appointment is not given, is not of
     *         the patient, is cancelled or has not taken place yet, it already has a survey, or the ratings or the
     *         comments are not valid; nothing is saved
     */
    @Override
    public SatisfactionSurvey submitSatisfactionSurvey(String requester, String appointmentId,
            Map<SurveyAspect, Integer> ratings, String comments) throws AccessDeniedException, ValidationException {
        checkPermission(requester);
        String patientId = linkedPatientId(requester);
        Appointment appointment = findOwn(requester, patientId, appointmentId);
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw fail("Cancelled appointments cannot receive a satisfaction survey");
        }
        if (!appointment.getStart().isBefore(LocalDateTime.now(clock))) {
            throw fail("Satisfaction surveys can only be submitted for past appointments");
        }
        if (surveys.findByAppointment(appointmentId) != null) {
            throw fail("A satisfaction survey has already been submitted for this appointment");
        }
        String text = comments == null ? "" : comments.strip();
        List<String> errors = new ArrayList<>();
        checkRatings(ratings, errors);
        if (text.length() > MAX_TEXT_LENGTH) {
            errors.add("Comments must be at most " + MAX_TEXT_LENGTH + " characters");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        String surveyId = String.format("SRV-%04d", surveys.findAll().size() + 1);
        SatisfactionSurvey survey = new SatisfactionSurvey(surveyId, appointmentId, patientId,
                LocalDateTime.now(clock), ratings, text);
        surveys.save(survey);
        auditRecorder.register(requester, SURVEY_SUBMITTED, SATISFACTION_SURVEY + surveyId);
        return survey;
    }

    /** Registers the denial and throws if the requester does not have the permission. */
    private void checkPermission(String requester) throws AccessDeniedException {
        if (!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL)) {
            auditRecorder.register(requester, DENIED, USE_PATIENT_PORTAL);
            throw new AccessDeniedException(requester);
        }
    }

    /** Returns the id of the patient linked to the requester, or fails if there is none (D48). */
    private String linkedPatientId(String requester) throws ValidationException {
        String patientId = roleManagementService.getLinkedPatientId(requester);
        if (patientId == null || patientId.isBlank()) {
            throw fail("No patient record is linked to this user account");
        }
        return patientId;
    }

    /** Returns the appointment of the patient with that id, whatever its status, or fails with the reason. */
    private Appointment findOwn(String requester, String patientId, String appointmentId)
            throws AccessDeniedException, ValidationException {
        if (appointmentId == null || appointmentId.isBlank()) {
            throw fail("The appointment is required");
        }
        return appointmentService.getAppointmentsOfPatient(requester, patientId).stream()
                .filter(appointment -> appointmentId.equals(appointment.getAppointmentId()))
                .findFirst()
                .orElseThrow(() -> fail("The appointment " + appointmentId + " was not found for your account"));
    }

    /** Adds to the errors the reasons why the ratings of a survey are not valid. */
    private static void checkRatings(Map<SurveyAspect, Integer> ratings, List<String> errors) {
        boolean missing = ratings == null;
        boolean outOfRange = false;
        if (!missing) {
            for (SurveyAspect aspect : SurveyAspect.values()) {
                Integer rating = ratings.get(aspect);
                if (rating == null) {
                    missing = true;
                } else if (rating < MIN_RATING || rating > MAX_RATING) {
                    outOfRange = true;
                }
            }
        }
        if (missing) {
            errors.add("A rating for every aspect is required");
        }
        if (outOfRange) {
            errors.add("Every rating must be between " + MIN_RATING + " and " + MAX_RATING);
        }
    }

    /** Creates the exception with one reason. */
    private static ValidationException fail(String message) {
        return new ValidationException(List.of(message));
    }
}
