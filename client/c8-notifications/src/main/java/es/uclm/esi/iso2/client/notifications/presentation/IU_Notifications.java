package es.uclm.esi.iso2.client.notifications.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.notifications.contracts.INotificationService;
import es.uclm.esi.iso2.common.notifications.domain.Notification;
import es.uclm.esi.iso2.common.notifications.domain.NotificationStatus;
import es.uclm.esi.iso2.common.notifications.domain.NotificationType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Read-only screen where a patient consults their notifications: the reminders of their appointments and the notices
 * of their reports (UC02, C8 1.0.0). The server sends them newest first and the screen keeps that order. It loads the
 * list only when {@link #loadNotifications()} is called.
 */
public final class IU_Notifications extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String TITLE = "My notifications";
    private static final String EMPTY_MESSAGE = "You have no notifications.";
    private static final String DENIED_MESSAGE = "You do not have permission to consult notifications.";
    private static final String LOAD_FAILED = "The notifications could not be loaded.";

    private final transient INotificationService service;
    private final String requester;
    private final transient Runnable onBack;

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[] {"Date", "Type", "Status", "Message"}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();

    /**
     * Creates the screen. The list is not read until {@link #loadNotifications()} is called.
     *
     * @param service the contract of C8 to consult the notifications of the patient
     * @param requester the username of the patient
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_Notifications(INotificationService service, String requester, Runnable onBack) {
        this.service = service;
        this.requester = requester;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel(TITLE));
        add(header, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(4, 4));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('K');
        btnBack.addActionListener(event -> onBack.run());
        buttons.add(btnBack);
        footer.add(buttons, BorderLayout.NORTH);
        footer.add(lblStatus, BorderLayout.CENTER);
        return footer;
    }

    /** Reads the notifications of the patient and shows them, or the reason why they cannot be shown (UC02). */
    public void loadNotifications() {
        try {
            List<Notification> notifications = service.getMyNotifications(requester);
            if (notifications == null || notifications.isEmpty()) {
                showEmpty();
            } else {
                showNotifications(notifications);
            }
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of(LOAD_FAILED));
        }
    }

    /**
     * Shows the notifications in the order received.
     *
     * @param notifications the notifications of the patient, newest first
     */
    public void showNotifications(List<Notification> notifications) {
        model.setRowCount(0);
        for (Notification notification : notifications) {
            model.addRow(new Object[] {notification.getDate().format(DATE), typeLabel(notification.getType()),
                    statusLabel(notification.getStatus()), notification.getText()});
        }
        showMessage(" ", textColor);
    }

    /** Shows that the patient has no notifications. */
    public void showEmpty() {
        model.setRowCount(0);
        showMessage(EMPTY_MESSAGE, textColor);
    }

    /**
     * Clears the table and shows the errors.
     *
     * @param errors the messages to show
     */
    public void showErrors(List<String> errors) {
        model.setRowCount(0);
        showMessage(String.join("; ", errors), ERROR_COLOR);
    }

    /** Clears the table and tells the user that the notifications cannot be consulted. */
    public void showAccessDenied() {
        model.setRowCount(0);
        showMessage(DENIED_MESSAGE, ERROR_COLOR);
    }

    private void showMessage(String message, Color color) {
        lblStatus.setForeground(color);
        lblStatus.setText(message);
    }

    private static String typeLabel(NotificationType type) {
        return type == NotificationType.REMINDER ? "Reminder" : "Report available";
    }

    private static String statusLabel(NotificationStatus status) {
        return switch (status) {
            case SENT -> "Sent";
            case FAILED -> "Failed";
            case NOT_DELIVERED -> "Not delivered";
        };
    }

    /**
     * The table of notifications, for the tests (UC02).
     *
     * @return the table that lists the notifications of the patient
     */
    public JTable getNotificationsTable() {
        return table;
    }

    /**
     * The text of the message area, for the tests (UC02).
     *
     * @return the message currently shown in the status label
     */
    public String getStatusMessage() {
        return lblStatus.getText();
    }
}
