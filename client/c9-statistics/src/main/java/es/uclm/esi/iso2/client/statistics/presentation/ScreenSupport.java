package es.uclm.esi.iso2.client.statistics.presentation;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/** Parts that the three C9 screens share: the period fields (From, To) and the footer with Back. */
final class ScreenSupport {
    static final String BAD_DATES = "Enter valid dates in dd/MM/yyyy format.";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ScreenSupport() {
    }

    /** A period read from the screen. */
    record Period(LocalDate from, LocalDate to) {
    }

    /** Sets the fields to the last 30 days, up to today. */
    static void setLastThirtyDays(JTextField from, JTextField to) {
        LocalDate today = LocalDate.now();
        from.setText(today.minusDays(30).format(DATE));
        to.setText(today.format(DATE));
    }

    /** Returns the period typed in the fields, or {@code null} if a date is not in dd/MM/yyyy format. */
    static Period read(JTextField from, JTextField to) {
        try {
            return new Period(LocalDate.parse(from.getText().trim(), DATE), LocalDate.parse(to.getText().trim(), DATE));
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    /** Builds the footer: the Back button (Alt+K) over the status line. */
    static JPanel footer(Runnable onBack, JLabel status) {
        JPanel footer = new JPanel(new BorderLayout(4, 4));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('K');
        btnBack.addActionListener(event -> onBack.run());
        buttons.add(btnBack);
        footer.add(buttons, BorderLayout.NORTH);
        footer.add(status, BorderLayout.CENTER);
        return footer;
    }

    /** Creates a table model whose cells cannot be edited. */
    static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }
}
