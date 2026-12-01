package es.uclm.esi.iso2.client.portal.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.portal.contracts.IPatientAppointmentService;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.RescheduleRequest;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Screen of UC01 (C6, {@code IU_PatientAppointments}): the patient sees the upcoming appointments, confirms one,
 * asks the admissions staff to reschedule one or cancels one. It only talks to the contract
 * {@link IPatientAppointmentService} of {@code common}, never to the server classes.
 */
public final class IU_PatientAppointments extends JPanel {
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Color OK_COLOR = new Color(0, 128, 0);
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String DENIED_MESSAGE = "Access denied: you do not have permission to use the patient portal.";
    private static final String NO_APPOINTMENTS = "You have no upcoming scheduled appointments.";
    private static final String REFRESH_FAILED = "Action completed, but the appointment list could not be refreshed.";
    private static final String DIALOG_TITLE = "Request Reschedule";
    private static final String SUBMIT = "Submit request";
    private static final String CANCEL = "Cancel";

    private final transient IPatientAppointmentService service;
    private final String requester;
    private final transient Predicate<String> confirm;
    private final transient Runnable onBack;

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[] { "ID", "Date & Time", "Test Type", "Room", "Preparation", "Confirmed", "Reschedule" }, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final transient List<PatientAppointmentView> views = new ArrayList<>();

    private final JButton btnConfirm = new JButton("Confirm appointment");
    private final JButton btnReschedule = new JButton("Request reschedule");
    private final JButton btnCancel = new JButton("Cancel appointment");
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();
    private boolean denied;

    /**
     * Creates the screen and loads the upcoming appointments of the patient.
     *
     * @param patientAppointmentService the contract of C6 to manage the appointments of the patient
     * @param requester the username of the patient
     * @param confirm asks the user a question and returns whether they accept (the tests pass a fake)
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_PatientAppointments(IPatientAppointmentService patientAppointmentService, String requester,
            Predicate<String> confirm, Runnable onBack) {
        this.service = patientAppointmentService;
        this.requester = requester;
        this.confirm = confirm;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel("My Appointments"));
        add(header, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateButtons();
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
        updateButtons();
        loadData();
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(4, 4));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        btnConfirm.setMnemonic('O');
        btnConfirm.addActionListener(event -> {
            PatientAppointmentView view = selectedView();
            if (view != null) {
                onConfirmAppointment(view.getAppointment().getAppointmentId());
            }
        });
        btnReschedule.setMnemonic('R');
        btnReschedule.addActionListener(event -> askReschedule());
        btnCancel.setMnemonic('C');
        btnCancel.addActionListener(event -> {
            PatientAppointmentView view = selectedView();
            if (view != null) {
                onCancelAppointment(view.getAppointment().getAppointmentId());
            }
        });
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('K');
        btnBack.addActionListener(event -> onBack.run());
        buttons.add(btnConfirm);
        buttons.add(btnReschedule);
        buttons.add(btnCancel);
        buttons.add(btnBack);
        footer.add(buttons, BorderLayout.NORTH);
        footer.add(lblStatus, BorderLayout.CENTER);
        return footer;
    }

    /** Reads the upcoming appointments of the patient and shows them, or the reason why they cannot be shown. */
    public void loadData() {
        try {
            display(service.getMyUpcomingAppointments(requester));
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The appointments could not be read: " + exception.getMessage()));
        }
    }

    private void display(List<PatientAppointmentView> upcoming) {
        if (upcoming == null || upcoming.isEmpty()) {
            showNoAppointments();
        } else {
            showAppointments(upcoming);
        }
    }

    /**
     * Reloads the list after an action; returns whether it could be read and displayed.
     *
     * @return {@code true} if the list was read successfully
     */
    private boolean reload() {
        try {
            display(service.getMyUpcomingAppointments(requester));
            return true;
        } catch (AccessDeniedException | ValidationException | RuntimeException exception) {
            return false;
        }
    }

    private void afterAction(String successMessage) {
        if (reload()) {
            showConfirmation(successMessage);
        } else {
            showErrors(List.of(REFRESH_FAILED));
        }
    }

    /**
     * Confirms the attendance of the patient to an appointment.
     *
     * @param appointmentId the id of the appointment
     */
    public void onConfirmAppointment(String appointmentId) {
        try {
            service.confirmAppointment(requester, appointmentId);
            afterAction("Appointment " + appointmentId + " confirmed.");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The appointment could not be confirmed: " + exception.getMessage()));
        }
    }

    /**
     * Asks the admissions staff to reschedule an appointment.
     *
     * @param appointmentId the id of the appointment
     * @param preferredDates the dates the patient prefers
     * @param reason why the patient asks for the change
     */
    public void onRequestReschedule(String appointmentId, String preferredDates, String reason) {
        try {
            RescheduleRequest request = service.requestReschedule(requester, appointmentId, preferredDates, reason);
            afterAction("Reschedule request " + request.getRequestId() + " submitted to admissions staff.");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The reschedule request could not be sent: " + exception.getMessage()));
        }
    }

    /**
     * Cancels an appointment after asking the user; if the user declines, nothing is sent.
     *
     * @param appointmentId the id of the appointment
     */
    public void onCancelAppointment(String appointmentId) {
        if (!confirm.test("Cancel appointment " + appointmentId + "? This action cannot be undone.")) {
            return;
        }
        try {
            service.cancelAppointment(requester, appointmentId);
            afterAction("Appointment " + appointmentId + " cancelled.");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The appointment could not be cancelled: " + exception.getMessage()));
        }
    }

    private void askReschedule() {
        PatientAppointmentView view = selectedView();
        if (view == null) {
            return;
        }
        JTextField txtDates = new JTextField(30);
        JTextField txtReason = new JTextField(30);
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.add(new JLabel("Preferred dates"));
        form.add(txtDates);
        form.add(new JLabel("Reason"));
        form.add(txtReason);
        int choice = JOptionPane.showOptionDialog(this, form, DIALOG_TITLE, JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new Object[] { SUBMIT, CANCEL }, SUBMIT);
        if (choice == 0) {
            onRequestReschedule(view.getAppointment().getAppointmentId(), txtDates.getText(), txtReason.getText());
        }
    }

    /**
     * Shows the upcoming appointments in the table.
     *
     * @param appointments the appointments to show, in the order to display
     */
    public void showAppointments(List<PatientAppointmentView> appointments) {
        denied = false;
        views.clear();
        views.addAll(appointments);
        model.setRowCount(0);
        for (PatientAppointmentView view : views) {
            Appointment appointment = view.getAppointment();
            model.addRow(new Object[] { appointment.getAppointmentId(), MOMENT.format(appointment.getStart()),
                view.getTestTypeName(), appointment.getRoom(), view.getPreparation(),
                appointment.isConfirmedByPatient() ? "Yes" : "No",
                view.isPendingRescheduleRequest() ? "Pending" : "—" });
        }
        showInformation(" ");
        updateButtons();
    }

    /** Empties the table and says that the patient has no upcoming appointments. */
    public void showNoAppointments() {
        denied = false;
        views.clear();
        model.setRowCount(0);
        showInformation(NO_APPOINTMENTS);
        updateButtons();
    }

    /**
     * Shows every error, together and in red.
     *
     * @param errors the messages to show
     */
    public void showErrors(List<String> errors) {
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText(errors.size() == 1 ? "⚠ " + errors.get(0) : "⚠ " + String.join(" ", errors));
    }

    /**
     * Explains that the user does not have the permission, empties the table and disables the actions, keeping
     * <em>Back</em>.
     */
    public void showAccessDenied() {
        denied = true;
        views.clear();
        model.setRowCount(0);
        updateButtons();
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText("⚠ " + DENIED_MESSAGE);
    }

    /**
     * Shows a message of success in green.
     *
     * @param message the message
     */
    public void showConfirmation(String message) {
        lblStatus.setForeground(OK_COLOR);
        lblStatus.setText(message);
    }

    private void showInformation(String message) {
        lblStatus.setForeground(textColor);
        lblStatus.setText(message);
    }

    private void updateButtons() {
        PatientAppointmentView view = selectedView();
        boolean selected = view != null && !denied;
        btnConfirm.setEnabled(selected && !view.getAppointment().isConfirmedByPatient());
        btnReschedule.setEnabled(selected);
        btnCancel.setEnabled(selected);
    }

    private PatientAppointmentView selectedView() {
        int row = table.getSelectedRow();
        return row < 0 || row >= views.size() ? null : views.get(row);
    }

    /** The table of appointments (for the tests). */
    public JTable getAppointmentsTable() {
        return table;
    }

    /** The text of the message area (for the tests). */
    public String getStatusMessage() {
        return lblStatus.getText();
    }

    /** The <em>Confirm appointment</em> button (for the tests). */
    public JButton getConfirmButton() {
        return btnConfirm;
    }

    /** The <em>Request reschedule</em> button (for the tests). */
    public JButton getRescheduleButton() {
        return btnReschedule;
    }

    /** The <em>Cancel appointment</em> button (for the tests). */
    public JButton getCancelButton() {
        return btnCancel;
    }
}
