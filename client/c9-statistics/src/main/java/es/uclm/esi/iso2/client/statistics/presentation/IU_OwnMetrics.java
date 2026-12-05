package es.uclm.esi.iso2.client.statistics.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IOwnMetricsService;
import es.uclm.esi.iso2.common.statistics.domain.OwnMetricsReport;
import es.uclm.esi.iso2.common.statistics.domain.WaitingTimeSummary;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * Screen where a physician consults the metrics of their own orders in a period (UC11, C9 1.0.0): number of orders,
 * waiting time, use of the resources and follow-up adherence. The results are read-only. The test types are read only
 * when {@link #loadFilters()} is called.
 */
public final class IU_OwnMetrics extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String ALL_TYPES = "All test types";
    private static final String NOT_AVAILABLE = "Not available";
    private static final String EMPTY_MESSAGE = "No orders found in the selected period.";
    private static final String BAD_DATES = "Enter valid dates in dd/MM/yyyy format.";
    private static final String DENIED_MESSAGE = "You do not have permission to consult own order metrics.";
    private static final String FAILED_MESSAGE = "The metrics could not be loaded.";

    private final transient IOwnMetricsService metricsService;
    private final transient ISystemParameterService parameterService;
    private final String requester;
    private final transient Runnable onBack;

    private final JComboBox<String> cmbTestType = new JComboBox<>(new String[] {ALL_TYPES});
    private final JTextField txtFrom = new JTextField(8);
    private final JTextField txtTo = new JTextField(8);
    private final JButton btnCalculate = new JButton("Calculate");
    private final DefaultTableModel model = new DefaultTableModel(new Object[] {"Metric", "Value"}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();
    private final transient List<String> testTypeIds = new ArrayList<>();

    /**
     * Creates the screen. Nothing is read until {@link #loadFilters()} is called.
     *
     * @param metricsService the contract of C9 to calculate the metrics
     * @param parameterService the contract of C2 that gives the test types
     * @param requester the username of the physician
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_OwnMetrics(IOwnMetricsService metricsService, ISystemParameterService parameterService,
            String requester, Runnable onBack) {
        this.metricsService = metricsService;
        this.parameterService = parameterService;
        this.requester = requester;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        add(buildFilters(), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildFilters() {
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filters.add(new JLabel("My Order Metrics"));
        filters.add(new JLabel("Test type"));
        filters.add(cmbTestType);
        filters.add(new JLabel("From"));
        filters.add(txtFrom);
        filters.add(new JLabel("To"));
        filters.add(txtTo);
        btnCalculate.setMnemonic('C');
        btnCalculate.addActionListener(event -> onCalculateMetrics());
        filters.add(btnCalculate);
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

    /** Fills the combo with the test types and sets the period to the last 30 days (UC11). */
    public void loadFilters() {
        LocalDate today = LocalDate.now();
        txtFrom.setText(today.minusDays(30).format(DATE));
        txtTo.setText(today.format(DATE));
        try {
            List<TestType> types = parameterService.getTestTypes(requester);
            cmbTestType.removeAllItems();
            testTypeIds.clear();
            cmbTestType.addItem(ALL_TYPES);
            testTypeIds.add(null);
            for (TestType type : types) {
                cmbTestType.addItem(type.getName());
                testTypeIds.add(type.getId());
            }
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (RuntimeException exception) {
            showError(FAILED_MESSAGE);
        }
    }

    /** Calculates the metrics of the period and the test type chosen and shows them (UC11). */
    public void onCalculateMetrics() {
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(txtFrom.getText().trim(), DATE);
            to = LocalDate.parse(txtTo.getText().trim(), DATE);
        } catch (DateTimeParseException exception) {
            showError(BAD_DATES);
            return;
        }
        String testTypeId = selectedTestTypeId();
        try {
            OwnMetricsReport report = metricsService.getOwnMetrics(requester, from, to, testTypeId);
            if (report.getOrderCount() == 0) {
                model.setRowCount(0);
                showMessage(EMPTY_MESSAGE, textColor);
            } else {
                showReport(report);
            }
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (ValidationException validationException) {
            showError(String.join("; ", validationException.getErrors()));
        } catch (RuntimeException exception) {
            showError(FAILED_MESSAGE);
        }
    }

    private String selectedTestTypeId() {
        int index = cmbTestType.getSelectedIndex();
        return index > 0 && index < testTypeIds.size() ? testTypeIds.get(index) : null;
    }

    private void showReport(OwnMetricsReport report) {
        WaitingTimeSummary waiting = report.getWaitingTime();
        boolean hasWaiting = waiting != null && waiting.isAvailable();
        model.setRowCount(0);
        model.addRow(new Object[] {"Orders in period", String.valueOf(report.getOrderCount())});
        model.addRow(new Object[] {"Average waiting time",
                hasWaiting ? String.format(Locale.ROOT, "%.1f days", waiting.getAverageDays()) : NOT_AVAILABLE});
        model.addRow(new Object[] {"Minimum waiting time", hasWaiting ? waiting.getMinDays() + " days" : NOT_AVAILABLE});
        model.addRow(new Object[] {"Maximum waiting time", hasWaiting ? waiting.getMaxDays() + " days" : NOT_AVAILABLE});
        model.addRow(new Object[] {"Resource utilisation", percent(report.getResourceUtilisationPercent())});
        model.addRow(new Object[] {"Follow-up adherence", percent(report.getFollowUpAdherencePercent())});
        showMessage(" ", textColor);
    }

    private static String percent(Double value) {
        return value == null ? NOT_AVAILABLE : String.format(Locale.ROOT, "%.1f %%", value);
    }

    private void showAccessDenied() {
        model.setRowCount(0);
        txtFrom.setEnabled(false);
        txtTo.setEnabled(false);
        cmbTestType.setEnabled(false);
        btnCalculate.setEnabled(false);
        showMessage(DENIED_MESSAGE, ERROR_COLOR);
    }

    private void showError(String message) {
        model.setRowCount(0);
        showMessage(message, ERROR_COLOR);
    }

    private void showMessage(String message, Color color) {
        lblStatus.setForeground(color);
        lblStatus.setText(message);
    }

    /**
     * The combo of test types, for the tests (UC11).
     *
     * @return the combo with <em>All test types</em> and the configured types
     */
    public JComboBox<String> getTestTypeCombo() {
        return cmbTestType;
    }

    /**
     * The start date field, for the tests (UC11).
     *
     * @return the field with the first day of the period
     */
    public JTextField getFromField() {
        return txtFrom;
    }

    /**
     * The end date field, for the tests (UC11).
     *
     * @return the field with the last day of the period
     */
    public JTextField getToField() {
        return txtTo;
    }

    /**
     * The table of metrics, for the tests (UC11).
     *
     * @return the table with the metric and its value
     */
    public JTable getMetricsTable() {
        return table;
    }

    /**
     * The text of the message area, for the tests (UC11).
     *
     * @return the message currently shown in the status label
     */
    public String getStatusMessage() {
        return lblStatus.getText();
    }
}
