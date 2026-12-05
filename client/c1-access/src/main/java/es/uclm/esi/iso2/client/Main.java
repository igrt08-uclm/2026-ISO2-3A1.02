package es.uclm.esi.iso2.client;

import es.uclm.esi.iso2.client.access.presentation.IU_Audit;
import es.uclm.esi.iso2.client.access.presentation.IU_Login;
import es.uclm.esi.iso2.client.access.presentation.IU_ManageRoles;
import es.uclm.esi.iso2.client.access.presentation.IU_Welcome;
import es.uclm.esi.iso2.client.appointments.presentation.IU_DailySchedule;
import es.uclm.esi.iso2.client.appointments.presentation.IU_ManageAppointments;
import es.uclm.esi.iso2.client.appointments.presentation.IU_ManageWaitlist;
import es.uclm.esi.iso2.client.configuration.presentation.IU_ConfigureParameters;
import es.uclm.esi.iso2.client.configuration.presentation.IU_ManageIntegrations;
import es.uclm.esi.iso2.client.notifications.presentation.IU_Notifications;
import es.uclm.esi.iso2.client.orders.presentation.IU_OrderFollowUp;
import es.uclm.esi.iso2.client.orders.presentation.IU_OrderProcedure;
import es.uclm.esi.iso2.client.orders.presentation.IU_TrackOrders;
import es.uclm.esi.iso2.client.patients.presentation.IU_ManagePatients;
import es.uclm.esi.iso2.client.portal.presentation.IU_PatientAppointments;
import es.uclm.esi.iso2.client.portal.presentation.IU_PatientFeedback;
import es.uclm.esi.iso2.client.portal.presentation.IU_PatientFollowUps;
import es.uclm.esi.iso2.client.portal.presentation.IU_PatientProcedureHistory;
import es.uclm.esi.iso2.client.reports.presentation.IU_DiagnosticReports;
import es.uclm.esi.iso2.client.reports.presentation.IU_RecordExecution;
import es.uclm.esi.iso2.client.statistics.presentation.IU_GlobalStatistics;
import es.uclm.esi.iso2.client.statistics.presentation.IU_OperationalReports;
import es.uclm.esi.iso2.client.statistics.presentation.IU_OwnMetrics;
import es.uclm.esi.iso2.common.access.contracts.IAuthenticationService;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.server.access.integration.AuthenticatorSystemSimulator;
import es.uclm.esi.iso2.server.access.persistence.IRoleRepository;
import es.uclm.esi.iso2.server.access.persistence.IUserAccountRepository;
import es.uclm.esi.iso2.server.access.persistence.InMemoryAuditLogRepository;
import es.uclm.esi.iso2.server.access.persistence.InMemoryPermissionRepository;
import es.uclm.esi.iso2.server.access.persistence.InMemoryRoleRepository;
import es.uclm.esi.iso2.server.access.persistence.InMemoryUserAccountRepository;
import es.uclm.esi.iso2.server.access.service.AuditService;
import es.uclm.esi.iso2.server.access.service.AuthenticationService;
import es.uclm.esi.iso2.server.access.service.RoleManagementService;
import es.uclm.esi.iso2.server.appointments.persistence.InMemoryAppointmentRepository;
import es.uclm.esi.iso2.server.appointments.persistence.InMemoryWaitlistRepository;
import es.uclm.esi.iso2.server.appointments.service.AppointmentService;
import es.uclm.esi.iso2.server.appointments.service.DailyScheduleService;
import es.uclm.esi.iso2.server.appointments.service.WaitlistService;
import es.uclm.esi.iso2.server.configuration.service.IntegrationManagementService;
import es.uclm.esi.iso2.server.configuration.service.SystemParameterService;
import es.uclm.esi.iso2.server.notifications.integration.MessagingGatewaySimulator;
import es.uclm.esi.iso2.server.notifications.persistence.InMemoryNotificationRepository;
import es.uclm.esi.iso2.server.notifications.service.NotificationService;
import es.uclm.esi.iso2.server.notifications.service.NotificationTimer;
import es.uclm.esi.iso2.server.orders.persistence.InMemoryClinicalOrderRepository;
import es.uclm.esi.iso2.server.orders.persistence.InMemorySchedulingNeedRepository;
import es.uclm.esi.iso2.server.orders.service.ClinicalOrderService;
import es.uclm.esi.iso2.server.orders.service.OrderTrackingService;
import es.uclm.esi.iso2.server.orders.service.PatientFollowUpReadService;
import es.uclm.esi.iso2.server.patients.service.PatientService;
import es.uclm.esi.iso2.server.portal.service.PatientAppointmentService;
import es.uclm.esi.iso2.server.portal.service.PatientFeedbackService;
import es.uclm.esi.iso2.server.portal.service.PatientFollowUpService;
import es.uclm.esi.iso2.server.portal.service.PatientProcedureHistoryService;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryAddendumRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryDiagnosticReportRepository;
import es.uclm.esi.iso2.server.reports.persistence.InMemoryProcedureExecutionRepository;
import es.uclm.esi.iso2.server.reports.service.DiagnosticReportService;
import es.uclm.esi.iso2.server.reports.service.PatientProcedureReadService;
import es.uclm.esi.iso2.server.reports.service.ProcedureExecutionService;
import es.uclm.esi.iso2.server.statistics.service.GlobalStatisticsService;
import es.uclm.esi.iso2.server.statistics.service.OperationalReportService;
import es.uclm.esi.iso2.server.statistics.service.OwnMetricsService;
import java.awt.Container;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Clock;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

/** Starts the application: the client calls the server directly, in one program (D-016). */
public final class Main {
    private static final String APPLICATION_TITLE = "Radiodiagnostics System";

    private final JFrame window = new JFrame(APPLICATION_TITLE);
    private final IUserAccountRepository userAccountRepository = new InMemoryUserAccountRepository();
    private final IRoleRepository roleRepository = new InMemoryRoleRepository();
    private final AuditService auditService =
            new AuditService(new InMemoryAuditLogRepository(), userAccountRepository, roleRepository);
    /** The single sign-on is shared: the login uses it, and the integration of UC20 tests it. */
    private final AuthenticatorSystemSimulator authenticatorSystem = new AuthenticatorSystemSimulator();
    private final IAuthenticationService authenticationService =
            new AuthenticationService(authenticatorSystem, userAccountRepository, auditService);
    private final IRoleManagementService roleManagementService = new RoleManagementService(roleRepository,
            new InMemoryPermissionRepository(), userAccountRepository, auditService);
    private final SystemParameterService systemParameterService =
            new SystemParameterService(roleManagementService, auditService);
    private final IntegrationManagementService integrationManagementService =
            new IntegrationManagementService(roleManagementService, auditService, authenticatorSystem);
    /** Stands for the patient service in C4 and C5, which are created before it (UC12). */
    private final IPatientService patientServiceDelegate = (IPatientService) Proxy.newProxyInstance(
            IPatientService.class.getClassLoader(), new Class<?>[] {IPatientService.class},
            (proxy, method, args) -> {
                try {
                    return method.invoke(this.patientService, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            });
    /** Shared by UC06 and UC07, which create the orders, and UC05, which reads the follow-ups of a patient (#279). */
    private final InMemoryClinicalOrderRepository orderRepository = new InMemoryClinicalOrderRepository();
    private final InMemorySchedulingNeedRepository schedulingNeedRepository = new InMemorySchedulingNeedRepository();
    private final ClinicalOrderService clinicalOrderService = new ClinicalOrderService(orderRepository,
            schedulingNeedRepository, roleManagementService, auditService, systemParameterService,
            patientServiceDelegate, Clock.systemDefaultZone());
    private final InMemoryAppointmentRepository appointmentRepository = new InMemoryAppointmentRepository();
    /** Shared by UC13, which cancels the entries of a discharged patient (UC12), and UC15, which manages them. */
    private final InMemoryWaitlistRepository waitlistRepository = new InMemoryWaitlistRepository();
    private final AppointmentService appointmentService = new AppointmentService(appointmentRepository,
            waitlistRepository, clinicalOrderService, patientServiceDelegate, systemParameterService,
            roleManagementService, auditService, Clock.systemDefaultZone());
    private final PatientService patientService =
            new PatientService(roleManagementService, auditService, appointmentService, clinicalOrderService);
    private final WaitlistService waitlistService = new WaitlistService(waitlistRepository, appointmentService,
            clinicalOrderService, patientService, systemParameterService, roleManagementService, auditService,
            Clock.systemDefaultZone());
    private final DailyScheduleService dailyScheduleService = new DailyScheduleService(appointmentRepository,
            patientService, systemParameterService, roleManagementService, auditService);
    private final PatientAppointmentService patientAppointmentService = new PatientAppointmentService(
            appointmentService, systemParameterService, roleManagementService, auditService);
    private final PatientFeedbackService patientFeedbackService = new PatientFeedbackService(
            appointmentService, systemParameterService, roleManagementService, auditService);
    private final PatientFollowUpReadService patientFollowUpReadService = new PatientFollowUpReadService(
            orderRepository, schedulingNeedRepository, roleManagementService, auditService, Clock.systemDefaultZone());
    /** Opened by the follow-ups screen of the patient portal (UC05, client #278). */
    private final PatientFollowUpService patientFollowUpService = new PatientFollowUpService(
            patientFollowUpReadService, systemParameterService, systemParameterService, roleManagementService,
            auditService);
    /** Shared by UC10, which records the executions, and UC09, which writes their reports. */
    private final InMemoryProcedureExecutionRepository executionRepository = new InMemoryProcedureExecutionRepository();
    private final ProcedureExecutionService procedureExecutionService = new ProcedureExecutionService(
            executionRepository, dailyScheduleService, appointmentService, patientService, systemParameterService,
            roleManagementService, auditService, Clock.systemDefaultZone());
    /** Shared by UC09, which writes the reports, and UC03, which lets the patient read the validated ones. */
    private final InMemoryDiagnosticReportRepository reportRepository = new InMemoryDiagnosticReportRepository();
    private final InMemoryAddendumRepository addendumRepository = new InMemoryAddendumRepository();
    private final DiagnosticReportService diagnosticReportService = new DiagnosticReportService(reportRepository,
            addendumRepository, executionRepository, patientService, systemParameterService,
            integrationManagementService, roleManagementService, auditService, Clock.systemDefaultZone());
    /** Opened by the procedure history screen of the patient portal (UC03, client #275). */
    private final PatientProcedureHistoryService patientProcedureHistoryService = new PatientProcedureHistoryService(
            new PatientProcedureReadService(executionRepository, reportRepository, addendumRepository,
                    integrationManagementService, roleManagementService, auditService),
            systemParameterService, roleManagementService, auditService);
    /** C8: the four internal readers (C5, C7, C3, C2) are given only to this service (D93, decision of Javier). */
    private final NotificationService notificationService = new NotificationService(
            new InMemoryNotificationRepository(), new MessagingGatewaySimulator(), appointmentService,
            diagnosticReportService, patientService, systemParameterService, roleManagementService, auditService,
            Clock.systemDefaultZone());
    /** The check runs on the event thread, so it never reads the in-memory data while a screen changes it. */
    private final NotificationTimer notificationTimer = new NotificationTimer(
            () -> SwingUtilities.invokeLater(notificationService::checkNotifications));
    /** Opened by the screen of own orders and execution schedules (UC08, client). */
    private final OrderTrackingService orderTrackingService = new OrderTrackingService(orderRepository,
            schedulingNeedRepository, appointmentService, diagnosticReportService, patientService,
            systemParameterService, appointmentService, roleManagementService, auditService,
            Clock.systemDefaultZone());
    private final OwnMetricsService ownMetricsService = new OwnMetricsService(roleManagementService, auditService,
            clinicalOrderService, appointmentService, systemParameterService, Clock.systemDefaultZone());
    private final OperationalReportService operationalReportService = new OperationalReportService(
            roleManagementService, auditService, clinicalOrderService, appointmentService, systemParameterService);
    private final GlobalStatisticsService globalStatisticsService = new GlobalStatisticsService(roleManagementService,
            auditService, patientService, clinicalOrderService, appointmentService, diagnosticReportService,
            auditService);

    /**
     * Starts the application in the event dispatch thread of Swing: it loads the initial data of the components and
     * shows the login screen.
     *
     * @param args the command-line arguments; they are not used
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().start());
    }

    private void start() {
        systemParameterService.loadSeedData();
        integrationManagementService.loadSeedData();
        patientService.loadSeedData();
        clinicalOrderService.loadSeedData();
        appointmentService.loadSeedData();
        waitlistService.loadSeedData();
        notificationTimer.start();
        Runtime.getRuntime().addShutdownHook(new Thread(notificationTimer::stop));
        useNativeLookAndFeel();
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setResizable(false);
        showLogin();
        window.setVisible(true);
    }

    private void useNativeLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException exception) {
            System.err.println("Native look and feel not available: " + exception.getMessage());
        }
    }

    private void showLogin() {
        window.setTitle(APPLICATION_TITLE + " - Log in");
        show(new IU_Login(authenticationService, this::showWelcome));
    }

    private void showWelcome(UserAccount user) {
        window.setTitle(APPLICATION_TITLE);
        show(new IU_Welcome(user, this::showLogin, () -> showAudit(user),
                roleManagementService.getPermissions(user.getUsername()), () -> showManageRoles(user),
                () -> showConfigureSystem(user), () -> showManageIntegrations(user), () -> showManagePatients(user),
                () -> showOrderProcedure(user), () -> showOrderFollowUp(user), () -> showManageAppointments(user),
                () -> showManageWaitlist(user), () -> showDailySchedule(user), () -> showRecordExecution(user),
                () -> showPatientAppointments(user), () -> showPatientFeedback(user),
                () -> showDiagnosticReports(user), () -> showPatientFollowUps(user),
                () -> showTrackOrders(user), () -> showNotifications(user), () -> showProcedureHistory(user),
                () -> showOwnMetrics(user), () -> showOperationalReports(user),
                () -> showGlobalStatistics(user)));
    }

    private void showManageRoles(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Manage roles");
        show(new IU_ManageRoles(roleManagementService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showConfigureSystem(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Configure system");
        show(new IU_ConfigureParameters(systemParameterService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showManagePatients(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Manage patients");
        show(new IU_ManagePatients(patientService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showOrderProcedure(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Order procedure");
        show(new IU_OrderProcedure(clinicalOrderService, patientService, systemParameterService, user.getUsername(),
                this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showOrderFollowUp(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Order follow-up");
        show(new IU_OrderFollowUp(clinicalOrderService, patientService, systemParameterService, user.getUsername(),
                this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showManageAppointments(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Manage appointments");
        show(new IU_ManageAppointments(appointmentService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showDailySchedule(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Daily schedule");
        show(new IU_DailySchedule(dailyScheduleService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showRecordExecution(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Procedure execution");
        show(new IU_RecordExecution(procedureExecutionService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showDiagnosticReports(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Diagnostic reports");
        show(new IU_DiagnosticReports(diagnosticReportService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showManageWaitlist(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Manage waitlist");
        show(new IU_ManageWaitlist(waitlistService, appointmentService, systemParameterService,
                user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showPatientAppointments(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - My appointments");
        show(new IU_PatientAppointments(patientAppointmentService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showPatientFeedback(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Incident Reports & Satisfaction Surveys");
        show(new IU_PatientFeedback(patientFeedbackService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showPatientFollowUps(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - My Follow-ups");
        show(new IU_PatientFollowUps(patientFollowUpService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showProcedureHistory(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - My Procedure History");
        show(new IU_PatientProcedureHistory(patientProcedureHistoryService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showTrackOrders(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - My Orders & Schedules");
        show(new IU_TrackOrders(orderTrackingService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showNotifications(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - My notifications");
        IU_Notifications screen = new IU_Notifications(notificationService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername())));
        screen.loadNotifications();
        show(screen);
    }

    private void showManageIntegrations(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Manage integrations");
        show(new IU_ManageIntegrations(integrationManagementService, user.getUsername(), this::confirm,
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private void showOwnMetrics(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - My Order Metrics");
        IU_OwnMetrics screen = new IU_OwnMetrics(ownMetricsService, systemParameterService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername())));
        screen.loadFilters();
        show(screen);
    }

    private void showOperationalReports(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Operational Reports");
        IU_OperationalReports screen = new IU_OperationalReports(operationalReportService, systemParameterService,
                user.getUsername(), () -> showWelcome(userAccountRepository.findByUsername(user.getUsername())));
        screen.loadFilters();
        show(screen);
    }

    private void showGlobalStatistics(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Global Statistics");
        show(new IU_GlobalStatistics(globalStatisticsService, user.getUsername(),
                () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))));
    }

    private boolean confirm(String question) {
        return JOptionPane.showConfirmDialog(window, question, "Confirm", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION;
    }

    private void showAudit(UserAccount user) {
        window.setTitle(APPLICATION_TITLE + " - Audit log");
        show(new IU_Audit(auditService, user.getUsername(), () -> showWelcome(user)));
    }

    private void show(Container screen) {
        window.setContentPane(screen);
        window.pack();
        window.setLocationRelativeTo(null);
    }
}
