package es.uclm.esi.iso2.client.statistics.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IOperationalReportService;
import es.uclm.esi.iso2.common.statistics.domain.OperationalReport;
import es.uclm.esi.iso2.common.statistics.domain.RoomOccupancyEntry;
import es.uclm.esi.iso2.common.statistics.domain.WaitingTimeSummary;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * Screen where admissions staff generate the operational report of a period (UC16, C9 1.1.0): occupancy, waiting
 * time, cancellations and the figures of each room. The report is only shown on the screen, without file export. The
 * test types and the rooms are read only when {@link #loadFilters()} is called.
 */
public final class IU_OperationalReports extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String ALL_TYPES = "All test types";
    private static final String ALL_ROOMS = "All rooms";
    private static final String NOT_AVAILABLE = "Not available";
    private static final String EMPTY_MESSAGE = "No appointments found in the selected period.";
    private static final String BAD_DATES = "Enter valid dates in dd/MM/yyyy format.";
    private static final String DENIED_MESSAGE = "You do not have permission to generate operational reports.";
    private static final String FAILED_MESSAGE = "The operational report could not be generated.";

    private final transient IOperationalReportService reportService;
    private final transient ISystemParameterService parameterService;
    private final String requester;
    private final transient Runnable onBack;

    private final JComboBox<String> cmbTestType = new JComboBox<>(new String[] {ALL_TYPES});
    private final JComboBox<String> cmbRoom = new JComboBox<>(new String[] {ALL_ROOMS});
    private final JTextField txtFrom = new JTextField(8);
    private final JTextField txtTo = new JTextField(8);
    private final JButton btnGenerate = new JButton("Generate report");
    private final DefaultTableModel summaryModel = readOnlyModel("Metric", "Value");
    private final DefaultTableModel roomModel = readOnlyModel("Room", "Booked (min)", "Offered (min)", "Occupancy (%)");
    private final JTable summaryTable = new JTable(summaryModel);
    private final JTable roomTable = new JTable(roomModel);
    private final JLabel lblStatus = new JLabel(" ");
    private final Color textColor = lblStatus.getForeground();
    private final transient List<String> testTypeIds = new ArrayList<>();

    /**
     * Creates the screen. Nothing is read until {@link #loadFilters()} is called.
     *
     * @param reportService the contract of C9 to generate the report
     * @param parameterService the contract of C2 that gives the test types and the schedules
     * @param requester the username of the member of the admissions staff
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_OperationalReports(IOperationalReportService reportService, ISystemParameterService parameterService,
            String requester, Runnable onBack) {
        this.reportService = reportService;
        this.parameterService = parameterService;
        this.requester = requester;
        this.onBack = onBack;
        setLayout(new BorderLayout(8, 8));
        add(buildFilters(), BorderLayout.NORTH);
        JPanel results = new JPanel(new GridLayout(2, 1, 4, 4));
        results.add(new JScrollPane(summaryTable));
        results.add(new JScrollPane(roomTable));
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
        filters.add(new JLabel("Operational Reports"));
        filters.add(new JLabel("Test type"));
        filters.add(cmbTestType);
        filters.add(new JLabel("Room"));
        filters.add(cmbRoom);
        filters.add(new JLabel("From"));
        filters.add(txtFrom);
        filters.add(new JLabel("To"));
        filters.add(txtTo);
        btnGenerate.setMnemonic('G');
        btnGenerate.addActionListener(event -> onGenerateReport());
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

    /**
     * Fills the combos with the test types and the rooms of the active schedules and sets the period to the last 30
     * days (UC16).
     */
    public void loadFilters() {
        LocalDate today = LocalDate.now();
        txtFrom.setText(today.minusDays(30).format(DATE));
        txtTo.setText(today.format(DATE));
        try {
            List<TestType> types = parameterService.getTestTypes(requester);
            TreeSet<String> rooms = new TreeSet<>();
            for (Schedule schedule : parameterService.getSchedules(requester)) {
                if (schedule.isActive()) {
                    rooms.add(schedule.getResource());
                }
            }
            cmbTestType.removeAllItems();
            testTypeIds.clear();
            cmbTestType.addItem(ALL_TYPES);
            testTypeIds.add(null);
            for (TestType type : types) {
                cmbTestType.addItem(type.getName());
                testTypeIds.add(type.getId());
            }
            cmbRoom.removeAllItems();
            cmbRoom.addItem(ALL_ROOMS);
            rooms.forEach(cmbRoom::addItem);
        } catch (AccessDeniedException deniedException) {
            showAccessDenied();
        } catch (RuntimeException exception) {
            showError(FAILED_MESSAGE);
        }
    }

    /** Generates the report of the period, the test type and the room chosen and shows it (UC16). */
    public void onGenerateReport() {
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
            OperationalReport report = reportService.generateOperationalReport(requester, from, to,
                    selectedTestTypeId(), selectedRoom());
            if (report.getTotalAppointments() == 0) {
                clearTables();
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

    private String selectedRoom() {
        return cmbRoom.getSelectedIndex() > 0 ? (String) cmbRoom.getSelectedItem() : null;
    }

    private void showReport(OperationalReport report) {
        WaitingTimeSummary waiting = report.getWaitingTime();
        boolean hasWaiting = waiting != null && waiting.isAvailable();
        clearTables();
        summaryModel.addRow(new Object[] {"Total occupancy rate", percent(report.getTotalOccupancyPercent())});
        summaryModel.addRow(new Object[] {"Average waiting time",
                hasWaiting ? String.format(Locale.ROOT, "%.1f days", waiting.getAverageDays()) : NOT_AVAILABLE});
        summaryModel.addRow(new Object[] {"Minimum waiting time",
                hasWaiting ? waiting.getMinDays() + " days" : NOT_AVAILABLE});
        summaryModel.addRow(new Object[] {"Maximum waiting time",
                hasWaiting ? waiting.getMaxDays() + " days" : NOT_AVAILABLE});
        summaryModel.addRow(new Object[] {"Cancelled appointments",
                report.getCancelledAppointments() + " (" + percent(report.getCancellationRatePercent()) + ")"});
        for (RoomOccupancyEntry entry : report.getRoomOccupancies()) {
            roomModel.addRow(new Object[] {entry.getRoom(), String.valueOf(entry.getBookedMinutes()),
                    String.valueOf(entry.getOfferedMinutes()), percent(entry.getOccupancyPercent())});
        }
        showMessage(" ", textColor);
    }

    private static String percent(Double value) {
        return value == null ? NOT_AVAILABLE : String.format(Locale.ROOT, "%.1f %%", value);
    }

    private void clearTables() {
        summaryModel.setRowCount(0);
        roomModel.setRowCount(0);
    }

    private void showAccessDenied() {
        clearTables();
        txtFrom.setEnabled(false);
        txtTo.setEnabled(false);
        cmbTestType.setEnabled(false);
        cmbRoom.setEnabled(false);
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
     * The combo of test types, for the tests (UC16).
     *
     * @return the combo with <em>All test types</em> and the configured types
     */
    public JComboBox<String> getTestTypeCombo() {
        return cmbTestType;
    }

    /**
     * The combo of rooms, for the tests (UC16).
     *
     * @return the combo with <em>All rooms</em> and the rooms of the active schedules
     */
    public JComboBox<String> getRoomCombo() {
        return cmbRoom;
    }

    /**
     * The start date field, for the tests (UC16).
     *
     * @return the field with the first day of the period
     */
    public JTextField getFromField() {
        return txtFrom;
    }

    /**
     * The end date field, for the tests (UC16).
     *
     * @return the field with the last day of the period
     */
    public JTextField getToField() {
        return txtTo;
    }

    /**
     * The summary table, for the tests (UC16).
     *
     * @return the table with the metric and its value
     */
    public JTable getSummaryTable() {
        return summaryTable;
    }

    /**
     * The table of rooms, for the tests (UC16).
     *
     * @return the table with the booked and offered minutes and the occupancy of each room
     */
    public JTable getRoomTable() {
        return roomTable;
    }

    /**
     * The text of the message area, for the tests (UC16).
     *
     * @return the message currently shown in the status label
     */
    public String getStatusMessage() {
        return lblStatus.getText();
    }
}
