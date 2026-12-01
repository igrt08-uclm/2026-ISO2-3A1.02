package es.uclm.esi.iso2.client.portal.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.portal.contracts.IPatientFeedbackService;
import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import es.uclm.esi.iso2.common.portal.domain.SurveyAspect;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Screen of UC04 (C6, {@code IU_PatientFeedback}): the patient sees all their appointments and sends an incident
 * report or a satisfaction survey about one of them. It only talks to the contract
 * {@link IPatientFeedbackService} of {@code common}, never to the server classes.
 */
public final class IU_PatientFeedback extends JPanel {
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Color OK_COLOR = new Color(0, 128, 0);
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String TITLE = "Incident Reports & Satisfaction Surveys";
    private static final String DENIED_MESSAGE = "Access denied: you do not have permission to use the patient portal.";
    private static final String NO_APPOINTMENTS = "You have no appointments available for feedback.";
    private static final String REFRESH_FAILED = "Feedback submitted, but the appointment list could not be refreshed.";
    private static final String[] RATINGS = { "", "1", "2", "3", "4", "5" };

    private final transient IPatientFeedbackService service;
    private final String requester;
    private final transient Runnable onBack;

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[] { "ID", "Date & Time", "Test Type", "Room", "Status" }, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final transient List<PatientAppointmentView> views = new ArrayList<>();

    private final JTextArea txtDescription = new JTextArea(5, 40);
    private final JTextArea txtComments = new JTextArea(4, 40);
    private final Map<SurveyAspect, JComboBox<String>> ratingCombos = new EnumMap<>(SurveyAspect.class);
    private final JButton btnIncident = new JButton("Submit incident report");
    private final JButton btnSurvey = new JButton("Submit satisfaction survey");
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();
    private boolean denied;

    /**
     * Creates the screen and loads the appointments of the patient.
     *
     * @param patientFeedbackService the contract of C6 to send feedback about the appointments of the patient
     * @param requester the username of the patient
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_PatientFeedback(IPatientFeedbackService patientFeedbackService, String requester, Runnable onBack) {
        this.service = patientFeedbackService;
        this.requester = requester;
        this.onBack = onBack;
        for (SurveyAspect aspect : SurveyAspect.values()) {
            ratingCombos.put(aspect, new JComboBox<>(RATINGS));
        }
        setLayout(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel(TITLE));
        add(header, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateButtons();
            }
        });
        JPanel south = new JPanel(new BorderLayout(4, 4));
        south.add(buildTabs(), BorderLayout.CENTER);
        south.add(buildFooter(), BorderLayout.SOUTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
        updateButtons();
        loadData();
    }

    private JTabbedPane buildTabs() {
        txtDescription.setLineWrap(true);
        txtDescription.setWrapStyleWord(true);
        txtComments.setLineWrap(true);
        txtComments.setWrapStyleWord(true);

        JPanel incident = new JPanel(new BorderLayout(4, 4));
        incident.add(new JLabel("Description"), BorderLayout.NORTH);
        incident.add(new JScrollPane(txtDescription), BorderLayout.CENTER);
        btnIncident.setMnemonic('I');
        btnIncident.addActionListener(event -> {
            PatientAppointmentView view = selectedView();
            if (view != null) {
                onSubmitIncidentReport(view.getAppointment().getAppointmentId(), txtDescription.getText());
            }
        });
        JPanel incidentButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        incidentButtons.add(btnIncident);
        incident.add(incidentButtons, BorderLayout.SOUTH);

        JPanel ratings = new JPanel(new GridLayout(0, 2, 4, 4));
        addRating(ratings, SurveyAspect.CARE_QUALITY, "Care quality (1–5)");
        addRating(ratings, SurveyAspect.WAITING_TIME, "Waiting time (1–5)");
        addRating(ratings, SurveyAspect.COMMUNICATION, "Communication (1–5)");
        addRating(ratings, SurveyAspect.FACILITIES, "Facilities (1–5)");
        JPanel comments = new JPanel(new BorderLayout(4, 4));
        comments.add(new JLabel("Comments (optional)"), BorderLayout.NORTH);
        comments.add(new JScrollPane(txtComments), BorderLayout.CENTER);
        btnSurvey.setMnemonic('S');
        btnSurvey.addActionListener(event -> {
            PatientAppointmentView view = selectedView();
            if (view != null) {
                onSubmitSatisfactionSurvey(view.getAppointment().getAppointmentId(), selectedRatings(),
                        txtComments.getText());
            }
        });
        JPanel surveyButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        surveyButtons.add(btnSurvey);
        JPanel survey = new JPanel(new BorderLayout(4, 4));
        survey.add(ratings, BorderLayout.NORTH);
        survey.add(comments, BorderLayout.CENTER);
        survey.add(surveyButtons, BorderLayout.SOUTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Incident report", incident);
        tabs.addTab("Satisfaction survey", survey);
        return tabs;
    }

    private void addRating(JPanel panel, SurveyAspect aspect, String label) {
        panel.add(new JLabel(label));
        panel.add(ratingCombos.get(aspect));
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

    private Map<SurveyAspect, Integer> selectedRatings() {
        Map<SurveyAspect, Integer> ratings = new EnumMap<>(SurveyAspect.class);
        for (SurveyAspect aspect : SurveyAspect.values()) {
            String choice = (String) ratingCombos.get(aspect).getSelectedItem();
            ratings.put(aspect, choice == null || choice.isEmpty() ? null : Integer.valueOf(choice));
        }
        return ratings;
    }

    /** Reads the appointments of the patient and shows them, or the reason why they cannot be shown. */
    public void loadData() {
        try {
            display(service.getMyAppointments(requester));
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The appointments could not be read: " + exception.getMessage()));
        }
    }

    private void display(List<PatientAppointmentView> appointments) {
        if (appointments == null || appointments.isEmpty()) {
            showNoAppointments();
        } else {
            showAppointments(appointments);
        }
    }

    /**
     * Reloads the list after a submission; returns whether it could be read and displayed.
     *
     * @return {@code true} if the list was read successfully
     */
    private boolean reload() {
        try {
            display(service.getMyAppointments(requester));
            return true;
        } catch (AccessDeniedException | ValidationException | RuntimeException exception) {
            return false;
        }
    }

    private void afterSubmission(String successMessage) {
        if (reload()) {
            showConfirmation(successMessage);
        } else {
            showErrors(List.of(REFRESH_FAILED));
        }
    }

    /**
     * Sends an incident report about an appointment; on success the form is emptied.
     *
     * @param appointmentId the id of the appointment
     * @param description what happened
     */
    public void onSubmitIncidentReport(String appointmentId, String description) {
        try {
            IncidentReport report = service.submitIncidentReport(requester, appointmentId, description);
            txtDescription.setText("");
            afterSubmission("Incident report " + report.getReportId() + " submitted.");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The incident report could not be sent: " + exception.getMessage()));
        }
    }

    /**
     * Sends a satisfaction survey about an appointment; on success the form is emptied.
     *
     * @param appointmentId the id of the appointment
     * @param ratings the rating of every aspect (an empty choice is {@code null})
     * @param comments the optional comments of the patient
     */
    public void onSubmitSatisfactionSurvey(String appointmentId, Map<SurveyAspect, Integer> ratings,
            String comments) {
        try {
            SatisfactionSurvey survey = service.submitSatisfactionSurvey(requester, appointmentId, ratings, comments);
            txtComments.setText("");
            ratingCombos.values().forEach(combo -> combo.setSelectedIndex(0));
            afterSubmission("Satisfaction survey " + survey.getSurveyId() + " submitted. Thank you for your feedback.");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The satisfaction survey could not be sent: " + exception.getMessage()));
        }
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
            Appointment appointment = view.getAppointment();
            model.addRow(new Object[] { appointment.getAppointmentId(), MOMENT.format(appointment.getStart()),
                view.getTestTypeName(), appointment.getRoom(), appointment.getStatus() });
        }
        showInformation(" ");
        updateButtons();
    }

    /** Empties the table and says that the patient has no appointments. */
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
     * Explains that the user does not have the permission, empties the table and disables the submit buttons,
     * keeping <em>Back</em>.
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
        boolean selected = selectedView() != null && !denied;
        btnIncident.setEnabled(selected);
        btnSurvey.setEnabled(selected);
    }

    private PatientAppointmentView selectedView() {
        int row = table.getSelectedRow();
        return row < 0 || row >= views.size() ? null : views.get(row);
    }

    /**
     * The table of appointments (for the tests).
     *
     * @return the table that lists the appointments of the patient
     */
    public JTable getAppointmentsTable() {
        return table;
    }

    /**
     * The text of the message area (for the tests).
     *
     * @return the message currently shown in the status label
     */
    public String getStatusMessage() {
        return lblStatus.getText();
    }

    /**
     * The <em>Submit incident report</em> button (for the tests).
     *
     * @return the button that sends the incident report
     */
    public JButton getIncidentButton() {
        return btnIncident;
    }

    /**
     * The <em>Submit satisfaction survey</em> button (for the tests).
     *
     * @return the button that sends the satisfaction survey
     */
    public JButton getSurveyButton() {
        return btnSurvey;
    }
}
