package es.uclm.esi.iso2.client.reports.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.ScheduleEntry;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.reports.contracts.IProcedureExecutionService;
import es.uclm.esi.iso2.common.reports.domain.ExecutionFormView;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Screen of UC10 (C7, {@code IU_RecordExecution}): the physician reads their worklist of a day, selects an
 * appointment, fills the execution form (with the incident, if there was one) and saves it. A saved execution cannot
 * be changed (D61), so the screen asks for confirmation first. Before asking, it checks the data missing in the form
 * (#265); the server checks every domain rule again and the screen shows its errors. It only talks to the contract
 * {@link IProcedureExecutionService} of {@code common}.
 */
public class IU_RecordExecution extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final int APPOINTMENT_COLUMN = 1;
    private static final String DENIED_MESSAGE =
            "Access denied: you do not have permission to record procedure executions.";
    private static final String RELOAD_MESSAGE = "Execution recorded, but the worklist could not be refreshed.";

    private final transient IProcedureExecutionService procedureExecutionService;
    private final String requester;
    private final transient Predicate<String> confirm;
    private final transient Runnable onBack;

    private final JTextField txtDate = new JTextField(10);
    private final JButton btnLoad = new JButton("Load worklist");
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[] { "Time", "Appointment", "Patient", "Test type", "Room" }, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable worklistTable = new JTable(model);

    private final JTextField txtPatient = new JTextField(30);
    private final JTextField txtTestType = new JTextField(30);
    private final JTextArea txtSafetyInfo = new JTextArea(2, 30);
    private final JCheckBox chkPerformed = new JCheckBox("Procedure performed");
    private final JCheckBox chkSafety = new JCheckBox("Safety checks completed");
    private final JCheckBox chkConsent = new JCheckBox("Patient consent confirmed");
    private final JTextField txtSubstance = new JTextField(30);
    private final JTextField txtDose = new JTextField(30);
    private final JCheckBox chkIncident = new JCheckBox("Incident");
    private final JTextArea txtIncident = new JTextArea(3, 30);
    private final JButton btnSave = new JButton("Save execution");
    private final JTextArea txtStatus = new JTextArea(3, 40);
    private final Color textColor = txtStatus.getForeground();

    /** The day of the worklist that is on the screen, to read it again after saving. */
    private LocalDate loadedDate;
    /** The form that is open, or {@code null} if no appointment is selected. */
    private transient ExecutionFormView currentForm;
    private boolean denied;

    /**
     * Creates the screen, with today as the date and nothing read yet.
     *
     * @param procedureExecutionService the contract of UC10
     * @param requester the username of the physician
     * @param confirm asks the user a question and returns {@code true} if they accept it
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_RecordExecution(IProcedureExecutionService procedureExecutionService, String requester,
            Predicate<String> confirm, Runnable onBack) {
        this.procedureExecutionService = procedureExecutionService;
        this.requester = requester;
        this.confirm = confirm;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel("Procedure Execution"));
        add(header, BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(4, 4));
        body.add(buildWorklist(), BorderLayout.CENTER);
        body.add(buildForm(), BorderLayout.SOUTH);
        add(body, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
        txtDate.setText(DAY.format(LocalDate.now()));
        clearForm();
    }

    private JPanel buildWorklist() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        JLabel lblDate = new JLabel("Date");
        lblDate.setDisplayedMnemonic('D');
        lblDate.setLabelFor(txtDate);
        top.add(lblDate);
        top.add(txtDate);
        btnLoad.setMnemonic('L');
        btnLoad.addActionListener(event -> onLoadPressed());
        top.add(btnLoad);
        panel.add(top, BorderLayout.NORTH);

        worklistTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        worklistTable.getSelectionModel().addListSelectionListener(event -> {
            int row = worklistTable.getSelectedRow();
            if (!event.getValueIsAdjusting() && row >= 0) {
                onSelectProcedure((String) model.getValueAt(row, APPOINTMENT_COLUMN));
            }
        });
        JScrollPane scroll = new JScrollPane(worklistTable);
        scroll.setPreferredSize(new Dimension(620, 130));
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        txtPatient.setEditable(false);
        txtTestType.setEditable(false);
        txtSafetyInfo.setEditable(false);
        txtSafetyInfo.setLineWrap(true);
        txtSafetyInfo.setWrapStyleWord(true);
        txtIncident.setLineWrap(true);
        txtIncident.setWrapStyleWord(true);
        chkPerformed.setMnemonic('P');
        chkSafety.setMnemonic('S');
        chkConsent.setMnemonic('C');
        chkIncident.setMnemonic('I');
        chkIncident.addItemListener(event -> txtIncident.setEnabled(chkIncident.isSelected()));

        addField(form, 0, "Patient", txtPatient, txtPatient);
        addField(form, 1, "Test type", txtTestType, txtTestType);
        addField(form, 2, "Safety information", new JScrollPane(txtSafetyInfo), txtSafetyInfo);
        addCheckBox(form, 3, chkPerformed);
        addCheckBox(form, 4, chkSafety);
        addCheckBox(form, 5, chkConsent);
        addField(form, 6, "Contrast substance", txtSubstance, txtSubstance).setDisplayedMnemonic('U');
        addField(form, 7, "Contrast dose", txtDose, txtDose).setDisplayedMnemonic('O');
        addCheckBox(form, 8, chkIncident);
        addField(form, 9, "Incident description", new JScrollPane(txtIncident), txtIncident)
                .setDisplayedMnemonic('E');
        return form;
    }

    private static JLabel addField(JPanel form, int row, String text, Component component, Component target) {
        JLabel label = new JLabel(text);
        label.setLabelFor(target);
        form.add(label, constraints(0, row));
        form.add(component, constraints(1, row));
        return label;
    }

    private static void addCheckBox(JPanel form, int row, JCheckBox checkBox) {
        form.add(checkBox, constraints(1, row));
    }

    private static GridBagConstraints constraints(int column, int row) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = row;
        constraints.anchor = GridBagConstraints.LINE_START;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(2, 4, 2, 4);
        return constraints;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(4, 4));
        txtStatus.setEditable(false);
        txtStatus.setOpaque(false);
        txtStatus.setLineWrap(true);
        txtStatus.setWrapStyleWord(true);
        footer.add(txtStatus, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        btnSave.setMnemonic('A');
        btnSave.addActionListener(event -> onSaveExecution());
        buttons.add(btnSave);
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('K');
        btnBack.addActionListener(event -> onBack.run());
        buttons.add(btnBack);
        footer.add(buttons, BorderLayout.SOUTH);
        return footer;
    }

    private void onLoadPressed() {
        LocalDate date;
        try {
            date = LocalDate.parse(txtDate.getText().trim(), DAY);
        } catch (DateTimeParseException invalid) {
            clearList();
            showErrors(List.of("The date must be written as dd/MM/yyyy"));
            return;
        }
        loadWorklist(date);
    }

    /**
     * Reads the worklist of the physician for a day and shows it, with that day in the field <em>Date</em>. The
     * previous list and form are emptied first.
     *
     * @param date the day of the worklist
     */
    public void loadWorklist(LocalDate date) {
        txtDate.setText(DAY.format(date));
        clearList();
        showInformation("");
        try {
            List<ScheduleEntry> entries = procedureExecutionService.getMyWorklist(requester, date);
            loadedDate = date;
            if (entries.isEmpty()) {
                showEmptyWorklist();
            } else {
                showWorklist(entries);
            }
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The worklist could not be read: " + exception.getMessage()));
        }
    }

    /**
     * Opens the execution form of an appointment of the worklist. If it cannot be opened, the form stays empty.
     *
     * @param appointmentId the selected appointment
     */
    public void onSelectProcedure(String appointmentId) {
        clearForm();
        showInformation("");
        try {
            showExecutionForm(procedureExecutionService.startExecution(requester, appointmentId));
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The form could not be opened: " + exception.getMessage()));
        }
    }

    /**
     * Checks what can be known from the open form, asks for confirmation and records the execution written in it. If
     * something is missing, it shows the errors without asking. After a success the form is emptied and the worklist is
     * read again; after an error the form keeps what was written.
     */
    public void onSaveExecution() {
        if (currentForm == null) {
            return;
        }
        String appointmentId = currentForm.getAppointment().getAppointmentId();
        ProcedureExecution execution = readForm(appointmentId);
        List<String> formErrors = findFormErrors(execution, currentForm.getTestType());
        if (!formErrors.isEmpty()) {
            showErrors(formErrors);
            return;
        }
        if (!confirm.test("Record the execution of appointment " + appointmentId
                + "? It cannot be changed afterwards.")) {
            return;
        }
        try {
            ProcedureExecution saved = procedureExecutionService.recordExecution(requester, execution);
            String message = "Execution " + saved.getExecutionId() + " recorded for appointment " + appointmentId
                    + ".";
            if (saved.isIncident()) {
                message += " The incident has been registered.";
            }
            showConfirmation(message);
            clearList();
            reloadWorklist();
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The execution could not be recorded: " + exception.getMessage()));
        }
    }

    /** The data of the form; the server sets the identifiers, the physician and the time. */
    private ProcedureExecution readForm(String appointmentId) {
        return new ProcedureExecution("", appointmentId, "", "", "", null, chkPerformed.isSelected(),
                chkSafety.isSelected(), chkConsent.isEnabled() && chkConsent.isSelected(), enabledText(txtSubstance),
                enabledText(txtDose), chkIncident.isSelected(),
                txtIncident.isEnabled() ? txtIncident.getText().trim() : "");
    }

    private static String enabledText(JTextField field) {
        return field.isEnabled() ? field.getText().trim() : "";
    }

    /** The missing data that the screen can see before asking, with the texts of the server, which checks them again. */
    private static List<String> findFormErrors(ProcedureExecution execution, TestType testType) {
        List<String> errors = new ArrayList<>();
        if (execution.isPerformed()) {
            if (!testType.getSafetyInfo().isBlank() && !execution.isSafetyChecked()) {
                errors.add("The safety checks must be confirmed");
            }
            if (testType.isRequiresConsent() && !execution.isConsentChecked()) {
                errors.add("The patient's consent must be confirmed");
            }
            if (testType.isRequiresContrast()) {
                if (execution.getContrastSubstance().isBlank()) {
                    errors.add("The contrast substance is required");
                }
                if (execution.getContrastDose().isBlank()) {
                    errors.add("The contrast dose is required");
                }
            }
        } else if (!execution.isIncident()) {
            errors.add("A procedure that was not performed needs an incident with the reason");
        }
        if (execution.isIncident() && execution.getIncidentDescription().isBlank()) {
            errors.add("The incident description is required");
        }
        return errors;
    }

    /** Reads the same day again and writes it in Date; the confirmation is only replaced if this fails. */
    private void reloadWorklist() {
        txtDate.setText(DAY.format(loadedDate));
        try {
            List<ScheduleEntry> entries = procedureExecutionService.getMyWorklist(requester, loadedDate);
            showWorklist(entries);
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException | RuntimeException exception) {
            showErrors(List.of(RELOAD_MESSAGE));
        }
    }

    /**
     * Shows the appointments of the worklist in the table.
     *
     * @param entries the appointments, in the order of the service
     */
    public void showWorklist(List<ScheduleEntry> entries) {
        model.setRowCount(0);
        for (ScheduleEntry entry : entries) {
            Appointment appointment = entry.getAppointment();
            model.addRow(new Object[] { TIME.format(appointment.getStart()), appointment.getAppointmentId(),
                entry.getPatientName(), entry.getTestTypeName(), appointment.getRoom() });
        }
    }

    /** Empties the table and says that there is nothing pending that day. */
    public void showEmptyWorklist() {
        model.setRowCount(0);
        showInformation("You have no pending procedures for this day.");
    }

    /**
     * Fills and enables the form of an appointment. Consent and contrast are only enabled if the test type needs them.
     *
     * @param form the appointment, its patient and its test type
     */
    public void showExecutionForm(ExecutionFormView form) {
        clearForm();
        currentForm = form;
        TestType testType = form.getTestType();
        txtPatient.setText(form.getPatient().getFullName());
        txtTestType.setText(testType.getName());
        txtSafetyInfo.setText(testType.getSafetyInfo());
        chkPerformed.setSelected(true);
        chkPerformed.setEnabled(true);
        chkSafety.setEnabled(true);
        chkConsent.setEnabled(testType.isRequiresConsent());
        txtSubstance.setEnabled(testType.isRequiresContrast());
        txtDose.setEnabled(testType.isRequiresContrast());
        chkIncident.setEnabled(true);
        btnSave.setEnabled(true);
    }

    /**
     * Shows every error, together and in red.
     *
     * @param errors the messages to show
     */
    public void showErrors(List<String> errors) {
        txtStatus.setForeground(ERROR_COLOR);
        txtStatus.setText("⚠ " + String.join("; ", errors));
    }

    /** Empties the screen, explains that the user does not have the permission and disables everything but Back. */
    public void showAccessDenied() {
        denied = true;
        clearList();
        txtDate.setEnabled(false);
        btnLoad.setEnabled(false);
        worklistTable.setEnabled(false);
        txtStatus.setForeground(ERROR_COLOR);
        txtStatus.setText("⚠ " + DENIED_MESSAGE);
    }

    /**
     * Shows the message of a successful operation.
     *
     * @param message the message
     */
    public void showConfirmation(String message) {
        showInformation(message);
    }

    private void showInformation(String message) {
        if (!denied) {
            txtStatus.setForeground(textColor);
            txtStatus.setText(message);
        }
    }

    private void clearList() {
        model.setRowCount(0);
        clearForm();
    }

    private void clearForm() {
        currentForm = null;
        txtPatient.setText("");
        txtTestType.setText("");
        txtSafetyInfo.setText("");
        txtSubstance.setText("");
        txtDose.setText("");
        txtIncident.setText("");
        for (JCheckBox checkBox : List.of(chkPerformed, chkSafety, chkConsent, chkIncident)) {
            checkBox.setSelected(false);
            checkBox.setEnabled(false);
        }
        txtSubstance.setEnabled(false);
        txtDose.setEnabled(false);
        txtIncident.setEnabled(false);
        btnSave.setEnabled(false);
    }

    /** The table of the worklist (for the tests). */
    public JTable getWorklistTable() {
        return worklistTable;
    }

    /** The text of the message area (for the tests). */
    public String getStatusMessage() {
        return txtStatus.getText();
    }
}
