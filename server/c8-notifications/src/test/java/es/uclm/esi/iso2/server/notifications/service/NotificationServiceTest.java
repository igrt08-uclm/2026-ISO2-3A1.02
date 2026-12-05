package es.uclm.esi.iso2.server.notifications.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import es.uclm.esi.iso2.common.appointments.contracts.IReminderAppointmentReader;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.configuration.contracts.ITestTypeReader;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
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
import es.uclm.esi.iso2.server.notifications.persistence.InMemoryNotificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link NotificationService}, written from {@code UC02-server-test-design.md} (TC02S-01 to TC02S-45, except
 * TC02S-32 which is still a doubt). The service is built with the repository, the gateway, the four internal readers
 * (C5, C7, C3, C2), the roles of C1, the audit recorder and a fixed clock.
 */
class NotificationServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 10, 10, 0);
    private static final Clock CLOCK = Clock.fixed(NOW.atZone(ZoneId.systemDefault()).toInstant(),
            ZoneId.systemDefault());
    private static final String REPORT_TEXT = "A new diagnostic report is available. You can consult it in the patient portal.";
    private static final String NOT_LINKED = "No patient record is linked to this user account";

    private final InMemoryNotificationRepository repository = new InMemoryNotificationRepository();
    private final FakeGateway gateway = new FakeGateway();
    private final List<Appointment> appointments = new ArrayList<>();
    private final List<LocalDateTime[]> appointmentReads = new ArrayList<>();
    private final List<ValidatedReportRef> reports = new ArrayList<>();
    private final Map<String, PatientContact> contacts = new HashMap<>();
    private final Map<String, TestType> testTypes = new HashMap<>();
    private final Set<String> permissions = new HashSet<>();
    private final Map<String, String> linkedPatients = new HashMap<>();
    private final List<String[]> audit = new ArrayList<>();
    private NotificationService service;

    @BeforeEach
    void setUp() {
        contacts.put("P1", new PatientContact("P1", "Ana Perez", "ana@example.com", "600000001", true));
        contacts.put("P2", new PatientContact("P2", "Luis Gil", "", "600000002", true));
        contacts.put("P3", new PatientContact("P3", "Eva Sanz", null, " ", true));
        contacts.put("P4", new PatientContact("P4", "Old Patient", "old@example.com", "600000004", false));
        testTypes.put("T1", testType("T1", "MRI", "Fast for 6 hours"));
        testTypes.put("T2", testType("T2", "X-ray", null));
        permissions.add("patient:USE_PATIENT_PORTAL");
        permissions.add("unlinked:USE_PATIENT_PORTAL");
        linkedPatients.put("patient", "P1");
        IReminderAppointmentReader appointmentReader = (from, to) -> {
            appointmentReads.add(new LocalDateTime[] {from, to});
            return List.copyOf(appointments);
        };
        IReportNoticeReader reportReader = () -> List.copyOf(reports);
        IPatientContactReader contactReader = contacts::get;
        ITestTypeReader testTypeReader = testTypes::get;
        IRoleManagementService roles = new FakeRoles(permissions, linkedPatients);
        IAuditRecorder auditRecorder = (author, action, target) -> audit.add(new String[] {author, action, target});
        service = new NotificationService(repository, gateway, appointmentReader, reportReader, contactReader,
                testTypeReader, roles, auditRecorder, CLOCK);
    }

    private static TestType testType(String id, String name, String preparation) {
        return new TestType(id, name, "MR", "R1", 30, preparation, false, false, null, "NORMAL", false, true);
    }

    private static Appointment appointment(String id, String patient, String testType, LocalDateTime start,
            String room) {
        return new Appointment(id, "N-" + id, patient, testType, room, "doctor", start, start.plusMinutes(30),
                AppointmentStatus.BOOKED);
    }

    private static ValidatedReportRef report(String id, String patient) {
        return new ValidatedReportRef(id, patient, NOW.minusDays(1));
    }

    private static Notification existing(String id, String appointmentId, String reportId, NotificationStatus status) {
        NotificationType type = appointmentId == null ? NotificationType.REPORT_AVAILABLE : NotificationType.REMINDER;
        return new Notification(id, "P1", type, appointmentId, reportId, "old text", NotificationChannel.EMAIL,
                NOW.minusHours(1), status);
    }

    private void addA1() {
        appointments.add(appointment("A1", "P1", "T1", LocalDateTime.of(2026, 11, 10, 18, 30), "R1"));
    }

    private long auditCount(String action) {
        return audit.stream().filter(entry -> entry[1].equals(action)).count();
    }

    // ---------------------------------------------------------------- reminders

    @Test
    @DisplayName("TC02S-01 a reminder is sent by e-mail and saved as SENT")
    void sendsReminderByEmail() {
        addA1();
        service.checkNotifications();
        Notification saved = repository.findReminderOf("A1");
        assertAll(
                () -> assertEquals(1, repository.findAll().size()),
                () -> assertEquals(NotificationType.REMINDER, saved.getType()),
                () -> assertEquals(NotificationStatus.SENT, saved.getStatus()),
                () -> assertEquals(NotificationChannel.EMAIL, saved.getChannel()),
                () -> assertEquals("P1", saved.getPatientId()),
                () -> assertNull(saved.getReportId()),
                () -> assertEquals(NOW, saved.getDate()),
                () -> assertEquals("ana@example.com", gateway.sent.get(0)[1]),
                () -> assertEquals("Reminder: you have an appointment for MRI on 10/11/2026 at 18:30 in room R1."
                        + " Preparation: Fast for 6 hours", saved.getText()),
                () -> assertEquals(saved.getText(), gateway.sent.get(0)[2]));
    }

    @Test
    @DisplayName("TC02S-02 the reader of C5 is asked once with now and now plus 24 hours")
    void asksForTheWindowOf24Hours() {
        service.checkNotifications();
        assertAll(
                () -> assertEquals(1, appointmentReads.size()),
                () -> assertEquals(NOW, appointmentReads.get(0)[0]),
                () -> assertEquals(NOW.plusHours(24), appointmentReads.get(0)[1]));
    }

    @Test
    @DisplayName("TC02S-03 without e-mail the reminder goes by SMS")
    void usesSmsWithoutEmail() {
        appointments.add(appointment("A2", "P2", "T2", LocalDateTime.of(2026, 11, 11, 9, 0), "R2"));
        service.checkNotifications();
        Notification saved = repository.findReminderOf("A2");
        assertAll(
                () -> assertEquals(NotificationChannel.SMS, saved.getChannel()),
                () -> assertEquals(NotificationStatus.SENT, saved.getStatus()),
                () -> assertEquals("600000002", gateway.sent.get(0)[1]));
    }

    @Test
    @DisplayName("TC02S-04 a null or blank e-mail also falls back to SMS")
    void treatsNullAndBlankEmailAsMissing() {
        contacts.put("P1", new PatientContact("P1", "Ana Perez", null, "600000001", true));
        addA1();
        appointments.add(appointment("A2", "P5", "T1", LocalDateTime.of(2026, 11, 10, 20, 0), "R1"));
        contacts.put("P5", new PatientContact("P5", "Blank Mail", "   ", "600000005", true));
        service.checkNotifications();
        assertAll(
                () -> assertEquals(NotificationChannel.SMS, repository.findReminderOf("A1").getChannel()),
                () -> assertEquals(NotificationChannel.SMS, repository.findReminderOf("A2").getChannel()));
    }

    @Test
    @DisplayName("TC02S-05 without e-mail and phone the reminder is NOT_DELIVERED and nothing is sent")
    void marksNotDeliveredWithoutAddress() {
        appointments.add(appointment("A3", "P3", "T1", LocalDateTime.of(2026, 11, 10, 18, 30), "R1"));
        service.checkNotifications();
        Notification saved = repository.findReminderOf("A3");
        assertAll(
                () -> assertEquals(NotificationStatus.NOT_DELIVERED, saved.getStatus()),
                () -> assertNull(saved.getChannel()),
                () -> assertTrue(gateway.sent.isEmpty()),
                () -> assertEquals(1, auditCount("NOTIFICATION_NOT_DELIVERED")));
    }

    @Test
    @DisplayName("TC02S-06 a gateway that answers false leaves the reminder FAILED")
    void marksFailedWhenGatewayAnswersFalse() {
        addA1();
        gateway.script.add(false);
        service.checkNotifications();
        assertAll(
                () -> assertEquals(NotificationStatus.FAILED, repository.findReminderOf("A1").getStatus()),
                () -> assertEquals(1, auditCount("NOTIFICATION_FAILED")),
                () -> assertEquals(0, auditCount("NOTIFICATION_SENT")));
    }

    @Test
    @DisplayName("TC02S-07 a gateway that throws leaves the reminder FAILED and the check goes on")
    void marksFailedWhenGatewayThrows() {
        addA1();
        appointments.add(appointment("A2", "P2", "T2", LocalDateTime.of(2026, 11, 11, 9, 0), "R2"));
        gateway.script.add(new IllegalStateException("gateway down"));
        service.checkNotifications();
        assertAll(
                () -> assertEquals(NotificationStatus.FAILED, repository.findReminderOf("A1").getStatus()),
                () -> assertEquals(NotificationStatus.SENT, repository.findReminderOf("A2").getStatus()));
    }

    @Test
    @DisplayName("TC02S-08 a reminder already SENT is skipped")
    void skipsSentReminder() {
        addA1();
        repository.save(existing("NOT-0001", "A1", null, NotificationStatus.SENT));
        service.checkNotifications();
        assertAll(
                () -> assertTrue(gateway.sent.isEmpty()),
                () -> assertEquals(1, repository.findAll().size()),
                () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC02S-09 a reminder already NOT_DELIVERED is skipped")
    void skipsNotDeliveredReminder() {
        addA1();
        repository.save(existing("NOT-0001", "A1", null, NotificationStatus.NOT_DELIVERED));
        service.checkNotifications();
        assertAll(() -> assertTrue(gateway.sent.isEmpty()), () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC02S-10 a FAILED reminder is updated in place when it is sent")
    void retriesFailedReminderInPlace() {
        addA1();
        repository.save(existing("NOT-0001", "A1", null, NotificationStatus.FAILED));
        service.checkNotifications();
        Notification saved = repository.findReminderOf("A1");
        assertAll(
                () -> assertEquals("NOT-0001", saved.getNotificationId()),
                () -> assertEquals(NotificationStatus.SENT, saved.getStatus()),
                () -> assertEquals(NOW, saved.getDate()),
                () -> assertEquals(NotificationChannel.EMAIL, saved.getChannel()),
                () -> assertEquals(1, repository.findAll().size()));
    }

    @Test
    @DisplayName("TC02S-11 a reminder that fails again stays FAILED and is tried in the next check")
    void failedReminderIsTriedAgain() {
        addA1();
        gateway.script.add(false);
        gateway.script.add(false);
        service.checkNotifications();
        service.checkNotifications();
        assertAll(
                () -> assertEquals(2, gateway.sent.size()),
                () -> assertEquals(1, repository.findAll().size()),
                () -> assertEquals(NotificationStatus.FAILED, repository.findReminderOf("A1").getStatus()));
    }

    @Test
    @DisplayName("TC02S-12 an unknown patient is skipped without a trace")
    void skipsUnknownPatient() {
        appointments.add(appointment("A9", "P9", "T1", LocalDateTime.of(2026, 11, 10, 18, 30), "R1"));
        service.checkNotifications();
        assertAll(
                () -> assertTrue(repository.findAll().isEmpty()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(gateway.sent.isEmpty()));
    }

    @Test
    @DisplayName("TC02S-13 an inactive patient is skipped without a trace")
    void skipsInactivePatient() {
        appointments.add(appointment("A4", "P4", "T1", LocalDateTime.of(2026, 11, 10, 18, 30), "R1"));
        service.checkNotifications();
        assertAll(
                () -> assertTrue(repository.findAll().isEmpty()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(gateway.sent.isEmpty()));
    }

    @Test
    @DisplayName("TC02S-14 an unknown test type is sent without the test name")
    void sendsWithoutTestName() {
        appointments.add(appointment("A5", "P1", "T9", LocalDateTime.of(2026, 11, 10, 18, 30), "R1"));
        service.checkNotifications();
        assertEquals("Reminder: you have an appointment on 10/11/2026 at 18:30 in room R1. No preparation is needed.",
                repository.findReminderOf("A5").getText());
    }

    @Test
    @DisplayName("TC02S-15 a test type without preparation says that no preparation is needed")
    void sendsNoPreparationText() {
        testTypes.put("T3", testType("T3", "CT", "   "));
        appointments.add(appointment("A2", "P2", "T2", LocalDateTime.of(2026, 11, 11, 9, 0), "R2"));
        appointments.add(appointment("A6", "P1", "T3", LocalDateTime.of(2026, 11, 11, 10, 0), "R2"));
        service.checkNotifications();
        assertAll(
                () -> assertTrue(repository.findReminderOf("A2").getText().endsWith("No preparation is needed.")),
                () -> assertTrue(repository.findReminderOf("A6").getText().endsWith("No preparation is needed.")));
    }

    @Test
    @DisplayName("TC02S-16 without appointments nothing happens")
    void doesNothingWithoutAppointments() {
        service.checkNotifications();
        assertAll(
                () -> assertTrue(repository.findAll().isEmpty()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(gateway.sent.isEmpty()));
    }

    @Test
    @DisplayName("TC02S-17 a skipped appointment does not stop the next one")
    void skippedAppointmentDoesNotStopTheCheck() {
        appointments.add(appointment("A4", "P4", "T1", LocalDateTime.of(2026, 11, 10, 17, 0), "R1"));
        addA1();
        service.checkNotifications();
        assertEquals(NotificationStatus.SENT, repository.findReminderOf("A1").getStatus());
    }

    @Test
    @DisplayName("TC02S-18 every result is audited by the user system, with the patient as target")
    void auditsEveryResult() {
        addA1();
        appointments.add(appointment("A3", "P3", "T1", LocalDateTime.of(2026, 11, 10, 19, 0), "R1"));
        appointments.add(appointment("A2", "P2", "T2", LocalDateTime.of(2026, 11, 11, 9, 0), "R2"));
        gateway.script.add(true);
        gateway.script.add(false);
        service.checkNotifications();
        assertAll(
                () -> assertEquals(3, audit.size()),
                () -> assertTrue(audit.stream().allMatch(entry -> entry[0].equals("system"))),
                () -> assertEquals(1, auditCount("NOTIFICATION_SENT")),
                () -> assertEquals(1, auditCount("NOTIFICATION_FAILED")),
                () -> assertEquals(1, auditCount("NOTIFICATION_NOT_DELIVERED")),
                () -> assertTrue(audit.stream().anyMatch(entry -> entry[2].equals("PATIENT:P1"))),
                () -> assertTrue(audit.stream().noneMatch(entry -> entry[2].contains("Reminder"))));
    }

    @Test
    @DisplayName("TC02S-19 a second check sends nothing again")
    void secondCheckSendsNothing() {
        addA1();
        reports.add(report("RP1", "P1"));
        service.checkNotifications();
        int sentAfterFirst = gateway.sent.size();
        int auditAfterFirst = audit.size();
        service.checkNotifications();
        assertAll(
                () -> assertEquals(2, sentAfterFirst),
                () -> assertEquals(sentAfterFirst, gateway.sent.size()),
                () -> assertEquals(auditAfterFirst, audit.size()),
                () -> assertEquals(2, repository.findAll().size()));
    }

    @Test
    @DisplayName("TC02S-20 the ids come from the counter of the repository")
    void usesRepositoryIds() {
        addA1();
        appointments.add(appointment("A2", "P2", "T2", LocalDateTime.of(2026, 11, 11, 9, 0), "R2"));
        service.checkNotifications();
        assertAll(
                () -> assertEquals("NOT-0001", repository.findReminderOf("A1").getNotificationId()),
                () -> assertEquals("NOT-0002", repository.findReminderOf("A2").getNotificationId()));
    }

    // ------------------------------------------------------------ report notices

    @Test
    @DisplayName("TC02S-21 a report notice is sent and saved as SENT, without any report content")
    void sendsReportNotice() {
        reports.add(report("RP1", "P1"));
        service.checkNotifications();
        Notification saved = repository.findReportNoticeOf("RP1");
        assertAll(
                () -> assertEquals(NotificationType.REPORT_AVAILABLE, saved.getType()),
                () -> assertEquals(NotificationStatus.SENT, saved.getStatus()),
                () -> assertEquals("RP1", saved.getReportId()),
                () -> assertNull(saved.getAppointmentId()),
                () -> assertEquals(REPORT_TEXT, saved.getText()),
                () -> assertEquals(REPORT_TEXT, gateway.sent.get(0)[2]),
                () -> assertEquals(1, auditCount("NOTIFICATION_SENT")));
    }

    @Test
    @DisplayName("TC02S-23 a report notice goes by SMS when there is no e-mail")
    void reportNoticeBySms() {
        reports.add(report("RP2", "P2"));
        service.checkNotifications();
        Notification saved = repository.findReportNoticeOf("RP2");
        assertAll(
                () -> assertEquals(NotificationChannel.SMS, saved.getChannel()),
                () -> assertEquals(NotificationStatus.SENT, saved.getStatus()));
    }

    @Test
    @DisplayName("TC02S-24 a report notice without address is NOT_DELIVERED")
    void reportNoticeNotDelivered() {
        reports.add(report("RP3", "P3"));
        service.checkNotifications();
        Notification saved = repository.findReportNoticeOf("RP3");
        assertAll(
                () -> assertEquals(NotificationStatus.NOT_DELIVERED, saved.getStatus()),
                () -> assertNull(saved.getChannel()),
                () -> assertEquals(1, auditCount("NOTIFICATION_NOT_DELIVERED")));
    }

    @Test
    @DisplayName("TC02S-25 a report notice is FAILED when the gateway answers false or throws")
    void reportNoticeFailed() {
        reports.add(report("RP1", "P1"));
        reports.add(report("RP2", "P2"));
        gateway.script.add(false);
        gateway.script.add(new IllegalStateException("gateway down"));
        service.checkNotifications();
        assertAll(
                () -> assertEquals(NotificationStatus.FAILED, repository.findReportNoticeOf("RP1").getStatus()),
                () -> assertEquals(NotificationStatus.FAILED, repository.findReportNoticeOf("RP2").getStatus()),
                () -> assertEquals(2, auditCount("NOTIFICATION_FAILED")));
    }

    @Test
    @DisplayName("TC02S-26 a report notice already SENT or NOT_DELIVERED is skipped")
    void skipsReportNoticesAlreadyClosed() {
        reports.add(report("RP1", "P1"));
        reports.add(report("RP2", "P2"));
        repository.save(existing("NOT-0001", null, "RP1", NotificationStatus.SENT));
        repository.save(existing("NOT-0002", null, "RP2", NotificationStatus.NOT_DELIVERED));
        service.checkNotifications();
        assertAll(() -> assertTrue(gateway.sent.isEmpty()), () -> assertTrue(audit.isEmpty()));
    }

    @Test
    @DisplayName("TC02S-27 a FAILED report notice is retried with no time limit and updated in place")
    void retriesFailedReportNotice() {
        reports.add(report("RP1", "P1"));
        repository.save(existing("NOT-0001", null, "RP1", NotificationStatus.FAILED));
        service.checkNotifications();
        Notification saved = repository.findReportNoticeOf("RP1");
        assertAll(
                () -> assertEquals("NOT-0001", saved.getNotificationId()),
                () -> assertEquals(NotificationStatus.SENT, saved.getStatus()),
                () -> assertEquals(NOW, saved.getDate()),
                () -> assertEquals(1, repository.findAll().size()));
    }

    @Test
    @DisplayName("TC02S-28 a report of an inactive or unknown patient is skipped")
    void skipsReportsOfInactiveOrUnknownPatients() {
        reports.add(report("RP4", "P4"));
        reports.add(report("RP9", "P9"));
        service.checkNotifications();
        assertAll(
                () -> assertTrue(repository.findAll().isEmpty()),
                () -> assertTrue(audit.isEmpty()),
                () -> assertTrue(gateway.sent.isEmpty()));
    }

    @Test
    @DisplayName("TC02S-29 a report that fails does not stop the next one")
    void failingReportDoesNotStopTheCheck() {
        reports.add(report("RP1", "P1"));
        reports.add(report("RP2", "P2"));
        gateway.script.add(new IllegalStateException("gateway down"));
        service.checkNotifications();
        assertAll(
                () -> assertEquals(NotificationStatus.FAILED, repository.findReportNoticeOf("RP1").getStatus()),
                () -> assertEquals(NotificationStatus.SENT, repository.findReportNoticeOf("RP2").getStatus()));
    }

    @Test
    @DisplayName("TC02S-30 without validated reports nothing is saved")
    void doesNothingWithoutReports() {
        service.checkNotifications();
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC02S-31 one check handles reminders and report notices")
    void handlesBothPathsInOneCheck() {
        addA1();
        reports.add(report("RP1", "P1"));
        service.checkNotifications();
        assertAll(
                () -> assertEquals(2, repository.findAll().size()),
                () -> assertEquals(NotificationStatus.SENT, repository.findReminderOf("A1").getStatus()),
                () -> assertEquals(NotificationStatus.SENT, repository.findReportNoticeOf("RP1").getStatus()));
    }

    // ------------------------------------------------- consulting the notifications

    private void saveFor(String id, String patient, NotificationStatus status, LocalDateTime date) {
        repository.save(new Notification(id, patient, NotificationType.REMINDER, "A-" + id, null, "text " + id,
                NotificationChannel.EMAIL, date, status));
    }

    @Test
    @DisplayName("TC02S-37 the patient sees all their notifications, every status, and no one else's")
    void returnsOnlyOwnNotifications() throws Exception {
        saveFor("NOT-0001", "P1", NotificationStatus.SENT, NOW.minusHours(3));
        saveFor("NOT-0002", "P1", NotificationStatus.FAILED, NOW.minusHours(2));
        saveFor("NOT-0003", "P1", NotificationStatus.NOT_DELIVERED, NOW.minusHours(1));
        saveFor("NOT-0004", "P2", NotificationStatus.SENT, NOW);
        List<Notification> result = service.getMyNotifications("patient");
        assertAll(
                () -> assertEquals(3, result.size()),
                () -> assertTrue(result.stream().allMatch(n -> n.getPatientId().equals("P1"))),
                () -> assertEquals(3, result.stream().map(Notification::getStatus).distinct().count()));
    }

    @Test
    @DisplayName("TC02S-38 the newest notification comes first")
    void ordersNewestFirst() throws Exception {
        saveFor("NOT-0001", "P1", NotificationStatus.SENT, NOW.minusHours(3));
        saveFor("NOT-0002", "P1", NotificationStatus.SENT, NOW.minusHours(1));
        saveFor("NOT-0003", "P1", NotificationStatus.SENT, NOW.minusHours(2));
        List<Notification> result = service.getMyNotifications("patient");
        assertEquals(List.of("NOT-0002", "NOT-0003", "NOT-0001"),
                result.stream().map(Notification::getNotificationId).toList());
    }

    @Test
    @DisplayName("TC02S-61 notifications with the same date come back with the higher id first")
    void breaksTiesById() throws Exception {
        saveFor("NOT-0001", "P1", NotificationStatus.SENT, NOW);
        saveFor("NOT-0003", "P1", NotificationStatus.SENT, NOW);
        saveFor("NOT-0002", "P1", NotificationStatus.SENT, NOW);
        List<Notification> result = service.getMyNotifications("patient");
        assertEquals(List.of("NOT-0003", "NOT-0002", "NOT-0001"),
                result.stream().map(Notification::getNotificationId).toList());
    }

    @Test
    @DisplayName("TC02S-39 without the permission the access is denied and audited")
    void deniesWithoutPermission() {
        saveFor("NOT-0001", "P1", NotificationStatus.SENT, NOW);
        assertThrows(AccessDeniedException.class, () -> service.getMyNotifications("staff"));
        assertAll(
                () -> assertEquals(1, audit.size()),
                () -> assertEquals("staff", audit.get(0)[0]),
                () -> assertEquals("ACCESS_DENIED", audit.get(0)[1]),
                () -> assertEquals("USE_PATIENT_PORTAL", audit.get(0)[2]),
                () -> assertEquals(0, auditCount("NOTIFICATIONS_ACCESSED")));
    }

    @Test
    @DisplayName("TC02S-40 a null or blank requester is denied")
    void deniesNullAndBlankRequester() {
        assertAll(
                () -> assertThrows(AccessDeniedException.class, () -> service.getMyNotifications(null)),
                () -> assertThrows(AccessDeniedException.class, () -> service.getMyNotifications("")),
                () -> assertThrows(AccessDeniedException.class, () -> service.getMyNotifications("   ")));
    }

    @Test
    @DisplayName("TC02S-41 a user without a linked patient gets the same error as C6")
    void rejectsUnlinkedUser() {
        ValidationException first = assertThrows(ValidationException.class,
                () -> service.getMyNotifications("unlinked"));
        linkedPatients.put("unlinked", "  ");
        ValidationException second = assertThrows(ValidationException.class,
                () -> service.getMyNotifications("unlinked"));
        assertAll(
                () -> assertEquals(NOT_LINKED, first.getMessage()),
                () -> assertEquals(NOT_LINKED, second.getMessage()),
                () -> assertEquals(0, auditCount("NOTIFICATIONS_ACCESSED")));
    }

    @Test
    @DisplayName("TC02S-42 a consultation is audited once with the patient as target")
    void auditsTheConsultation() throws Exception {
        saveFor("NOT-0001", "P1", NotificationStatus.SENT, NOW);
        service.getMyNotifications("patient");
        assertAll(
                () -> assertEquals(1, audit.size()),
                () -> assertEquals("patient", audit.get(0)[0]),
                () -> assertEquals("NOTIFICATIONS_ACCESSED", audit.get(0)[1]),
                () -> assertEquals("PATIENT:P1", audit.get(0)[2]));
    }

    @Test
    @DisplayName("TC02S-43 a patient without notifications gets an empty list, also audited")
    void returnsEmptyListAndAudits() throws Exception {
        List<Notification> result = service.getMyNotifications("patient");
        assertAll(() -> assertTrue(result.isEmpty()), () -> assertEquals(1, auditCount("NOTIFICATIONS_ACCESSED")));
    }

    @Test
    @DisplayName("TC02S-44 the patient comes only from the linked patient of the requester")
    void usesTheLinkedPatient() throws Exception {
        saveFor("NOT-0001", "P1", NotificationStatus.SENT, NOW);
        saveFor("NOT-0002", "P2", NotificationStatus.SENT, NOW);
        permissions.add("other:USE_PATIENT_PORTAL");
        linkedPatients.put("other", "P2");
        assertAll(
                () -> assertEquals("NOT-0001", service.getMyNotifications("patient").get(0).getNotificationId()),
                () -> assertEquals("NOT-0002", service.getMyNotifications("other").get(0).getNotificationId()));
    }

    @Test
    @DisplayName("TC02S-45 changing the returned list does not change the repository")
    void returnedListIsDetached() throws Exception {
        saveFor("NOT-0001", "P1", NotificationStatus.SENT, NOW);
        List<Notification> result = service.getMyNotifications("patient");
        boolean modifiable = true;
        try {
            result.clear();
        } catch (UnsupportedOperationException e) {
            modifiable = false;
        }
        assertAll(
                () -> assertEquals(1, repository.findByPatient("P1").size()),
                () -> assertSame(repository.findById("NOT-0001"), repository.findByPatient("P1").get(0)));
        assertTrue(modifiable || result.size() == 1);
    }

    // --------------------------------------------------------------------- fakes

    /** Gateway that follows a script (true, false or an exception) and records every message. */
    private static final class FakeGateway implements IMessagingGateway {
        private final Deque<Object> script = new ArrayDeque<>();
        private final List<String[]> sent = new ArrayList<>();

        @Override
        public boolean send(NotificationChannel channel, String address, String text) {
            sent.add(new String[] {channel.name(), address, text});
            Object next = script.poll();
            if (next instanceof RuntimeException exception) {
                throw exception;
            }
            return next == null || (Boolean) next;
        }
    }

    /** Roles of C1: permissions as "user:CODE" and the linked patient of each user; the rest is not used here. */
    private static final class FakeRoles implements IRoleManagementService {
        private final Set<String> permissions;
        private final Map<String, String> linkedPatients;

        FakeRoles(Set<String> permissions, Map<String, String> linkedPatients) {
            this.permissions = permissions;
            this.linkedPatients = linkedPatients;
        }

        @Override
        public boolean hasPermission(String username, String permissionCode) {
            return permissions.contains(username + ":" + permissionCode);
        }

        @Override
        public String getLinkedPatientId(String username) {
            return linkedPatients.get(username);
        }

        @Override
        public List<Role> getRoles(String username) {
            return List.of();
        }

        @Override
        public List<Permission> getPermissions(String username) {
            return List.of();
        }

        @Override
        public List<Permission> getAvailablePermissions() {
            return List.of();
        }

        @Override
        public List<UserAccount> getUsers() {
            return List.of();
        }

        @Override
        public List<Role> getAvailableRoles() {
            return List.of();
        }

        @Override
        public void assignRole(String requester, Role role, UserAccount user) {
            // not used by C8
        }

        @Override
        public void revokeRole(String requester, Role role, UserAccount user) {
            // not used by C8
        }

        @Override
        public void assignPermission(String requester, Role role, Permission permission) {
            // not used by C8
        }

        @Override
        public void revokePermission(String requester, Role role, Permission permission) {
            // not used by C8
        }
    }
}
