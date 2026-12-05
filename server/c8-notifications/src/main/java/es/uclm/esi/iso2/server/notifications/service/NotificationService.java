package es.uclm.esi.iso2.server.notifications.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.appointments.contracts.IReminderAppointmentReader;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.configuration.contracts.ITestTypeReader;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.notifications.contracts.INotificationService;
import es.uclm.esi.iso2.common.notifications.domain.Notification;
import es.uclm.esi.iso2.common.notifications.domain.NotificationChannel;
import es.uclm.esi.iso2.common.notifications.domain.NotificationStatus;
import es.uclm.esi.iso2.common.notifications.domain.NotificationType;
import es.uclm.esi.iso2.common.patients.contracts.IPatientContactReader;
import es.uclm.esi.iso2.common.patients.domain.PatientContact;
import es.uclm.esi.iso2.common.reports.contracts.IReportNoticeReader;
import es.uclm.esi.iso2.common.reports.domain.ValidatedReportRef;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.notifications.integration.IMessagingGateway;
import es.uclm.esi.iso2.server.notifications.persistence.INotificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Control class of C8 (UC02). It sends the reminders and the report notices (called by {@link NotificationTimer}) and
 * lets a patient read their own notifications.
 *
 * <p>The four readers (C5, C7, C3, C2) are internal: they have no requester and no permission check, because the caller
 * is the timer (D93). They must be wired only here, never given to a client.
 */
public class NotificationService implements INotificationService {
    private static final String SYSTEM = "system";
    private static final String PERMISSION = "USE_PATIENT_PORTAL";
    private static final long WINDOW_HOURS = 24;

    private final INotificationRepository repository;
    private final IMessagingGateway gateway;
    private final IReminderAppointmentReader appointmentReader;
    private final IReportNoticeReader reportReader;
    private final IPatientContactReader contactReader;
    private final ITestTypeReader testTypeReader;
    private final IRoleManagementService roles;
    private final IAuditRecorder audit;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param repository notifications store
     * @param gateway messaging service (simulated)
     * @param appointmentReader C5 reader of the appointments about to start
     * @param reportReader C7 reader of the validated reports
     * @param contactReader C3 reader of the contact data of a patient
     * @param testTypeReader C2 reader of a test type
     * @param roles C1 roles and linked patient
     * @param audit audit recorder
     * @param clock source of the current time
     */
    public NotificationService(INotificationRepository repository, IMessagingGateway gateway,
            IReminderAppointmentReader appointmentReader, IReportNoticeReader reportReader,
            IPatientContactReader contactReader, ITestTypeReader testTypeReader, IRoleManagementService roles,
            IAuditRecorder audit, Clock clock) {
        this.repository = repository;
        this.gateway = gateway;
        this.appointmentReader = appointmentReader;
        this.reportReader = reportReader;
        this.contactReader = contactReader;
        this.testTypeReader = testTypeReader;
        this.roles = roles;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Sends the reminders of the next 24 hours and the notices of the validated reports that were not sent yet. One
     * item that fails never stops the others. Called by the timer, with no requester and no permission check.
     */
    public void checkNotifications() {
        LocalDateTime now = LocalDateTime.now(clock);
        for (Appointment appointment : appointmentReader.findAppointmentsStartingBetween(now,
                now.plusHours(WINDOW_HOURS))) {
            try {
                remind(appointment, now);
            } catch (RuntimeException e) {
                // one broken appointment must not stop the check; it is tried again in the next one
                continue;
            }
        }
        for (ValidatedReportRef report : reportReader.findValidatedReports()) {
            try {
                notice(report, now);
            } catch (RuntimeException e) {
                continue;
            }
        }
    }

    private void remind(Appointment appointment, LocalDateTime now) {
        Notification previous = repository.findReminderOf(appointment.getAppointmentId());
        PatientContact contact = contactOf(appointment.getPatientId());
        if (isClosed(previous) || contact == null) {
            return;
        }
        TestType testType = testTypeReader.getTestTypeForNotifications(appointment.getTestTypeId());
        String text = NotificationTexts.reminderText(testType == null ? null : testType.getName(),
                appointment.getStart(), appointment.getRoom(), testType == null ? null : testType.getPreparation());
        deliver(previous, contact, NotificationType.REMINDER, appointment.getAppointmentId(), null, text, now);
    }

    private void notice(ValidatedReportRef report, LocalDateTime now) {
        Notification previous = repository.findReportNoticeOf(report.getReportId());
        PatientContact contact = contactOf(report.getPatientId());
        if (isClosed(previous) || contact == null) {
            return;
        }
        deliver(previous, contact, NotificationType.REPORT_AVAILABLE, null, report.getReportId(),
                NotificationTexts.reportNoticeText(), now);
    }

    /** A notification already sent or not deliverable is never sent again; a failed one is tried again. */
    private static boolean isClosed(Notification previous) {
        return previous != null && previous.getStatus() != NotificationStatus.FAILED;
    }

    /** The contact of an active patient, or {@code null} when the patient is unknown or inactive. */
    private PatientContact contactOf(String patientId) {
        PatientContact contact = contactReader.getPatientContact(patientId);
        return contact == null || !contact.isActive() ? null : contact;
    }

    private void deliver(Notification previous, PatientContact contact, NotificationType type, String appointmentId,
            String reportId, String text, LocalDateTime now) {
        NotificationChannel channel = null;
        String address = null;
        if (hasText(contact.getEmail())) {
            channel = NotificationChannel.EMAIL;
            address = contact.getEmail();
        } else if (hasText(contact.getPhone())) {
            channel = NotificationChannel.SMS;
            address = contact.getPhone();
        }
        NotificationStatus status = NotificationStatus.NOT_DELIVERED;
        if (channel != null) {
            status = send(channel, address, text) ? NotificationStatus.SENT : NotificationStatus.FAILED;
        }
        String id = previous == null ? repository.nextNotificationId() : previous.getNotificationId();
        repository.save(new Notification(id, contact.getPatientId(), type, appointmentId, reportId, text, channel, now,
                status));
        audit.register(SYSTEM, "NOTIFICATION_" + status.name(), "PATIENT:" + contact.getPatientId());
    }

    private boolean send(NotificationChannel channel, String address, String text) {
        try {
            return gateway.send(channel, address, text);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @Override
    public List<Notification> getMyNotifications(String requester) throws AccessDeniedException, ValidationException {
        if (requester == null || requester.isBlank() || !roles.hasPermission(requester, PERMISSION)) {
            audit.register(requester, "ACCESS_DENIED", PERMISSION);
            throw new AccessDeniedException(requester);
        }
        String patientId = roles.getLinkedPatientId(requester);
        if (patientId == null || patientId.isBlank()) {
            throw new ValidationException(List.of("No patient record is linked to this user account"));
        }
        List<Notification> own = repository.findByPatient(patientId).stream()
                .sorted(Comparator.comparing(Notification::getDate).thenComparing(Notification::getNotificationId).reversed())
                .toList();
        audit.register(requester, "NOTIFICATIONS_ACCESSED", "PATIENT:" + patientId);
        return own;
    }
}
