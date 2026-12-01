package es.uclm.esi.iso2.client.reports.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.reports.contracts.IDiagnosticReportService;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ReportWorkspaceView;
import es.uclm.esi.iso2.common.reports.domain.ReportableExecutionView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Screen of UC09 (C7, {@code IU_DiagnosticReports}): the physician writes the diagnostic report of a procedure they
 * performed, links images of its study and adds addenda once it is validated; in the second tab they review and
 * validate the drafts of other physicians. The domain rules are checked by the server: the screen only shows its
 * errors. It only talks to the contract {@link IDiagnosticReportService} of {@code common}.
 */
public final class IU_DiagnosticReports extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final int EXECUTION_COLUMN = 1;
    private static final String DENIED_MESSAGE =
            "Access denied: you do not have permission to write diagnostic reports.";
    private static final String RELOAD_MESSAGE = "Action completed, but the lists could not be refreshed.";
    private static final String STUDY_MESSAGE = "The images of this study could not be loaded from RIS/PACS.";

    private final transient IDiagnosticReportService diagnosticReportService;
    private final String requester;
    private final transient Predicate<String> confirm;
    private final transient Runnable onBack;

    private final DefaultTableModel executionsModel =
            readOnlyModel("Date", "Execution", "Patient", "Test type", "Report");
    private final DefaultTableModel reportsModel =
            readOnlyModel("Report", "Patient", "Test type", "Author", "Created");
    private final JTable executionsTable = new JTable(executionsModel);
    private final JTable reportsTable = new JTable(reportsModel);
    private final JLabel lblNoExecutions = new JLabel(" ");
    private final JLabel lblNoReports = new JLabel(" ");
    /** The execution of each row of the table of reports to validate. */
    private final List<String> reportExecutionIds = new ArrayList<>();

    private final JPanel imagesPanel = new JPanel();
    private final List<JCheckBox> imageBoxes = new ArrayList<>();
    private final JTextArea txtFindings = new JTextArea(3, 40);
    private final JTextArea txtImpression = new JTextArea(2, 40);
    private final DefaultListModel<String> addendaModel = new DefaultListModel<>();
    private final JList<String> addendaList = new JList<>(addendaModel);
    private final JTextArea txtAddendum = new JTextArea(2, 40);
    private final JButton btnSave = new JButton("Save draft");
    private final JButton btnValidate = new JButton("Validate report");
    private final JButton btnAddendum = new JButton("Add addendum");
    private final JTextArea txtStatus = new JTextArea(2, 40);
    private final Color textColor = txtStatus.getForeground();

    /** The report that is open, or {@code null} if there is none. */
    private transient ReportWorkspaceView currentWorkspace;
    private boolean denied;

    /**
     * Creates the screen and reads both lists.
     *
     * @param diagnosticReportService the contract of UC09
     * @param requester the username of the physician
     * @param confirm asks the user a question and returns {@code true} if they accept it
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_DiagnosticReports(IDiagnosticReportService diagnosticReportService, String requester,
            Predicate<String> confirm, Runnable onBack) {
        this.diagnosticReportService = diagnosticReportService;
        this.requester = requester;
        this.confirm = confirm;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel("Diagnostic Reports"));
        add(header, BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(4, 4));
        body.add(buildLists(), BorderLayout.CENTER);
        body.add(buildWorkspace(), BorderLayout.SOUTH);
        add(body, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
        clearWorkspace();
        loadData();
    }

    private static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JTabbedPane buildLists() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("My procedures", buildList(executionsTable, lblNoExecutions));
        tabs.addTab("Reports to validate", buildList(reportsTable, lblNoReports));
        tabs.setMnemonicAt(0, 'M');
        tabs.setMnemonicAt(1, 'R');
        executionsTable.getSelectionModel().addListSelectionListener(event -> {
            int row = executionsTable.getSelectedRow();
            if (!event.getValueIsAdjusting() && row >= 0) {
                reportsTable.clearSelection();
                onOpenReport((String) executionsModel.getValueAt(row, EXECUTION_COLUMN));
            }
        });
        reportsTable.getSelectionModel().addListSelectionListener(event -> {
            int row = reportsTable.getSelectedRow();
            if (!event.getValueIsAdjusting() && row >= 0) {
                executionsTable.clearSelection();
                onOpenReport(reportExecutionIds.get(row));
            }
        });
        return tabs;
    }

    private static JPanel buildList(JTable table, JLabel emptyLabel) {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(620, 90));
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(emptyLabel, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildWorkspace() {
        JPanel workspace = new JPanel(new GridBagLayout());
        imagesPanel.setLayout(new BoxLayout(imagesPanel, BoxLayout.Y_AXIS));
        for (JTextArea area : List.of(txtFindings, txtImpression, txtAddendum)) {
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
        }
        JScrollPane images = new JScrollPane(imagesPanel);
        images.setPreferredSize(new Dimension(450, 75));
        JScrollPane addenda = new JScrollPane(addendaList);
        addenda.setPreferredSize(new Dimension(450, 50));

        addField(workspace, 0, "Study images", images, imagesPanel).setDisplayedMnemonic('U');
        addField(workspace, 1, "Findings", new JScrollPane(txtFindings), txtFindings).setDisplayedMnemonic('F');
        addField(workspace, 2, "Impression", new JScrollPane(txtImpression), txtImpression)
                .setDisplayedMnemonic('I');
        addField(workspace, 3, "Addenda", addenda, addendaList).setDisplayedMnemonic('D');
        addField(workspace, 4, "New addendum", new JScrollPane(txtAddendum), txtAddendum).setDisplayedMnemonic('N');
        return workspace;
    }

    private static JLabel addField(JPanel form, int row, String text, Component component, Component target) {
        JLabel label = new JLabel(text);
        label.setLabelFor(target);
        form.add(label, constraints(0, row));
        form.add(component, constraints(1, row));
        return label;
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
        btnSave.setMnemonic('S');
        btnSave.addActionListener(event -> onSavePressed());
        buttons.add(btnSave);
        btnValidate.setMnemonic('V');
        btnValidate.addActionListener(event -> onValidateReport(currentWorkspace.getReport().getReportId()));
        buttons.add(btnValidate);
        btnAddendum.setMnemonic('A');
        btnAddendum.addActionListener(
                event -> onAddAddendum(currentWorkspace.getReport().getReportId(), txtAddendum.getText()));
        buttons.add(btnAddendum);
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('K');
        btnBack.addActionListener(event -> onBack.run());
        buttons.add(btnBack);
        footer.add(buttons, BorderLayout.SOUTH);
        return footer;
    }

    private void onSavePressed() {
        List<String> references = new ArrayList<>();
        for (JCheckBox box : imageBoxes) {
            if (box.isSelected()) {
                references.add(box.getText());
            }
        }
        onSaveDraft(currentWorkspace.getExecution().getExecutionId(), txtFindings.getText(), txtImpression.getText(),
                references);
    }

    /** Reads both lists: the procedures of the physician and the reports they can validate. */
    public void loadData() {
        showInformation("");
        try {
            readLists();
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (RuntimeException exception) {
            clearLists();
            showErrors(List.of("The reports could not be read: " + exception.getMessage()));
        }
    }

    private void readLists() throws AccessDeniedException {
        showExecutions(diagnosticReportService.getMyReportableExecutions(requester));
        showReportsToValidate(diagnosticReportService.getReportsToValidate(requester));
    }

    /**
     * Opens the report of a procedure. If it cannot be opened, the workspace stays empty.
     *
     * @param executionId the selected procedure execution
     */
    public void onOpenReport(String executionId) {
        clearWorkspace();
        showInformation("");
        try {
            showWorkspace(diagnosticReportService.openReport(requester, executionId));
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The report could not be opened: " + exception.getMessage()));
        }
    }

    /**
     * Saves the draft of the report, without surrounding spaces. After a success the lists and the report are read
     * again; after an error the screen keeps what was written.
     *
     * @param executionId the procedure execution of the report
     * @param findings the findings
     * @param impression the impression
     * @param imageReferences the linked images of the study
     */
    public void onSaveDraft(String executionId, String findings, String impression, List<String> imageReferences) {
        try {
            DiagnosticReport saved = diagnosticReportService.saveDraft(requester, executionId, findings.trim(),
                    impression.trim(), imageReferences);
            reload(executionId, "Report " + saved.getReportId() + " saved as draft.");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The report could not be saved: " + exception.getMessage()));
        }
    }

    /**
     * Asks for confirmation and validates a report. After a success the report is closed and the lists are read again.
     *
     * @param reportId the report to validate
     */
    public void onValidateReport(String reportId) {
        if (!confirm.test("Validate report " + reportId + "? A validated report cannot be edited.")) {
            return;
        }
        try {
            diagnosticReportService.validateReport(requester, reportId);
            reload(null, "Report " + reportId + " validated.");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The report could not be validated: " + exception.getMessage()));
        }
    }

    /**
     * Adds an addendum, without surrounding spaces, to a validated report. After a success the lists and the report are
     * read again; after an error the screen keeps what was written.
     *
     * @param reportId the validated report
     * @param text the text of the addendum
     */
    public void onAddAddendum(String reportId, String text) {
        String executionId = currentWorkspace == null ? null : currentWorkspace.getExecution().getExecutionId();
        try {
            Addendum addendum = diagnosticReportService.addAddendum(requester, reportId, text.trim());
            reload(executionId, "Addendum " + addendum.getAddendumId() + " added to report " + reportId + ".");
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            showErrors(List.of("The addendum could not be added: " + exception.getMessage()));
        }
    }

    /**
     * Reads the lists again after an action and opens the report again, if there is one to keep open. Then it shows the
     * success message, or says that the screen could not be refreshed.
     */
    private void reload(String executionId, String message) {
        clearLists();
        clearWorkspace();
        try {
            readLists();
            if (executionId != null) {
                showWorkspace(diagnosticReportService.openReport(requester, executionId));
            }
            showConfirmation(message);
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException | RuntimeException exception) {
            showErrors(List.of(RELOAD_MESSAGE));
        }
    }

    /**
     * Shows the performed procedures of the physician and the state of their reports.
     *
     * @param executions the procedures, in the order of the service
     */
    public void showExecutions(List<ReportableExecutionView> executions) {
        executionsModel.setRowCount(0);
        for (ReportableExecutionView view : executions) {
            executionsModel.addRow(new Object[] { DATE_TIME.format(view.getExecution().getExecutedAt()),
                view.getExecution().getExecutionId(), view.getPatientName(), view.getTestTypeName(),
                reportState(view.getReport()) });
        }
        lblNoExecutions.setText(executions.isEmpty() ? "You have no performed procedures to report." : " ");
    }

    private static String reportState(DiagnosticReport report) {
        if (report == null) {
            return "—";
        }
        return report.getStatus() == ReportStatus.DRAFT ? "Draft" : "Validated";
    }

    /**
     * Shows the drafts of other physicians.
     *
     * @param reports the reports, in the order of the service
     */
    public void showReportsToValidate(List<ReportableExecutionView> reports) {
        reportsModel.setRowCount(0);
        reportExecutionIds.clear();
        for (ReportableExecutionView view : reports) {
            DiagnosticReport report = view.getReport();
            reportExecutionIds.add(view.getExecution().getExecutionId());
            reportsModel.addRow(new Object[] { report.getReportId(), view.getPatientName(), view.getTestTypeName(),
                report.getAuthor(), DATE_TIME.format(report.getCreatedAt()) });
        }
        lblNoReports.setText(reports.isEmpty() ? "There are no reports waiting for validation." : " ");
    }

    /**
     * Shows a report with the images of its study and its addenda. The physician of the procedure can edit the draft
     * or, once it is validated, add an addendum; any other physician can only read the draft and validate it.
     *
     * @param workspace the execution, its study, its report and the addenda
     */
    public void showWorkspace(ReportWorkspaceView workspace) {
        clearWorkspace();
        if (denied) {
            return;
        }
        currentWorkspace = workspace;
        DiagnosticReport report = workspace.getReport();
        boolean author = requester.equals(workspace.getExecution().getPhysician());
        boolean validated = report != null && report.getStatus() == ReportStatus.VALIDATED;
        boolean canEdit = author && !validated;

        showImages(workspace.getStudy(), report, canEdit);
        if (report != null) {
            txtFindings.setText(report.getFindings());
            txtImpression.setText(report.getImpression());
        }
        for (Addendum addendum : workspace.getAddenda()) {
            addendaModel.addElement(addendum.getAddendumId() + " - " + addendum.getAuthor() + " - "
                    + DATE_TIME.format(addendum.getAddedAt()) + ": " + addendum.getText());
        }
        txtFindings.setEnabled(true);
        txtFindings.setEditable(canEdit);
        txtImpression.setEnabled(true);
        txtImpression.setEditable(canEdit);
        addendaList.setEnabled(true);
        txtAddendum.setEnabled(author && validated);
        btnSave.setEnabled(canEdit);
        btnValidate.setEnabled(!author && report != null && !validated);
        btnAddendum.setEnabled(author && validated);
        if (workspace.getStudy() == null) {
            showErrors(List.of(STUDY_MESSAGE));
        }
    }

    /**
     * One check box per image of the study, checked if the report links it. Without the study, only the linked images
     * are shown, so that they can be unchecked to save the draft.
     */
    private void showImages(ImagingStudy study, DiagnosticReport report, boolean enabled) {
        List<String> linked = report == null ? List.of() : report.getImageReferences();
        for (String reference : study == null ? linked : study.getImageReferences()) {
            JCheckBox box = new JCheckBox(reference, linked.contains(reference));
            box.setEnabled(enabled);
            imageBoxes.add(box);
            imagesPanel.add(box);
        }
        imagesPanel.revalidate();
        imagesPanel.repaint();
    }

    /**
     * Shows every error, together and in red.
     *
     * @param errors the messages to show
     */
    public void showErrors(List<String> errors) {
        if (!denied) {
            txtStatus.setForeground(ERROR_COLOR);
            txtStatus.setText("⚠ " + String.join("; ", errors));
        }
    }

    /** Empties the screen, explains that the user does not have the permission and disables everything but Back. */
    public void showAccessDenied() {
        clearLists();
        clearWorkspace();
        executionsTable.setEnabled(false);
        reportsTable.setEnabled(false);
        showErrors(List.of(DENIED_MESSAGE));
        denied = true;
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

    private void clearLists() {
        executionsModel.setRowCount(0);
        reportsModel.setRowCount(0);
        reportExecutionIds.clear();
        lblNoExecutions.setText(" ");
        lblNoReports.setText(" ");
    }

    private void clearWorkspace() {
        currentWorkspace = null;
        imageBoxes.clear();
        imagesPanel.removeAll();
        imagesPanel.revalidate();
        imagesPanel.repaint();
        addendaModel.clear();
        for (JTextArea area : List.of(txtFindings, txtImpression, txtAddendum)) {
            area.setText("");
            area.setEnabled(false);
        }
        addendaList.setEnabled(false);
        btnSave.setEnabled(false);
        btnValidate.setEnabled(false);
        btnAddendum.setEnabled(false);
    }

    /** The table of the procedures of the physician (for the tests). */
    public JTable getExecutionsTable() {
        return executionsTable;
    }

    /** The table of the reports to validate (for the tests). */
    public JTable getReportsTable() {
        return reportsTable;
    }

    /** The text of the message area (for the tests). */
    public String getStatusMessage() {
        return txtStatus.getText();
    }
}
