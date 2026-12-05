package es.uclm.esi.iso2.client.portal.presentation;

import java.awt.Color;
import java.util.List;
import javax.swing.JLabel;

/** The status line at the bottom of the portal screens: information, confirmation (green) and errors (red). */
final class StatusLine {
    private static final Color OK_COLOR = new Color(0, 128, 0);
    private static final Color ERROR_COLOR = new Color(180, 0, 0);

    private final JLabel label = new JLabel(" ");
    private final Color textColor = label.getForeground();

    JLabel label() {
        return label;
    }

    String text() {
        return label.getText();
    }

    void information(String message) {
        show(textColor, message);
    }

    void confirmation(String message) {
        show(OK_COLOR, message);
    }

    /** Shows every error, together and in red. */
    void errors(List<String> errors) {
        show(ERROR_COLOR, errors.size() == 1 ? "⚠ " + errors.get(0) : "⚠ " + String.join(" ", errors));
    }

    private void show(Color color, String message) {
        label.setForeground(color);
        label.setText(message);
    }
}
