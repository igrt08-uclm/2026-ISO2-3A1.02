package es.uclm.esi.iso2.client.portal.presentation;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.CANCELLED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.RESCHEDULED;
import static es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus.PENDING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.portal.contracts.IPatientAppointmentService;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequest;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Exercises the UC01 appointments panel on the EDT without opening a window. */
class IU_PatientAppointmentsTest {
    private static final String REQUESTER = "patient";
    private static final String DATES = "Tuesday morning";
    private static final String REASON = "Work shift";
    private static final String EMPTY = "You have no upcoming scheduled appointments.";
    private static final String DENIED = "Access denied: you do not have permission to use the patient portal.";
    private static final String REFRESH_FAILED = "Action completed, but the appointment list could not be refreshed.";
    private static final String CANCEL_QUESTION = "Cancel appointment A1? This action cannot be undone.";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 30);
    private static final PatientAppointmentView A1 = view("A1", 9, "R1", "Radiograph", "Remove jewellery",
            BOOKED, false, false);
    private static final PatientAppointmentView A2 = view("A2", 11, "R2", "Ultrasound", "Drink water",
            RESCHEDULED, true, true);
    private static final PatientAppointmentView A3 = view("A3", 12, "R1", "Radiograph", "Remove jewellery",
            BOOKED, false, false);
    private static final PatientAppointmentView CONFIRMED_A1 = view("A1", 9, "R1", "Radiograph",
            "Remove jewellery", BOOKED, true, false);
    private static final PatientAppointmentView PENDING_A1 = view("A1", 9, "R1", "Radiograph",
            "Remove jewellery", BOOKED, false, true);

    private final FakeService service = new FakeService();
    private final List<String> questions = new ArrayList<>();
    private boolean answer = true;
    private int backs;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC01C-01 loads rows in service order")
    void loadsRowsInServiceOrder() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.upcoming = List.of(A2, A1);

            IU_PatientAppointments screen = open();

            JTable table = screen.getAppointmentsTable();
            assertCalls(load());
            assertNotNull(component(screen, JLabel.class, label -> "My Appointments".equals(label.getText())));
            assertEquals(7, table.getColumnCount());
            List<String> columns = new ArrayList<>();
            for (int index = 0; index < table.getColumnCount(); index++) {
                columns.add(table.getColumnName(index));
                assertFalse(table.isCellEditable(0, index));
                assertFalse(table.isCellEditable(1, index));
            }
            assertEquals(List.of("ID", "Date & Time", "Test Type", "Room", "Preparation", "Confirmed", "Reschedule"), columns);
            assertEquals(ListSelectionModel.SINGLE_SELECTION, table.getSelectionModel().getSelectionMode());
            assertEquals(2, table.getRowCount());
            assertRow(table, 0, "A2", "30/11/2026 11:00", "Ultrasound", "R2", "Drink water", "Yes", "Pending");
            assertRow(table, 1, "A1", "30/11/2026 09:00", "Radiograph", "R1", "Remove jewellery", "No", "—");
        });
    }

    @Test
    @DisplayName("TC01C-02 shows empty list")
    void showsEmptyList() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.upcoming = List.of();

            IU_PatientAppointments screen = open();

            assertCalls(load());
            assertEmptyState(screen);
        });
    }

    @Test
    @DisplayName("TC01C-03 clears stale rows on denied load")
    void clearsStaleRowsOnDeniedLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.loadFailure = denied();

            screen.loadData();

            assertCalls(load(), load());
            assertDenied(screen);
        });
    }

    @Test
    @DisplayName("TC01C-04 shows missing linked patient")
    void showsMissingLinkedPatient() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = invalid("No patient record is linked to this user account");

            IU_PatientAppointments screen = open();

            assertCalls(load());
            assertEquals(0, screen.getAppointmentsTable().getRowCount());
            assertError(screen, "No patient record is linked to this user account");
        });
    }

    @Test
    @DisplayName("TC01C-05 shows unexpected load error")
    void showsUnexpectedLoadError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = offline();

            IU_PatientAppointments screen = open();

            assertCalls(load());
            assertError(screen, "The appointments could not be read: Offline");
        });
    }

    @Test
    @DisplayName("TC01C-06 reenables actions after successful load")
    void reenablesActionsAfterSuccessfulLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.loadFailure = denied();
            screen.loadData();
            service.loadFailure = null;
            service.upcoming = List.of(A3);

            screen.loadData();
            select(screen, 0);

            assertCalls(load(), load(), load());
            assertEquals(1, screen.getAppointmentsTable().getRowCount());
            assertEquals("A3", screen.getAppointmentsTable().getValueAt(0, 0));
            assertActions(screen, true, true, true);
        });
    }

    @Test
    @DisplayName("TC01C-07 shows empty state after denied load")
    void showsEmptyStateAfterDeniedLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.loadFailure = denied();
            screen.loadData();
            service.loadFailure = null;
            service.upcoming = List.of();

            screen.loadData();

            assertCalls(load(), load(), load());
            assertEmptyState(screen);
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC01C-08 disables actions without selection")
    void disablesActionsWithoutSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = open();

            screen.getConfirmButton().doClick(0);
            screen.getRescheduleButton().doClick(0);
            screen.getCancelButton().doClick(0);

            assertActions(screen, false, false, false);
            assertButton(screen.getConfirmButton(), "Confirm appointment", KeyEvent.VK_O);
            assertButton(screen.getRescheduleButton(), "Request reschedule", KeyEvent.VK_R);
            assertButton(screen.getCancelButton(), "Cancel appointment", KeyEvent.VK_C);
            assertButton(backButton(screen), "Back", KeyEvent.VK_K);
            assertTrue(backButton(screen).isEnabled());
            assertCalls(load());
            assertTrue(questions.isEmpty());
        });
    }

    @Test
    @DisplayName("TC01C-09 enables actions for unconfirmed selection")
    void enablesActionsForUnconfirmedSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = open();

            select(screen, 0);

            assertActions(screen, true, true, true);
            assertCalls(load());
        });
    }

    @Test
    @DisplayName("TC01C-10 disables confirm for confirmed selection")
    void disablesConfirmForConfirmedSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.upcoming = List.of(A1, A2);
            IU_PatientAppointments screen = openWithA1Selected();

            select(screen, 1);
            screen.getConfirmButton().doClick(0);

            assertActions(screen, false, true, true);
            assertCalls(load());
        });
    }

    @Test
    @DisplayName("TC01C-11 disables actions when selection is cleared")
    void disablesActionsWhenSelectionIsCleared() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getAppointmentsTable().clearSelection();

            assertActions(screen, false, false, false);
            assertCalls(load());
        });
    }

    @Test
    @DisplayName("TC01C-12 confirms selected appointment and reloads")
    void confirmsSelectedAppointmentAndReloads() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.upcoming = List.of(CONFIRMED_A1);

            screen.getConfirmButton().doClick(0);

            assertCalls(load(), confirmCall(), load());
            assertEquals(1, screen.getAppointmentsTable().getRowCount());
            assertEquals("Yes", screen.getAppointmentsTable().getValueAt(0, 5));
            assertSuccess(screen, "Appointment A1 confirmed.");
        });
    }

    @Test
    @DisplayName("TC01C-13 shows cancelled confirmation error")
    void showsCancelledConfirmationError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.confirmFailure = invalid("Cancelled appointments cannot be modified");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getConfirmButton().doClick(0);

            assertCalls(load(), confirmCall());
            assertError(screen, "Cancelled appointments cannot be modified");
        });
    }

    @Test
    @DisplayName("TC01C-14 shows past confirmation error")
    void showsPastConfirmationError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.confirmFailure = invalid("Past appointments cannot be modified");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getConfirmButton().doClick(0);

            assertCalls(load(), confirmCall());
            assertError(screen, "Past appointments cannot be modified");
        });
    }

    @Test
    @DisplayName("TC01C-15 shows confirmation denial")
    void showsConfirmationDenial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.confirmFailure = denied();
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getConfirmButton().doClick(0);

            assertCalls(load(), confirmCall());
            assertDenied(screen);
        });
    }

    @Test
    @DisplayName("TC01C-16 shows confirmation refresh failure")
    void showsConfirmationRefreshFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.loadFailure = invalid("Fixture read error");

            screen.getConfirmButton().doClick(0);

            assertCalls(load(), confirmCall(), load());
            assertError(screen, REFRESH_FAILED);
        });
    }

    @Test
    @DisplayName("TC01C-17 shows unexpected confirmation error")
    void showsUnexpectedConfirmationError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.confirmFailure = offline();
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getConfirmButton().doClick(0);

            assertCalls(load(), confirmCall());
            assertError(screen, "The appointment could not be confirmed: Offline");
        });
    }

    @Test
    @DisplayName("TC01C-18 submits reschedule and displays pending")
    void submitsRescheduleAndDisplaysPending() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.upcoming = List.of(PENDING_A1);
            Object originalSlot = screen.getAppointmentsTable().getValueAt(0, 1);

            screen.onRequestReschedule("A1", DATES, REASON);

            assertCalls(load(), reschedule(DATES, REASON), load());
            assertEquals(1, screen.getAppointmentsTable().getRowCount());
            assertEquals("A1", screen.getAppointmentsTable().getValueAt(0, 0));
            assertEquals(originalSlot, screen.getAppointmentsTable().getValueAt(0, 1));
            assertEquals("Pending", screen.getAppointmentsTable().getValueAt(0, 6));
            assertSuccess(screen, "Reschedule request REQ-0001 submitted to admissions staff.");
        });
    }

    @Test
    @DisplayName("TC01C-19 shows missing preferred dates")
    void showsMissingPreferredDates() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.rescheduleFailure = invalid("Preferred dates are required");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", "", REASON);

            assertCalls(load(), reschedule("", REASON));
            assertError(screen, "Preferred dates are required");
        });
    }

    @Test
    @DisplayName("TC01C-20 shows overlong reason")
    void showsOverlongReason() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String reason = "r".repeat(501);
            service.rescheduleFailure = invalid("The reason must be at most 500 characters");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", DATES, reason);

            assertCalls(load(), reschedule(DATES, reason));
            assertError(screen, "The reason must be at most 500 characters");
        });
    }

    @Test
    @DisplayName("TC01C-21 shows both required field errors")
    void showsBothRequiredFieldErrors() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.rescheduleFailure = invalid("Preferred dates are required", "The reason is required");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", "", "");

            assertCalls(load(), reschedule("", ""));
            assertError(screen, "Preferred dates are required", "The reason is required");
        });
    }

    @Test
    @DisplayName("TC01C-22 shows duplicate pending request")
    void showsDuplicatePendingRequest() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.upcoming = List.of(PENDING_A1);
            service.rescheduleFailure = invalid("There is already a pending reschedule request for this appointment");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", DATES, REASON);

            assertCalls(load(), reschedule(DATES, REASON));
            assertError(screen, "There is already a pending reschedule request for this appointment");
        });
    }

    @Test
    @DisplayName("TC01C-23 shows reschedule denial")
    void showsRescheduleDenial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.rescheduleFailure = denied();
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", DATES, REASON);

            assertCalls(load(), reschedule(DATES, REASON));
            assertDenied(screen);
        });
    }

    @Test
    @DisplayName("TC01C-24 shows reschedule refresh failure")
    void showsRescheduleRefreshFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.loadFailure = denied();

            screen.onRequestReschedule("A1", DATES, REASON);

            assertCalls(load(), reschedule(DATES, REASON), load());
            assertError(screen, REFRESH_FAILED);
        });
    }

    @Test
    @DisplayName("TC01C-25 shows unexpected reschedule error")
    void showsUnexpectedRescheduleError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.rescheduleFailure = offline();
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", DATES, REASON);

            assertCalls(load(), reschedule(DATES, REASON));
            assertError(screen, "The reschedule request could not be sent: Offline");
        });
    }

    @Test
    @DisplayName("TC01C-26 leaves appointment unchanged when cancel declined")
    void leavesAppointmentUnchangedWhenCancelDeclined() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            answer = false;
            String previousStatus = screen.getStatusMessage();

            screen.getCancelButton().doClick(0);

            assertEquals(List.of(CANCEL_QUESTION), questions);
            assertCalls(load());
            assertEquals(1, screen.getAppointmentsTable().getRowCount());
            assertEquals("A1", screen.getAppointmentsTable().getValueAt(0, 0));
            assertEquals(0, screen.getAppointmentsTable().getSelectedRow());
            assertEquals(previousStatus, screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC01C-27 cancels selected appointment and reloads")
    void cancelsSelectedAppointmentAndReloads() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.upcoming = List.of();

            screen.getCancelButton().doClick(0);

            assertEquals(List.of(CANCEL_QUESTION), questions);
            assertCalls(load(), cancelCall(), load());
            assertEquals(0, screen.getAppointmentsTable().getRowCount());
            assertSuccess(screen, "Appointment A1 cancelled.");
        });
    }

    @Test
    @DisplayName("TC01C-28 shows cancellation validation error")
    void showsCancellationValidationError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.cancelFailure = invalid("Cancelled appointments cannot be modified");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getCancelButton().doClick(0);

            assertEquals(List.of(CANCEL_QUESTION), questions);
            assertCalls(load(), cancelCall());
            assertError(screen, "Cancelled appointments cannot be modified");
        });
    }

    @Test
    @DisplayName("TC01C-29 shows cancellation denial")
    void showsCancellationDenial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.cancelFailure = denied();
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getCancelButton().doClick(0);

            assertCalls(load(), cancelCall());
            assertDenied(screen);
        });
    }

    @Test
    @DisplayName("TC01C-30 shows cancellation refresh failure")
    void showsCancellationRefreshFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientAppointments screen = openWithA1Selected();
            service.loadFailure = offline();

            screen.getCancelButton().doClick(0);

            assertCalls(load(), cancelCall(), load());
            assertError(screen, REFRESH_FAILED);
        });
    }

    @Test
    @DisplayName("TC01C-31 shows unexpected cancellation error")
    void showsUnexpectedCancellationError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.cancelFailure = offline();
            IU_PatientAppointments screen = openWithA1Selected();

            screen.getCancelButton().doClick(0);

            assertCalls(load(), cancelCall());
            assertError(screen, "The appointment could not be cancelled: Offline");
        });
    }

    @Test
    @DisplayName("TC01C-32 runs back callback when access is denied")
    void runsBackCallbackWhenAccessIsDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = denied();
            IU_PatientAppointments screen = open();

            backButton(screen).doClick(0);

            assertEquals(1, backs);
            assertCalls(load());
            assertTrue(questions.isEmpty());
        });
    }

    @Test
    @DisplayName("TC01C-33 shows missing reason")
    void showsMissingReason() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.rescheduleFailure = invalid("The reason is required");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", DATES, "");

            assertCalls(load(), reschedule(DATES, ""));
            assertError(screen, "The reason is required");
        });
    }

    @Test
    @DisplayName("TC01C-34 shows overlong preferred dates")
    void showsOverlongPreferredDates() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String dates = "d".repeat(501);
            service.rescheduleFailure = invalid("Preferred dates must be at most 500 characters");
            IU_PatientAppointments screen = openWithA1Selected();

            screen.onRequestReschedule("A1", dates, REASON);

            assertCalls(load(), reschedule(dates, REASON));
            assertError(screen, "Preferred dates must be at most 500 characters");
        });
    }

    private IU_PatientAppointments open() {
        return new IU_PatientAppointments(service, REQUESTER, question -> {
            questions.add(question);
            return answer;
        }, () -> backs++);
    }

    private IU_PatientAppointments openWithA1Selected() {
        IU_PatientAppointments screen = open();
        select(screen, 0);
        return screen;
    }

    private static void select(IU_PatientAppointments screen, int row) {
        screen.getAppointmentsTable().setRowSelectionInterval(row, row);
    }

    private void assertCalls(Call... expected) {
        assertEquals(List.of(expected), service.calls);
    }

    private static void assertRow(JTable table, int row, String... expected) {
        for (int column = 0; column < expected.length; column++) {
            assertEquals(expected[column], table.getValueAt(row, column), table.getColumnName(column));
        }
    }

    private static void assertActions(IU_PatientAppointments screen, boolean confirm, boolean reschedule, boolean cancel) {
        assertEquals(confirm, screen.getConfirmButton().isEnabled(), "Confirm");
        assertEquals(reschedule, screen.getRescheduleButton().isEnabled(), "Reschedule");
        assertEquals(cancel, screen.getCancelButton().isEnabled(), "Cancel");
    }

    private static void assertEmptyState(IU_PatientAppointments screen) {
        assertEquals(0, screen.getAppointmentsTable().getRowCount());
        assertEquals(EMPTY, screen.getStatusMessage());
        assertEquals(new JLabel().getForeground(), statusColor(screen));
        assertActions(screen, false, false, false);
    }

    private static void assertDenied(IU_PatientAppointments screen) {
        assertError(screen, DENIED);
        assertEquals(0, screen.getAppointmentsTable().getRowCount());
        assertEquals(-1, screen.getAppointmentsTable().getSelectedRow());
        assertActions(screen, false, false, false);
        assertTrue(backButton(screen).isEnabled());
    }

    private static void assertError(IU_PatientAppointments screen, String... expectedMessages) {
        String actual = screen.getStatusMessage();
        for (String message : expectedMessages) {
            assertTrue(actual.contains(message), actual);
        }
        Color color = statusColor(screen);
        assertTrue(color.getRed() > color.getGreen() && color.getRed() > color.getBlue(), "Error is red");
    }

    private static void assertSuccess(IU_PatientAppointments screen, String expected) {
        assertEquals(expected, screen.getStatusMessage());
        Color color = statusColor(screen);
        assertTrue(color.getGreen() > color.getRed() && color.getGreen() > color.getBlue(), "Success is green");
    }

    private static void assertButton(JButton button, String label, int mnemonic) {
        assertEquals(label, button.getText());
        assertEquals(mnemonic, button.getMnemonic());
    }

    private static JButton backButton(IU_PatientAppointments screen) {
        JButton button = component(screen, JButton.class, candidate -> "Back".equals(candidate.getText()));
        assertNotNull(button, "Back button");
        return button;
    }

    private static Color statusColor(IU_PatientAppointments screen) {
        JLabel label = component(screen, JLabel.class, candidate -> screen.getStatusMessage().equals(candidate.getText()));
        assertNotNull(label, "Status label");
        return label.getForeground();
    }

    private static <T extends Component> T component(Component root, Class<T> type, Predicate<T> matches) {
        if (type.isInstance(root) && matches.test(type.cast(root))) {
            return type.cast(root);
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                T match = component(child, type, matches);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }

    private static PatientAppointmentView view(String id, int hour, String room, String testName, String prep,
            AppointmentStatus status, boolean confirmed, boolean pending) {
        LocalDateTime start = DAY.atTime(hour, 0);
        Appointment appointment = new Appointment(id, "NEED-" + id, "P1", "T-" + id, room, "physician",
                start, start.plusMinutes(30), status, confirmed);
        return new PatientAppointmentView(appointment, testName, prep, pending);
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException(REQUESTER);
    }

    private static ValidationException invalid(String... messages) {
        return new ValidationException(List.of(messages));
    }

    private static IllegalStateException offline() {
        return new IllegalStateException("Offline");
    }

    private static Call load() {
        return new Call("load", List.of(REQUESTER));
    }

    private static Call confirmCall() {
        return new Call("confirm", List.of(REQUESTER, "A1"));
    }

    private static Call reschedule(String dates, String reason) {
        return new Call("reschedule", List.of(REQUESTER, "A1", dates, reason));
    }

    private static Call cancelCall() {
        return new Call("cancel", List.of(REQUESTER, "A1"));
    }

    private record Call(String action, List<String> arguments) { }

    /** Supplies scripted outcomes and records calls without implementing server validation. */
    private static final class FakeService implements IPatientAppointmentService {
        private final List<Call> calls = new ArrayList<>();
        private List<PatientAppointmentView> upcoming = List.of(A1);
        private Exception loadFailure;
        private Exception confirmFailure;
        private Exception rescheduleFailure;
        private Exception cancelFailure;

        @Override
        public List<PatientAppointmentView> getMyUpcomingAppointments(String requester)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("load", List.of(requester)));
            throwIfSet(loadFailure);
            return upcoming;
        }

        @Override
        public Appointment confirmAppointment(String requester, String id)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("confirm", List.of(requester, id)));
            throwIfSet(confirmFailure);
            return CONFIRMED_A1.getAppointment();
        }

        @Override
        public RescheduleRequest requestReschedule(String requester, String id, String dates, String reason)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("reschedule", List.of(requester, id, dates, reason)));
            throwIfSet(rescheduleFailure);
            return new RescheduleRequest("REQ-0001", id, "P1", DAY.atStartOfDay(), dates, reason, PENDING);
        }

        @Override
        public Appointment cancelAppointment(String requester, String id)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("cancel", List.of(requester, id)));
            throwIfSet(cancelFailure);
            return view(id, 9, "R1", "Radiograph", "Remove jewellery", CANCELLED, false, false).getAppointment();
        }

        @Override
        public List<RescheduleRequest> getPendingRescheduleRequests(String requester) {
            throw new AssertionError("The patient screen cannot list admissions requests");
        }

        @Override
        public RescheduleRequest markRescheduleRequestHandled(String requester, String requestId) {
            throw new AssertionError("The patient screen cannot handle admissions requests");
        }

        private static void throwIfSet(Exception failure) throws AccessDeniedException, ValidationException {
            if (failure instanceof AccessDeniedException denied) {
                throw denied;
            }
            if (failure instanceof ValidationException invalid) {
                throw invalid;
            }
            if (failure instanceof RuntimeException unexpected) {
                throw unexpected;
            }
        }
    }
}
