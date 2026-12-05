package es.uclm.esi.iso2.client.portal.presentation;

import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** Shared appointment table and status messages for the patient portal. */
abstract class AppointmentListScreen extends JPanel {
    static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String DENIED_MESSAGE = "Access denied: you do not have permission to use the patient portal.";

    private final String noAppointmentsMessage;
    private final DefaultTableModel model;
    private final JTable table;
    private final transient List<PatientAppointmentView> views = new ArrayList<>();
    private final transient StatusLine status = new StatusLine();
    private boolean denied;

    AppointmentListScreen(Object[] columns, String noAppointmentsMessage) {
        this.noAppointmentsMessage = noAppointmentsMessage;
        model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            /** Keeps appointment rows read-only. */
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateButtons();
            }
        });
    }

    abstract Object[] appointmentRow(PatientAppointmentView view);

    abstract void updateButtons();

    final JLabel statusLabel() {
        return status.label();
    }

    final boolean isAccessDenied() {
        return denied;
    }

    final PatientAppointmentView selectedView() {
        int row = table.getSelectedRow();
        return row < 0 || row >= views.size() ? null : views.get(row);
    }

    /**
     * Shows the appointments in the table.
     *
     * @param appointments the appointments to show, in the order to display
     */
    public void showAppointments(List<PatientAppointmentView> appointments) {
        denied = false;
        views.clear();
        views.addAll(appointments);
        model.setRowCount(0);
        for (PatientAppointmentView view : views) {
            model.addRow(appointmentRow(view));
        }
        status.information(" ");
        updateButtons();
    }

    /** Empties the table and shows the message for an empty list. */
    public void showNoAppointments() {
        empty(false);
        status.information(noAppointmentsMessage);
        updateButtons();
    }

    /**
     * Shows every error, together and in red.
     *
     * @param errors the messages to show
     */
    public void showErrors(List<String> errors) {
        status.errors(errors);
    }

    /** Reports denied access, clears the table and disables its actions, keeping <em>Back</em> available. */
    public void showAccessDenied() {
        empty(true);
        updateButtons();
        showErrors(List.of(DENIED_MESSAGE));
    }

    /**
     * Shows a success message in green.
     *
     * @param message the message to show
     */
    public void showConfirmation(String message) {
        status.confirmation(message);
    }

    private void empty(boolean accessDenied) {
        denied = accessDenied;
        views.clear();
        model.setRowCount(0);
    }

    /**
     * Returns the table that lists the patient's appointments.
     *
     * @return the appointments table
     */
    public JTable getAppointmentsTable() {
        return table;
    }

    /**
     * Returns the message currently shown in the status label.
     *
     * @return the current status message
     */
    public String getStatusMessage() {
        return status.text();
    }
}
