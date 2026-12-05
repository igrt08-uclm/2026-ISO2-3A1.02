package es.uclm.esi.iso2.client.statistics.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IGlobalStatisticsService;
import es.uclm.esi.iso2.common.statistics.domain.GlobalStatisticsReport;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * Screen where a system administrator generates the global statistics of a period (UC21, C9 1.2.0): patients, orders,
 * appointments, procedures, reports and the use of the system. The results are read-only. The screen has no filters
 * to read, so the period is set when it is created.
 */
public final class IU_GlobalStatistics extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String NO_ACTIVITY = "No activity was recorded in the selected period.";
    private static final String BAD_DATES = "Enter valid dates in dd/MM/yyyy format.";
    private static final String DENIED_MESSAGE = "You do not have permission to generate global statistics.";
    private static final String FAILED_MESSAGE = "The global statistics could not be generated.";

    private final transient IGlobalStatisticsService statisticsService;
    private final String requester;
    private final transient Runnable onBack;

    private final JTextField txtFrom = new JTextField(8);
    private final JTextField txtTo = new JTextField(8);
    private final JButton btnGenerate = new JButton("Generate statistics");
    private final DefaultTableModel metricsModel = readOnlyModel("Metric", "Value");
    private final DefaultTableModel statusModel = readOnlyModel("Status", "Count");
    private final DefaultTableModel roleModel = readOnlyModel("Role", "Actions");
    private final DefaultTableModel typeModel = readOnlyModel("Action", "Count");
    private final JTable metricsTable = new JTable(metricsModel);
    private final JTable statusTable = new JTable(statusModel);
    private final JTable roleTable = new JTable(roleModel);
    private final JTable typeTable = new JTable(typeModel);
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();

    /**
     * Creates the screen with the period of the last 30 days. Nothing is read until the user generates the
     * statistics.
     *
     * @param statisticsService the contract of C9 to generate the statistics
     * @param requester the username of the system administrator
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_GlobalStatistics(IGlobalStatisticsService statisticsService, String requester, Runnable onBack) {
        this.statisticsService = statisticsService;
        this.requester = requester;
        this.onBack = onBack;
        LocalDate today = LocalDate.now();
        txtFrom.setText(today.minusDays(30).format(DATE));
        txtTo.setText(today.format(DATE));
        setLayout(new BorderLayout(8, 8));
        add(buildFilters(), BorderLayout.NORTH);
        JPanel results = new JPanel(new GridLayout(2, 2, 4, 4));
        results.add(new JScrollPane(metricsTable));
        results.add(new JScrollPane(statusTable));
        results.add(new JScrollPane(roleTable));
        results.add(new JScrollPane(typeTable));
        add(results, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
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

    private JPanel buildFilters() {
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filters.add(new JLabel("Global Statistics"));
        filters.add(new JLabel("From"));
        filters.add(txtFrom);
        filters.add(new JLabel("To"));
        filters.add(txtTo);
        btnGenerate.setMnemonic('G');
        btnGenerate.addActionListener(event -> onGenerateStatistics());
        filters.add(btnGenerate);
        return filters;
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

    /** Generates the statistics of the period chosen and shows them (UC21). */
    public void onGenerateStatistics() {
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(txtFrom.getText().trim(), DATE);
            to = LocalDate.parse(txtTo.getText().trim(), DATE);
        } catch (DateTimeParseException exception) {
            showError(BAD_DATES);
            return;
        }
        try {
            showReport(statisticsService.generateGlobalStatistics(requester, from, to));
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showError(String.join("; ", validationException.getErrors()));
        } catch (RuntimeException exception) {
            showError(FAILED_MESSAGE);
        }
    }

    private void showReport(GlobalStatisticsReport report) {
        clearTables();
        metricsModel.addRow(new Object[] {"Active patients (current)", String.valueOf(report.getActivePatients())});
        metricsModel.addRow(new Object[] {"Inactive patients (current)",
                String.valueOf(report.getInactivePatients())});
        metricsModel.addRow(new Object[] {"Orders created", String.valueOf(report.getOrdersCreated())});
        metricsModel.addRow(new Object[] {"Procedures performed", String.valueOf(report.getPerformedProcedures())});
        metricsModel.addRow(new Object[] {"Reports validated", String.valueOf(report.getValidatedReports())});
        metricsModel.addRow(new Object[] {"Logins", String.valueOf(report.getLogins())});
        metricsModel.addRow(new Object[] {"Failed logins", String.valueOf(report.getFailedLogins())});
        for (Map.Entry<AppointmentStatus, Integer> entry : report.getAppointmentsByStatus().entrySet()) {
            statusModel.addRow(new Object[] {statusName(entry.getKey()), String.valueOf(entry.getValue())});
        }
        addCounts(roleModel, report.getActionsByRole());
        addCounts(typeModel, report.getActionsByType());
        if (report.hasActivity()) {
            showMessage(" ", textColor);
        } else {
            showMessage(NO_ACTIVITY, textColor);
        }
    }

    private static void addCounts(DefaultTableModel model, Map<String, Integer> counts) {
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            model.addRow(new Object[] {entry.getKey(), String.valueOf(entry.getValue())});
        }
    }

    private static String statusName(AppointmentStatus status) {
        String name = status.name();
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    private void clearTables() {
        metricsModel.setRowCount(0);
        statusModel.setRowCount(0);
        roleModel.setRowCount(0);
        typeModel.setRowCount(0);
    }

    private void showAccessDenied() {
        clearTables();
        txtFrom.setEnabled(false);
        txtTo.setEnabled(false);
        btnGenerate.setEnabled(false);
        showMessage(DENIED_MESSAGE, ERROR_COLOR);
    }

    private void showError(String message) {
        clearTables();
        showMessage(message, ERROR_COLOR);
    }

    private void showMessage(String message, Color color) {
        lblStatus.setForeground(color);
        lblStatus.setText(message);
    }

    /**
     * The start date field, for the tests (UC21).
     *
     * @return the field with the first day of the period
     */
    public JTextField getFromField() {
        return txtFrom;
    }

    /**
     * The end date field, for the tests (UC21).
     *
     * @return the field with the last day of the period
     */
    public JTextField getToField() {
        return txtTo;
    }

    /**
     * The table of metrics, for the tests (UC21).
     *
     * @return the table with the metric and its value
     */
    public JTable getMetricsTable() {
        return metricsTable;
    }

    /**
     * The table of appointments by status, for the tests (UC21).
     *
     * @return the table with the status and its count
     */
    public JTable getStatusTable() {
        return statusTable;
    }

    /**
     * The table of actions by role, for the tests (UC21).
     *
     * @return the table with the role and its actions
     */
    public JTable getRoleTable() {
        return roleTable;
    }

    /**
     * The table of actions by type, for the tests (UC21).
     *
     * @return the table with the action and its count
     */
    public JTable getTypeTable() {
        return typeTable;
    }

    /**
     * The text of the message area, for the tests (UC21).
     *
     * @return the message currently shown in the status label
     */
    public String getStatusMessage() {
        return lblStatus.getText();
    }
}
