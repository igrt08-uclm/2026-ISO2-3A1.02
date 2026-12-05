package es.uclm.esi.iso2.client.portal.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.portal.contracts.IPatientFollowUpService;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpNeedView;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Screen where a patient consults the follow-up examinations ordered for them, the scheduling needs still open of
 * each one and the clinical guidelines of its test type (UC05, C6 1.3.0). It keeps the schedule visible when only
 * the guidelines cannot be read.
 */
public final class IU_PatientFollowUps extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DUE_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String TITLE = "My Follow-ups";
    private static final String DENIED_MESSAGE = "Access denied: you do not have permission to use the patient portal.";
    private static final String NO_FOLLOW_UPS = "No follow-ups.";
    private static final String NO_NEEDS = "No open scheduling needs.";
    private static final String NO_GUIDELINES = "No clinical guidelines are available for this test type.";
    private static final String TYPE_UNAVAILABLE = "Test type unavailable.";
    private static final String LOAD_FAILED = "The follow-ups could not be loaded.";
    private static final String GUIDELINES_FAILED = "The clinical guidelines could not be loaded.";
    private static final String BOOKED = "Booked";
    private static final String PENDING = "Pending";

    private final transient IPatientFollowUpService service;
    private final String requester;
    private final transient Runnable onBack;
    private final transient List<PatientFollowUpView> views = new ArrayList<>();

    private final DefaultTableModel followUpsModel = new DefaultTableModel(
            new Object[] { "Test type", "Recurrence interval (months)" }, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final DefaultTableModel needsModel = new DefaultTableModel(new Object[] { "Due date", "Status" }, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable followUpsTable = new JTable(followUpsModel);
    private final JTable needsTable = new JTable(needsModel);
    private final JLabel lblNeeds = new JLabel(" ");
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();
    private final JTextArea txtGuidelines = new JTextArea(6, 30);

    /**
     * Creates the screen and loads the follow-ups of the patient (UC05).
     *
     * @param service the contract of C6 to consult the follow-ups of the patient
     * @param requester the username of the patient
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_PatientFollowUps(IPatientFollowUpService service, String requester, Runnable onBack) {
        this.service = service;
        this.requester = requester;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel(TITLE));
        add(header, BorderLayout.NORTH);
        followUpsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        followUpsTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                onSelectFollowUp(selectedOrderId());
            }
        });
        add(new JScrollPane(followUpsTable), BorderLayout.CENTER);
        JPanel south = new JPanel(new BorderLayout(4, 4));
        south.add(buildDetails(), BorderLayout.CENTER);
        south.add(buildFooter(), BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);
        loadData();
    }

    private JPanel buildDetails() {
        needsTable.setPreferredScrollableViewportSize(new Dimension(300, 120));
        JPanel needs = new JPanel(new BorderLayout(4, 4));
        needs.add(lblNeeds, BorderLayout.NORTH);
        needs.add(new JScrollPane(needsTable), BorderLayout.CENTER);

        txtGuidelines.setEditable(false);
        txtGuidelines.setLineWrap(true);
        txtGuidelines.setWrapStyleWord(true);
        JPanel guidelines = new JPanel(new BorderLayout(4, 4));
        guidelines.add(new JLabel("Clinical guidelines"), BorderLayout.NORTH);
        guidelines.add(new JScrollPane(txtGuidelines), BorderLayout.CENTER);

        JPanel details = new JPanel(new GridLayout(1, 2, 8, 4));
        details.add(needs);
        details.add(guidelines);
        return details;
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

    /** Reads the follow-ups of the patient and shows them, or the reason why they cannot be shown (UC05). */
    public void loadData() {
        clearDetails();
        try {
            List<PatientFollowUpView> followUps = service.getMyFollowUps(requester);
            if (followUps == null || followUps.isEmpty()) {
                showNoFollowUps();
            } else {
                showFollowUps(followUps);
            }
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            clearRows();
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            clearRows();
            showErrors(List.of(LOAD_FAILED));
        }
    }

    /**
     * Shows the open scheduling needs of a follow-up order and the clinical guidelines of its test type (UC05).
     *
     * @param orderId the id of the follow-up order; {@code null} or an id not listed only clears the details
     */
    public void onSelectFollowUp(String orderId) {
        clearDetails();
        PatientFollowUpView view = findView(orderId);
        if (view == null) {
            return;
        }
        showNeeds(view.getOpenNeeds());
        showGuidelines(view.getTestTypeId());
    }

    private PatientFollowUpView findView(String orderId) {
        return views.stream().filter(view -> view.getOrderId().equals(orderId)).findFirst().orElse(null);
    }

    private void showFollowUps(List<PatientFollowUpView> followUps) {
        clearRows();
        views.addAll(followUps);
        for (PatientFollowUpView view : views) {
            followUpsModel.addRow(new Object[] { view.getTestTypeName(), view.getRecurrenceIntervalMonths() });
        }
        showInformation(" ");
    }

    private void showNoFollowUps() {
        clearRows();
        showInformation(NO_FOLLOW_UPS);
    }

    private void showNeeds(List<PatientFollowUpNeedView> needs) {
        if (needs.isEmpty()) {
            lblNeeds.setText(NO_NEEDS);
        }
        for (PatientFollowUpNeedView need : needs) {
            needsModel.addRow(new Object[] { DUE_DATE.format(need.getDueDate()), need.isBooked() ? BOOKED : PENDING });
        }
    }

    private void showGuidelines(String testTypeId) {
        try {
            Optional<String> guidelines = service.getClinicalGuidelines(requester, testTypeId);
            txtGuidelines.setText(guidelines.filter(text -> !text.isBlank()).orElse(NO_GUIDELINES));
            txtGuidelines.setCaretPosition(0);
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            txtGuidelines.setText(TYPE_UNAVAILABLE);
        } catch (RuntimeException exception) {
            txtGuidelines.setText(GUIDELINES_FAILED);
        }
    }

    private void showAccessDenied() {
        clearRows();
        clearDetails();
        showErrors(List.of(DENIED_MESSAGE));
    }

    private void showErrors(List<String> errors) {
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText(errors.size() == 1 ? "⚠ " + errors.get(0) : "⚠ " + String.join(" ", errors));
    }

    private void showInformation(String message) {
        lblStatus.setForeground(textColor);
        lblStatus.setText(message);
    }

    private void clearRows() {
        views.clear();
        followUpsModel.setRowCount(0);
    }

    private void clearDetails() {
        needsModel.setRowCount(0);
        lblNeeds.setText(" ");
        txtGuidelines.setText("");
    }

    private String selectedOrderId() {
        int row = followUpsTable.getSelectedRow();
        return row < 0 || row >= views.size() ? null : views.get(row).getOrderId();
    }

    /**
     * The table of follow-ups, for the tests (UC05).
     *
     * @return the table that lists the follow-up orders of the patient
     */
    public JTable getFollowUpsTable() {
        return followUpsTable;
    }

    /**
     * The table of open scheduling needs, for the tests (UC05).
     *
     * @return the table that lists the open needs of the selected follow-up order
     */
    public JTable getNeedsTable() {
        return needsTable;
    }

    /**
     * The text of the clinical guidelines area, for the tests (UC05).
     *
     * @return the text currently shown in the guidelines area
     */
    public String getGuidelinesText() {
        return txtGuidelines.getText();
    }

    /**
     * The text of the message area, for the tests (UC05).
     *
     * @return the message currently shown in the status label
     */
    public String getStatusMessage() {
        return lblStatus.getText();
    }
}
