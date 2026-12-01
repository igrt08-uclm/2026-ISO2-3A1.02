package es.uclm.esi.iso2.client.appointments.presentation;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Shared footer and status-line support for the appointment management screens ({@link IU_ManageAppointments} and
 * {@link IU_ManageWaitlist}).
 */
final class AppointmentScreenSupport {
    private static final Color OK_COLOR = new Color(0, 128, 0);
    private static final Color ERROR_COLOR = new Color(180, 0, 0);

    private final String deniedMessage;
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();

    /**
     * Creates the support helper with the message shown when the user lacks permission.
     *
     * @param deniedMessage the access-denied message (without the warning prefix)
     */
    AppointmentScreenSupport(String deniedMessage) {
        this.deniedMessage = deniedMessage;
    }

    /**
     * Builds the screen footer containing the status line and the <em>Back</em> button.
     *
     * @param onBack what to do when the user presses <em>Back</em>
     * @return the footer panel
     */
    JPanel buildFooter(Runnable onBack) {
        JPanel footer = new JPanel(new BorderLayout(4, 4));
        footer.add(lblStatus, BorderLayout.CENTER);
        JPanel back = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('K');
        btnBack.addActionListener(event -> onBack.run());
        back.add(btnBack);
        footer.add(back, BorderLayout.EAST);
        return footer;
    }

    /**
     * Shows a message of information in the default colour of the screen, so that an error before it does not leave its
     * colour.
     *
     * @param message the message
     */
    void showInformation(String message) {
        lblStatus.setForeground(textColor);
        lblStatus.setText(message);
    }

    /**
     * Shows every error, together and in red.
     *
     * @param errors the messages to show
     */
    void showErrors(List<String> errors) {
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText(errors.size() == 1 ? "⚠ " + errors.get(0) : "⚠ " + String.join(" ", errors));
    }

    /**
     * Explains that the user does not have the permission and disables the actions.
     *
     * @param controls the controls to disable
     */
    void showAccessDenied(JComponent... controls) {
        for (JComponent control : controls) {
            control.setEnabled(false);
        }
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText("⚠ " + deniedMessage);
    }

    /**
     * Shows a message of success in green.
     *
     * @param message the message
     */
    void showConfirmation(String message) {
        lblStatus.setForeground(OK_COLOR);
        lblStatus.setText(message);
    }

    /**
     * The text of the message area (for the tests).
     *
     * @return the status message text
     */
    String getStatusMessage() {
        return lblStatus.getText();
    }
}
