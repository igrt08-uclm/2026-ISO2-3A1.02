package es.uclm.esi.iso2.client.portal.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.portal.contracts.IPatientProcedureHistoryService;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureDetail;
import es.uclm.esi.iso2.common.portal.domain.PatientReportAddendum;
import es.uclm.esi.iso2.common.portal.domain.PatientProcedureSummary;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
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
 * Screen of the patient portal where the patient consults the history of their completed diagnostic procedures (UC03,
 * C6 1.4.0). It is read-only: the list shows the date, the test type, the physician and whether the report is
 * available. The list is loaded when the screen opens.
 */
public final class IU_PatientProcedureHistory extends JPanel {
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String TITLE = "My Procedure History";
    private static final String DENIED_MESSAGE = "Access denied: you do not have permission to use the patient portal.";
    private static final String NO_PROCEDURES = "No completed procedures.";
    private static final String AVAILABLE = "Available";
    private static final String NOT_AVAILABLE = "Not yet available";
    private static final String[] COLUMNS = { "Date", "Test type", "Physician", "Report" };
    private static final String REPORT_NOT_AVAILABLE = "The report is not available yet.";
    private static final String IMAGES_UNAVAILABLE = "Images are currently unavailable.";

    private final transient IPatientProcedureHistoryService service;
    private final String requester;
    private final transient Runnable onBack;

    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final transient List<PatientProcedureSummary> entries = new ArrayList<>();
    private final JLabel lblStatus = new JLabel(" ");
    private final JTextArea txtDetail = new JTextArea(8, 40);

    /**
     * Creates the screen and loads the procedure history of the patient.
     *
     * @param procedureHistoryService the contract of C6 to read the completed procedures of the patient
     * @param requester the username of the patient
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_PatientProcedureHistory(IPatientProcedureHistoryService procedureHistoryService, String requester,
            Runnable onBack) {
        this.service = procedureHistoryService;
        this.requester = requester;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel(TITLE));
        add(header, BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                openSelected();
            }
        });
        txtDetail.setEditable(false);
        txtDetail.setLineWrap(true);
        txtDetail.setWrapStyleWord(true);
        JPanel south = new JPanel(new BorderLayout(4, 4));
        south.add(new JScrollPane(txtDetail), BorderLayout.CENTER);
        south.add(buildFooter(), BorderLayout.SOUTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
        loadData();
    }

    /** Opens the report of the selected row, or clears the detail if no row is selected. */
    private void openSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= entries.size()) {
            clearDetail();
            return;
        }
        try {
            Optional<PatientProcedureDetail> detail = service.openProcedure(requester,
                    entries.get(row).getExecutionId());
            if (detail.isPresent()) {
                showDetail(detail.get());
            } else {
                clearDetail();
                lblStatus.setForeground(getForeground());
                lblStatus.setText(REPORT_NOT_AVAILABLE);
            }
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            clearDetail();
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            clearDetail();
            showErrors(List.of("The report could not be read: " + exception.getMessage()));
        }
    }

    private void showDetail(PatientProcedureDetail detail) {
        StringBuilder text = new StringBuilder();
        text.append("Findings: ").append(detail.getFindings()).append('\n');
        text.append("Impression: ").append(detail.getImpression()).append('\n');
        for (PatientReportAddendum addendum : detail.getAddenda()) {
            text.append("Addendum: ").append(addendum.getText()).append(" (").append(addendum.getAuthor()).append(", ")
                    .append(MOMENT.format(addendum.getCreatedAt())).append(")\n");
        }
        for (String reference : detail.getImageReferences()) {
            text.append("Image: ").append(reference).append('\n');
        }
        txtDetail.setText(text.toString());
        txtDetail.setCaretPosition(0);
        lblStatus.setForeground(getForeground());
        lblStatus.setText(detail.isImagesUnavailable() ? IMAGES_UNAVAILABLE : " ");
    }

    /** Empties the detail, for example when the selection changes or a read fails. */
    private void clearDetail() {
        txtDetail.setText("");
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

    /** Reads the procedure history of the patient and shows it, or the reason why it cannot be shown. */
    public void loadData() {
        try {
            List<PatientProcedureSummary> history = service.getCompletedProcedureHistory(requester);
            if (history == null || history.isEmpty()) {
                showNoProcedures();
            } else {
                showEntries(history);
            }
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The procedure history could not be read: " + exception.getMessage()));
        }
    }

    /**
     * Shows the rows of the history, in the order given (newest first from C6).
     *
     * @param history the rows of the history
     */
    public void showEntries(List<PatientProcedureSummary> history) {
        clearDetail();
        entries.clear();
        entries.addAll(history);
        model.setRowCount(0);
        for (PatientProcedureSummary entry : history) {
            model.addRow(new Object[] {
                entry.getExecutedAt().format(MOMENT),
                entry.getTestTypeName(),
                entry.getPhysician(),
                entry.isReportAvailable() ? AVAILABLE : NOT_AVAILABLE
            });
        }
        lblStatus.setForeground(getForeground());
        lblStatus.setText(" ");
    }

    /** Shows that the patient has no completed procedures, with an empty table. */
    public void showNoProcedures() {
        clearDetail();
        entries.clear();
        model.setRowCount(0);
        lblStatus.setForeground(getForeground());
        lblStatus.setText(NO_PROCEDURES);
    }

    /** Explains that the user does not have the permission, empties the table and keeps <em>Back</em>. */
    public void showAccessDenied() {
        clearDetail();
        entries.clear();
        model.setRowCount(0);
        showErrors(List.of(DENIED_MESSAGE));
    }

    /**
     * Shows the reasons why the history cannot be read, in red.
     *
     * @param errors the messages to show
     */
    public void showErrors(List<String> errors) {
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText(errors.size() == 1 ? "⚠ " + errors.get(0) : "⚠ " + String.join(" ", errors));
    }

    /**
     * Returns the table of the history, for tests.
     *
     * @return the table with the rows of the history
     */
    public JTable getHistoryTable() {
        return table;
    }

    /**
     * Returns the text of the status line, for tests.
     *
     * @return the message currently shown
     */
    public String getStatusMessage() {
        return lblStatus.getText();
    }
}
