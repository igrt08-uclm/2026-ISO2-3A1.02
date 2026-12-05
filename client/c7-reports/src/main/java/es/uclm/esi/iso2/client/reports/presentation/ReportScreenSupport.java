package es.uclm.esi.iso2.client.reports.presentation;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/**
 * Shared Swing layout helpers for the C7 presentation screens ({@link IU_DiagnosticReports} and
 * {@link IU_RecordExecution}).
 */
final class ReportScreenSupport {
    private ReportScreenSupport() {
    }

    /**
     * Builds the grid bag constraints for a cell of a two-column form.
     *
     * @param column the grid column index
     * @param row the grid row index
     * @return the configured constraints
     */
    static GridBagConstraints constraints(int column, int row) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = row;
        constraints.anchor = GridBagConstraints.LINE_START;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(2, 4, 2, 4);
        return constraints;
    }

    /**
     * Adds a label and its associated component to a row of a grid bag form.
     *
     * @param form the form panel
     * @param row the grid row index
     * @param text the label text
     * @param component the component to add in the value column
     * @param target the component linked to the label for focus and mnemonics
     * @return the created label
     */
    static JLabel addField(JPanel form, int row, String text, Component component, Component target) {
        JLabel label = new JLabel(text);
        label.setLabelFor(target);
        form.add(label, constraints(0, row));
        form.add(component, constraints(1, row));
        return label;
    }

    /**
     * Builds the screen footer with the status area in the centre and the action buttons followed by <em>Back</em>
     * (mnemonic {@code K}) at the bottom right.
     *
     * @param status the status text area to configure and show in the centre
     * @param onBack what to run when the user presses <em>Back</em>
     * @param buttons the action buttons to place before <em>Back</em>, in order
     * @return the footer panel
     */
    static JPanel buildFooter(JTextArea status, Runnable onBack, JButton... buttons) {
        JPanel footer = new JPanel(new BorderLayout(4, 4));
        status.setEditable(false);
        status.setOpaque(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        footer.add(status, BorderLayout.CENTER);
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        for (JButton button : buttons) {
            buttonRow.add(button);
        }
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('K');
        btnBack.addActionListener(event -> onBack.run());
        buttonRow.add(btnBack);
        footer.add(buttonRow, BorderLayout.SOUTH);
        return footer;
    }
}
