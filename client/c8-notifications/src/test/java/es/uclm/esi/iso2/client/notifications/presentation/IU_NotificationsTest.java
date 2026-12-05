package es.uclm.esi.iso2.client.notifications.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.notifications.contracts.INotificationService;
import es.uclm.esi.iso2.common.notifications.domain.Notification;
import es.uclm.esi.iso2.common.notifications.domain.NotificationChannel;
import es.uclm.esi.iso2.common.notifications.domain.NotificationStatus;
import es.uclm.esi.iso2.common.notifications.domain.NotificationType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the screen {@code IU_Notifications}, written from {@code UC02-client-test-design.md} (TC02C-01 to TC02C-12)
 * before the screen exists. They run on the Swing event thread without opening a window. The screen is created with the
 * service, the requester and the action of <em>Back</em>; it loads the list only when {@code loadNotifications()} is
 * called, and it gives {@code getNotificationsTable()} and {@code getStatusMessage()} to read it.
 */
class IU_NotificationsTest {
    private static final String REQUESTER = "patient";
    private static final String EMPTY = "You have no notifications.";
    private static final String DENIED = "You do not have permission to consult notifications.";
    private static final String NOT_LINKED = "No patient record is linked to this user account";
    private static final String LOAD_FAILED = "The notifications could not be loaded.";

    private static final Notification N1 = new Notification("NOT-0001", "P1", NotificationType.REMINDER, "A1", null,
            "Reminder: you have an appointment.", NotificationChannel.EMAIL, LocalDateTime.of(2026, 11, 10, 10, 0),
            NotificationStatus.SENT);
    private static final Notification N2 = new Notification("NOT-0002", "P1", NotificationType.REPORT_AVAILABLE, null,
            "RP1", "A new diagnostic report is available.", NotificationChannel.SMS,
            LocalDateTime.of(2026, 11, 9, 9, 30), NotificationStatus.FAILED);
    private static final Notification N3 = new Notification("NOT-0003", "P1", NotificationType.REMINDER, "A2", null,
            "Reminder: second appointment.", null, LocalDateTime.of(2026, 11, 8, 8, 5),
            NotificationStatus.NOT_DELIVERED);

    private final FakeNotificationService service = new FakeNotificationService();
    private int backs;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC02C-01 the table has the four columns and one row per notification")
    void showsColumnsAndRows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N1, N2, N3);
            IU_Notifications screen = open();
            JTable table = screen.getNotificationsTable();
            assertEquals(4, table.getColumnCount());
            assertEquals("Date", table.getColumnName(0));
            assertEquals("Type", table.getColumnName(1));
            assertEquals("Status", table.getColumnName(2));
            assertEquals("Message", table.getColumnName(3));
            assertEquals(3, table.getRowCount());
        });
    }

    @Test
    @DisplayName("TC02C-02 the dates are shown as dd/MM/yyyy HH:mm")
    void formatsDates() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N1, N2, N3);
            JTable table = open().getNotificationsTable();
            assertEquals("10/11/2026 10:00", table.getValueAt(0, 0));
            assertEquals("09/11/2026 09:30", table.getValueAt(1, 0));
            assertEquals("08/11/2026 08:05", table.getValueAt(2, 0));
        });
    }

    @Test
    @DisplayName("TC02C-03 types, statuses and messages are shown with their labels")
    void showsLabels() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N1, N2, N3);
            JTable table = open().getNotificationsTable();
            assertEquals("Reminder", table.getValueAt(0, 1));
            assertEquals("Report available", table.getValueAt(1, 1));
            assertEquals("Reminder", table.getValueAt(2, 1));
            assertEquals("Sent", table.getValueAt(0, 2));
            assertEquals("Failed", table.getValueAt(1, 2));
            assertEquals("Not delivered", table.getValueAt(2, 2));
            assertEquals(N1.getText(), table.getValueAt(0, 3));
            assertEquals(N2.getText(), table.getValueAt(1, 3));
            assertEquals(N3.getText(), table.getValueAt(2, 3));
        });
    }

    @Test
    @DisplayName("TC02C-04 the rows keep the order received")
    void keepsTheOrderReceived() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N3, N1, N2);
            JTable table = open().getNotificationsTable();
            assertEquals(N3.getText(), table.getValueAt(0, 3));
            assertEquals(N1.getText(), table.getValueAt(1, 3));
            assertEquals(N2.getText(), table.getValueAt(2, 3));
        });
    }

    @Test
    @DisplayName("TC02C-05 no cell of the table is editable")
    void tableIsReadOnly() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N1);
            JTable table = open().getNotificationsTable();
            for (int column = 0; column < table.getColumnCount(); column++) {
                assertFalse(table.isCellEditable(0, column));
            }
        });
    }

    @Test
    @DisplayName("TC02C-06 an empty list shows the empty message")
    void showsEmptyMessage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of();
            IU_Notifications screen = open();
            assertEquals(0, screen.getNotificationsTable().getRowCount());
            assertEquals(EMPTY, screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC02C-07 a denied access shows the message and leaves only Back enabled")
    void showsAccessDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.denied = true;
            IU_Notifications screen = open();
            assertEquals(0, screen.getNotificationsTable().getRowCount());
            assertEquals(DENIED, screen.getStatusMessage());
            assertTrue(backButton(screen).isEnabled());
            assertEquals(List.of("Back"), enabledButtons(screen));
        });
    }

    @Test
    @DisplayName("TC02C-08 a user without a linked patient sees the text of the server")
    void showsValidationText() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.invalid = new ValidationException(List.of(NOT_LINKED));
            IU_Notifications screen = open();
            assertEquals(0, screen.getNotificationsTable().getRowCount());
            assertEquals(NOT_LINKED, screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC02C-09 an unexpected error shows a generic message")
    void showsGenericMessageOnUnexpectedError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.failure = new IllegalStateException("boom");
            IU_Notifications screen = open();
            assertEquals(0, screen.getNotificationsTable().getRowCount());
            assertEquals(LOAD_FAILED, screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC02C-10 Back runs its action once and is enabled in every state")
    void backIsAlwaysEnabled() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N1);
            assertTrue(backButton(open()).isEnabled());
            service.answer = List.of();
            assertTrue(backButton(open()).isEnabled());
            service.denied = true;
            assertTrue(backButton(open()).isEnabled());
            service.denied = false;
            service.failure = new IllegalStateException("boom");
            assertTrue(backButton(open()).isEnabled());
            service.failure = null;
            service.answer = List.of(N1);
            IU_Notifications screen = open();
            assertEquals(0, backs);
            backButton(screen).doClick(0);
            assertEquals(1, backs);
        });
    }

    @Test
    @DisplayName("TC02C-11 each load calls the service once with the requester")
    void callsTheServiceOnceWithTheRequester() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N1);
            open();
            assertEquals(List.of(REQUESTER), service.requesters);
        });
    }

    @Test
    @DisplayName("TC02C-12 a second load replaces the rows of the first one")
    void secondLoadReplacesTheRows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.answer = List.of(N1, N2, N3);
            IU_Notifications screen = open();
            service.answer = List.of(N2);
            screen.loadNotifications();
            assertEquals(1, screen.getNotificationsTable().getRowCount());
            assertEquals(N2.getText(), screen.getNotificationsTable().getValueAt(0, 3));
            assertEquals(2, service.requesters.size());
        });
    }

    /** Creates the screen and loads it, as {@code Main} does. */
    private IU_Notifications open() {
        service.requesters.clear();
        IU_Notifications screen = new IU_Notifications(service, REQUESTER, () -> backs++);
        screen.loadNotifications();
        return screen;
    }

    private static JButton backButton(Container root) {
        JButton back = findComponent(root, JButton.class, button -> "Back".equals(button.getText()));
        assertNotNull(back, "the screen needs a Back button");
        return back;
    }

    private static List<String> enabledButtons(Container root) {
        List<String> enabled = new ArrayList<>();
        collectEnabledButtons(root, enabled);
        return enabled;
    }

    private static void collectEnabledButtons(Container root, List<String> enabled) {
        for (Component child : root.getComponents()) {
            if (child instanceof JButton button && button.isEnabled() && !button.getText().isEmpty()) {
                enabled.add(button.getText());
            }
            if (child instanceof Container container) {
                collectEnabledButtons(container, enabled);
            }
        }
    }

    private static <T extends Component> T findComponent(Container root, Class<T> type, Predicate<T> matcher) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && matcher.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T nested = findComponent(container, type, matcher);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    /** Hand-written fake of {@link INotificationService}: it records the requesters and gives the scripted answer. */
    private static final class FakeNotificationService implements INotificationService {
        private final List<String> requesters = new ArrayList<>();
        private List<Notification> answer = List.of();
        private boolean denied;
        private ValidationException invalid;
        private RuntimeException failure;

        @Override
        public List<Notification> getMyNotifications(String requester)
                throws AccessDeniedException, ValidationException {
            requesters.add(requester);
            if (denied) {
                throw new AccessDeniedException(requester);
            }
            if (invalid != null) {
                throw invalid;
            }
            if (failure != null) {
                throw failure;
            }
            return answer;
        }
    }
}
