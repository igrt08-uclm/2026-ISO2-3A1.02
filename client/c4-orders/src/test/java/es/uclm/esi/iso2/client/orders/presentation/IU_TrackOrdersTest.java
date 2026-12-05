package es.uclm.esi.iso2.client.orders.presentation;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.appointments.domain.TimeSlot;
import es.uclm.esi.iso2.common.orders.domain.OrderFulfilmentStatus;
import es.uclm.esi.iso2.common.orders.domain.OrderTrackingEntry;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.TitledBorder;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the screen {@link IU_TrackOrders} (UC08, C4 1.2.0, {@code doc/testing/test-cases/UC08-test-design.md},
 * TC08C-01..TC08C-16). The screen is built and used on the Event Dispatch Thread, so the tests need no shown window.
 */
@DisplayName("IU_TrackOrders")
class IU_TrackOrdersTest {
    private static final String REQUESTER = "mgarcia";
    private static final String NO_ORDERS = "You have no clinical orders.";
    private static final String DENIED = "You do not have permission to track orders.";
    private static final String ORDERS_FAILED = "The orders could not be loaded.";
    private static final String SLOTS_FAILED = "The execution schedules could not be loaded.";
    private static final String NO_SLOTS = "No free execution slots are available in the next 30 days.";
    private static final String REFRESH = "Refresh";
    private static final String BACK = "Back";
    private static final int STATUS_COLUMN = 4;

    private FakeOrderTrackingService service;
    private AtomicInteger backCalls;

    @BeforeEach
    void setUp() {
        service = new FakeOrderTrackingService();
        backCalls = new AtomicInteger();
    }

    @Test
    @DisplayName("TC08C-01 load shows the 5 orders with the status text of each one")
    void tc08c01_loadShowsFiveRowsWithStatusText() throws Exception {
        service.setOrders(fiveOrders());

        IU_TrackOrders screen = openScreen();

        List<List<String>> rows = Screen.rows(ordersTable(screen));
        assertAll(
                () -> assertEquals(5, rows.size()),
                () -> assertEquals(List.of("Pending scheduling", "Booked", "Executed", "Report validated", "Cancelled"),
                        rows.stream().map(row -> row.get(STATUS_COLUMN)).toList()));
    }

    @Test
    @DisplayName("TC08C-02 load without orders shows 'You have no clinical orders.'")
    void tc08c02_noOrdersShowsMessage() throws Exception {
        service.setOrders(List.of());

        IU_TrackOrders screen = openScreen();

        assertAll(
                () -> assertNotNull(Screen.label(screen, NO_ORDERS)),
                () -> assertEquals(0, Screen.rows(ordersTable(screen)).size()));
    }

    @Test
    @DisplayName("TC08C-03 load with access denied shows the permission message, with the tables empty")
    void tc08c03_deniedShowsPermissionMessageAndEmptyTables() throws Exception {
        service.denyOrders();

        IU_TrackOrders screen = openScreen();

        assertAll(
                () -> assertNotNull(Screen.label(screen, DENIED)),
                () -> assertEquals(0, Screen.rows(ordersTable(screen)).size()),
                () -> assertEquals(0, Screen.rows(slotsTable(screen)).size()));
    }

    @Test
    @DisplayName("TC08C-04 load with an unexpected error shows 'The orders could not be loaded.'")
    void tc08c04_unexpectedErrorShowsMessage() throws Exception {
        service.failOrders();

        IU_TrackOrders screen = openScreen();

        assertNotNull(Screen.label(screen, ORDERS_FAILED));
    }

    @Test
    @DisplayName("TC08C-05 selecting an order with free slots shows those slots")
    void tc08c05_selectOrderWithSlotsShowsSlots() throws Exception {
        service.setOrders(fiveOrders());
        service.setSlots("ORD-1", threeSlots());
        IU_TrackOrders screen = openScreen();

        select(screen, 0);

        assertAll(
                () -> assertEquals(3, Screen.rows(slotsTable(screen)).size()),
                () -> assertEquals(List.of("Room 1", "02/12/2026", "09:00", "09:10"),
                        Screen.rows(slotsTable(screen)).get(0)));
    }

    @Test
    @DisplayName("TC08C-06 selecting an order without free slots says that none are available")
    void tc08c06_selectOrderWithoutSlotsSaysNone() throws Exception {
        service.setOrders(fiveOrders());
        IU_TrackOrders screen = openScreen();

        select(screen, 1);

        assertAll(
                () -> assertNotNull(Screen.label(screen, NO_SLOTS)),
                () -> assertEquals(0, Screen.rows(slotsTable(screen)).size()));
    }

    @Test
    @DisplayName("TC08C-07 selecting an order with access denied shows the permission message")
    void tc08c07_deniedSlotsShowsPermissionMessage() throws Exception {
        service.setOrders(fiveOrders());
        service.denySlots();
        IU_TrackOrders screen = openScreen();

        select(screen, 0);

        assertAll(
                () -> assertNotNull(Screen.label(screen, DENIED)),
                () -> assertEquals(0, Screen.rows(slotsTable(screen)).size()));
    }

    @Test
    @DisplayName("TC08C-08 selecting an order with an error shows the slots message and keeps the order list")
    void tc08c08_slotsErrorKeepsOrderList() throws Exception {
        service.setOrders(fiveOrders());
        service.failSlots();
        IU_TrackOrders screen = openScreen();

        select(screen, 0);

        assertAll(
                () -> assertNotNull(Screen.label(screen, SLOTS_FAILED)),
                () -> assertEquals(5, Screen.rows(ordersTable(screen)).size()));
    }

    @Test
    @DisplayName("TC08C-09 selecting another order clears the slots of the first one")
    void tc08c09_anotherOrderClearsPreviousSlots() throws Exception {
        service.setOrders(fiveOrders());
        service.setSlots("ORD-1", threeSlots());
        IU_TrackOrders screen = openScreen();
        select(screen, 0);
        assertEquals(3, Screen.rows(slotsTable(screen)).size());

        select(screen, 1);

        assertAll(
                () -> assertEquals(0, Screen.rows(slotsTable(screen)).size()),
                () -> assertNotNull(Screen.label(screen, NO_SLOTS)));
    }

    @Test
    @DisplayName("TC08C-10 refresh reloads the orders from the service and clears the selection and the slots")
    void tc08c10_refreshReloadsAndClearsSelection() throws Exception {
        service.setOrders(fiveOrders());
        service.setSlots("ORD-1", threeSlots());
        IU_TrackOrders screen = openScreen();
        select(screen, 0);

        onEdt(() -> Screen.button(screen, REFRESH).doClick());

        assertAll(
                () -> assertEquals(2, service.ownOrdersCalls()),
                () -> assertEquals(5, Screen.rows(ordersTable(screen)).size()),
                () -> assertEquals(-1, ordersTable(screen).getSelectedRow()),
                () -> assertEquals(0, Screen.rows(slotsTable(screen)).size()));
    }

    @Test
    @DisplayName("TC08C-11 the screen is read only: only Refresh and Back, and no cell can be edited (D-039)")
    void tc08c11_screenIsReadOnly() throws Exception {
        service.setOrders(fiveOrders());
        service.setSlots("ORD-1", threeSlots());
        IU_TrackOrders screen = openScreen();
        select(screen, 0);
        JTable orders = ordersTable(screen);
        JTable slots = slotsTable(screen);

        assertAll(
                () -> assertEquals(Set.of(REFRESH, BACK), new HashSet<>(Screen.buttonTexts(screen))),
                () -> assertFalse(orders.isCellEditable(0, 0)),
                () -> assertFalse(slots.isCellEditable(0, 0)));
    }

    @Test
    @DisplayName("TC08C-12 the Back button calls onBack once")
    void tc08c12_backButtonCallsOnBackOnce() throws Exception {
        service.setOrders(fiveOrders());
        IU_TrackOrders screen = openScreen();

        onEdt(() -> Screen.button(screen, BACK).doClick());

        assertEquals(1, backCalls.get());
    }

    @Test
    @DisplayName("TC08C-14 a message is cleared when another order is selected or Refresh is pressed")
    void tc08c14_messageIsCleared() throws Exception {
        service.setOrders(fiveOrders());
        service.setSlots("ORD-1", threeSlots());
        IU_TrackOrders screen = openScreen();

        select(screen, 1);
        assertNotNull(Screen.label(screen, NO_SLOTS));
        select(screen, 0);
        assertFalse(showsLabel(screen, NO_SLOTS));
        select(screen, 1);
        onEdt(() -> Screen.button(screen, REFRESH).doClick());

        assertFalse(showsLabel(screen, NO_SLOTS));
    }

    @Test
    @DisplayName("TC08C-15 on access denial the tables and Refresh are disabled and Back stays enabled")
    void tc08c15_denialDisablesControls() throws Exception {
        service.denyOrders();

        IU_TrackOrders screen = openScreen();

        assertAll(
                () -> assertNotNull(Screen.label(screen, DENIED)),
                () -> assertFalse(ordersTable(screen).isEnabled()),
                () -> assertFalse(slotsTable(screen).isEnabled()),
                () -> assertFalse(Screen.button(screen, REFRESH).isEnabled()),
                () -> assertTrue(Screen.button(screen, BACK).isEnabled()));
    }

    @Test
    @DisplayName("TC08C-16 the two tables have their titles")
    void tc08c16_tablesHaveTitles() throws Exception {
        IU_TrackOrders screen = openScreen();

        List<String> titles = Screen.all(screen, JScrollPane.class).stream()
                .map(pane -> pane.getBorder() instanceof TitledBorder border ? border.getTitle() : "")
                .toList();

        assertEquals(List.of("Own orders", "Available execution schedules \u2013 next 30 days"), titles);
    }

    @Test
    @DisplayName("TC08C-17 the columns of the two tables have room and the viewport is as wide as them")
    void tc08c17_columnsHaveRoom() throws Exception {
        IU_TrackOrders screen = openScreen();

        for (JTable table : List.of(ordersTable(screen), slotsTable(screen))) {
            int total = 0;
            for (int i = 0; i < table.getColumnCount(); i++) {
                int width = table.getColumnModel().getColumn(i).getPreferredWidth();
                assertTrue(width >= 70, "column " + i + " is too narrow");
                total += width;
            }
            assertEquals(total, table.getPreferredScrollableViewportSize().width);
        }
    }

    private static boolean showsLabel(IU_TrackOrders screen, String text) {
        return Screen.all(screen, JLabel.class).stream().anyMatch(label -> text.equals(label.getText()));
    }

    /** Builds the screen on the Event Dispatch Thread, as Swing expects. */
    private IU_TrackOrders openScreen() throws Exception {
        AtomicReference<IU_TrackOrders> screen = new AtomicReference<>();
        onEdt(() -> screen.set(new IU_TrackOrders(service, REQUESTER, () -> backCalls.incrementAndGet())));
        return screen.get();
    }

    /** Selects a row of the orders table, which loads the slots of that order. */
    private static void select(IU_TrackOrders screen, int row) throws Exception {
        onEdt(() -> ordersTable(screen).setRowSelectionInterval(row, row));
    }

    private static void onEdt(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    /** The orders table has the column "Patient" first; the slots table has the column "Room" first. */
    private static JTable ordersTable(IU_TrackOrders screen) {
        return table(screen, "Patient");
    }

    private static JTable slotsTable(IU_TrackOrders screen) {
        return table(screen, "Room");
    }

    private static JTable table(IU_TrackOrders screen, String firstColumn) {
        return Screen.all(screen, JTable.class).stream()
                .filter(table -> firstColumn.equals(table.getColumnName(0)))
                .findFirst()
                .orElseThrow();
    }

    private static List<OrderTrackingEntry> fiveOrders() {
        return List.of(
                entry("ORD-1", "Lucía Ejemplo Prueba", OrderFulfilmentStatus.PENDING_SCHEDULING, null),
                entry("ORD-2", "Mario Demo Simulado", OrderFulfilmentStatus.BOOKED,
                        LocalDateTime.of(2026, 11, 25, 10, 0)),
                entry("ORD-3", "Elena Muestra Ficticia", OrderFulfilmentStatus.EXECUTED, null),
                entry("ORD-4", "Lucía Ejemplo Prueba", OrderFulfilmentStatus.REPORT_VALIDATED, null),
                entry("ORD-5", "Paciente Dado De Alta", OrderFulfilmentStatus.CANCELLED, null));
    }

    private static OrderTrackingEntry entry(String orderId, String patientName, OrderFulfilmentStatus status,
            LocalDateTime appointmentStart) {
        return new OrderTrackingEntry(orderId, "NEED-" + orderId, "P-0001", patientName, "TT-01", "Chest X-ray",
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 20), status, appointmentStart);
    }

    private static List<TimeSlot> threeSlots() {
        LocalDateTime nine = LocalDateTime.of(2026, 12, 2, 9, 0);
        return List.of(
                new TimeSlot("Room 1", nine, nine.plusMinutes(10)),
                new TimeSlot("Room 1", nine.plusMinutes(10), nine.plusMinutes(20)),
                new TimeSlot("Room 1", nine.plusMinutes(20), nine.plusMinutes(30)));
    }
}
