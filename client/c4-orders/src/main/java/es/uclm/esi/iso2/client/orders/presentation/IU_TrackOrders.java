package es.uclm.esi.iso2.client.orders.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.orders.contracts.IOrderTrackingService;
import es.uclm.esi.iso2.common.orders.domain.OrderFulfilmentStatus;
import es.uclm.esi.iso2.common.orders.domain.OrderTrackingEntry;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Screen "My Orders & Schedules" (UC08, C4 1.2.0). The physician sees the status of each own order and, when a row is
 * selected, the free execution slots of its test type in the next 30 days. It is read-only.
 */
public final class IU_TrackOrders extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final IOrderTrackingService service;
    private final String requester;
    private final DefaultTableModel ordersModel = readOnlyModel("Patient", "Test type", "Order date", "Due date",
            "Status", "Appointment");
    private final DefaultTableModel slotsModel = readOnlyModel("Room", "Date", "Start", "End");
    private final JTable ordersTable = new JTable(ordersModel);
    private final JTable slotsTable = new JTable(slotsModel);
    private final JLabel message = new JLabel(" ");
    private final JButton refresh = new JButton("Refresh");
    private final List<OrderTrackingEntry> shownOrders = new ArrayList<>();

    /**
     * Creates the screen and loads the orders.
     *
     * @param service the tracking service
     * @param requester the username of the physician
     * @param onBack the action of the Back button
     */
    public IU_TrackOrders(IOrderTrackingService service, String requester, Runnable onBack) {
        this.service = service;
        this.requester = requester;
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ordersTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && ordersTable.getSelectedRow() >= 0) {
                onSelectOrder(ordersTable.getSelectedRow());
            }
        });

        fitColumns(ordersTable, 190, 160, 90, 90, 120, 130);
        fitColumns(slotsTable, 190, 100, 70, 70);
        setLayout(new BorderLayout());
        JScrollPane ordersPane = new JScrollPane(ordersTable);
        ordersPane.setBorder(BorderFactory.createTitledBorder("Own orders"));
        JScrollPane slotsPane = new JScrollPane(slotsTable);
        slotsPane.setBorder(BorderFactory.createTitledBorder("Available execution schedules \u2013 next 30 days"));
        add(ordersPane, BorderLayout.NORTH);
        add(slotsPane, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(message, BorderLayout.NORTH);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        refresh.addActionListener(event -> loadData());
        JButton back = new JButton("Back");
        back.addActionListener(event -> onBack.run());
        buttons.add(refresh);
        buttons.add(back);
        bottom.add(buttons, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        loadData();
    }

    /** Loads the own orders again and clears the schedules. */
    public void loadData() {
        show(" ");
        ordersTable.setEnabled(true);
        slotsTable.setEnabled(true);
        refresh.setEnabled(true);
        ordersModel.setRowCount(0);
        slotsModel.setRowCount(0);
        shownOrders.clear();
        try {
            List<OrderTrackingEntry> entries = service.getOwnOrders(requester);
            if (entries.isEmpty()) {
                show("You have no clinical orders.");
            }
            for (OrderTrackingEntry entry : entries) {
                shownOrders.add(entry);
                ordersModel.addRow(new Object[] {entry.getPatientName(), entry.getTestTypeName(),
                    DATE.format(entry.getCreationDate()), DATE.format(entry.getDueDate()),
                    statusText(entry.getStatus()),
                    entry.getAppointmentStart() == null ? "" : DATE_TIME.format(entry.getAppointmentStart())});
            }
        } catch (AccessDeniedException e) {
            denyAccess();
        } catch (ValidationException e) {
            show(String.join(" ", e.getErrors()));
        } catch (RuntimeException e) {
            show("The orders could not be loaded.");
        }
    }

    /** Loads the free execution slots of the order in the given row of the orders table. */
    void onSelectOrder(int row) {
        show(" ");
        slotsModel.setRowCount(0);
        String orderId = shownOrders.get(row).getOrderId();
        try {
            List<TimeSlot> slots = service.getExecutionSchedules(requester, orderId);
            if (slots.isEmpty()) {
                show("No free execution slots are available in the next 30 days.");
            }
            for (TimeSlot slot : slots) {
                slotsModel.addRow(new Object[] {slot.getRoom(), DATE.format(slot.getStart()),
                    TIME.format(slot.getStart()), TIME.format(slot.getEnd())});
            }
        } catch (AccessDeniedException e) {
            denyAccess();
        } catch (ValidationException e) {
            show(String.join(" ", e.getErrors()));
        } catch (RuntimeException e) {
            show("The execution schedules could not be loaded.");
        }
    }

    /** On access denial the tables and Refresh are disabled; Back stays enabled. */
    private void denyAccess() {
        show("You do not have permission to track orders.");
        ordersTable.setEnabled(false);
        slotsTable.setEnabled(false);
        refresh.setEnabled(false);
    }

    private void show(String text) {
        message.setText(text);
    }

    static String statusText(OrderFulfilmentStatus status) {
        switch (status) {
            case PENDING_SCHEDULING:
                return "Pending scheduling";
            case BOOKED:
                return "Booked";
            case EXECUTED:
                return "Executed";
            case REPORT_VALIDATED:
                return "Report validated";
            default:
                return "Cancelled";
        }
    }

    /** Gives each column room for its text and makes the window as wide as the columns, so nothing is cut. */
    private static void fitColumns(JTable table, int... widths) {
        int total = 0;
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            total += widths[i];
        }
        table.setPreferredScrollableViewportSize(new Dimension(total, table.getPreferredScrollableViewportSize().height));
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
}
