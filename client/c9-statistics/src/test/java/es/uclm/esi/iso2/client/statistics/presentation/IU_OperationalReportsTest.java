package es.uclm.esi.iso2.client.statistics.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IOperationalReportService;
import es.uclm.esi.iso2.common.statistics.domain.OperationalReport;
import es.uclm.esi.iso2.common.statistics.domain.RoomOccupancyEntry;
import es.uclm.esi.iso2.common.statistics.domain.WaitingTimeSummary;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the screen {@code IU_OperationalReports}, written from {@code UC16-client-test-design.md} (TC16C-01 to
 * TC16C-18) before the screen exists. They run on the Swing event thread without opening a window. The screen gives
 * {@code getTestTypeCombo()}, {@code getRoomCombo()}, {@code getFromField()}, {@code getToField()},
 * {@code getSummaryTable()}, {@code getRoomTable()} and {@code getStatusMessage()} to read it.
 */
class IU_OperationalReportsTest {
    private static final String REQUESTER = "admissions";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String EMPTY = "No appointments found in the selected period.";
    private static final String BAD_DATES = "Enter valid dates in dd/MM/yyyy format.";
    private static final String DENIED = "You do not have permission to generate operational reports.";
    private static final String FAILED = "The operational report could not be generated.";
    private static final String REVERSED = "The end date cannot be before the start date.";

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);
    private static final TestType T1 = type("T1", "MRI");
    private static final TestType T2 = type("T2", "X-Ray");
    private static final List<RoomOccupancyEntry> ROOMS = List.of(
            new RoomOccupancyEntry("R1", 300L, 400L, 75.0), new RoomOccupancyEntry("R2", 200L, 400L, 50.0));
    private static final OperationalReport P1 = new OperationalReport(FROM, TO, null, null, 10, 2, 20.0, 500L, 800L,
            62.5, ROOMS, new WaitingTimeSummary(4, 2.5, 1L, 4L));
    private static final OperationalReport P0 = new OperationalReport(FROM, TO, null, null, 0, 0, null, 0L, 0L, null,
            List.of(), new WaitingTimeSummary(0, null, null, null));
    private static final OperationalReport NO_FIGURES = new OperationalReport(FROM, TO, null, null, 3, 1, 33.3, 0L,
            0L, null, List.of(new RoomOccupancyEntry("R1", 0L, 0L, null)), new WaitingTimeSummary(0, null, null, null));

    private final FakeReportService service = new FakeReportService();
    private final FakeParameters parameters = new FakeParameters();
    private int backs;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC16C-01 the test combo lists All test types and the configured types")
    void listsTestTypes() throws Exception {
        onEventThread(() -> {
            JComboBox<?> combo = open().getTestTypeCombo();
            assertEquals(3, combo.getItemCount());
            assertEquals("All test types", combo.getItemAt(0).toString());
            assertEquals("MRI", combo.getItemAt(1).toString());
            assertEquals("X-Ray", combo.getItemAt(2).toString());
        });
    }

    @Test
    @DisplayName("TC16C-02 the room combo lists All rooms and the distinct active rooms in order")
    void listsRooms() throws Exception {
        onEventThread(() -> {
            JComboBox<?> combo = open().getRoomCombo();
            assertEquals(3, combo.getItemCount());
            assertEquals("All rooms", combo.getItemAt(0).toString());
            assertEquals("R1", combo.getItemAt(1).toString());
            assertEquals("R2", combo.getItemAt(2).toString());
        });
    }

    @Test
    @DisplayName("TC16C-03 the period is the last 30 days by default")
    void defaultPeriod() throws Exception {
        onEventThread(() -> {
            IU_OperationalReports screen = open();
            LocalDate today = LocalDate.now();
            assertEquals(today.minusDays(30).format(DATE), screen.getFromField().getText());
            assertEquals(today.format(DATE), screen.getToField().getText());
        });
    }

    @Test
    @DisplayName("TC16C-04 generating with both All items sends no filter")
    void generatesWithoutFilters() throws Exception {
        onEventThread(() -> {
            service.answer = P1;
            IU_OperationalReports screen = open();
            setPeriod(screen, "01/11/2026", "30/11/2026");
            generate(screen);
            assertEquals(1, service.calls);
            assertEquals(REQUESTER, service.requester);
            assertEquals(FROM, service.from);
            assertEquals(TO, service.to);
            assertNull(service.testTypeId);
            assertNull(service.room);
        });
    }

    @Test
    @DisplayName("TC16C-05 a selected test type and room are sent")
    void generatesWithFilters() throws Exception {
        onEventThread(() -> {
            service.answer = P1;
            IU_OperationalReports screen = open();
            screen.getTestTypeCombo().setSelectedIndex(1);
            screen.getRoomCombo().setSelectedIndex(2);
            generate(screen);
            assertEquals("T1", service.testTypeId);
            assertEquals("R2", service.room);
        });
    }

    @Test
    @DisplayName("TC16C-06 the summary shows the five figures in order")
    void showsTheSummary() throws Exception {
        onEventThread(() -> {
            service.answer = P1;
            IU_OperationalReports screen = open();
            generate(screen);
            JTable table = screen.getSummaryTable();
            assertEquals("Metric", table.getColumnName(0));
            assertEquals("Value", table.getColumnName(1));
            assertEquals(5, table.getRowCount());
            assertRow(table, 0, "Total occupancy rate", "62.5 %");
            assertRow(table, 1, "Average waiting time", "2.5 days");
            assertRow(table, 2, "Minimum waiting time", "1 days");
            assertRow(table, 3, "Maximum waiting time", "4 days");
            assertRow(table, 4, "Cancelled appointments", "2 (20.0 %)");
        });
    }

    @Test
    @DisplayName("TC16C-07 the room table shows one row per room")
    void showsTheRooms() throws Exception {
        onEventThread(() -> {
            service.answer = P1;
            IU_OperationalReports screen = open();
            generate(screen);
            JTable table = screen.getRoomTable();
            assertEquals("Room", table.getColumnName(0));
            assertEquals("Booked (min)", table.getColumnName(1));
            assertEquals("Offered (min)", table.getColumnName(2));
            assertEquals("Occupancy (%)", table.getColumnName(3));
            assertEquals(2, table.getRowCount());
            assertRoom(table, 0, "R1", "300", "400", "75.0 %");
            assertRoom(table, 1, "R2", "200", "400", "50.0 %");
        });
    }

    @Test
    @DisplayName("TC16C-08 unavailable figures show Not available")
    void showsNotAvailable() throws Exception {
        onEventThread(() -> {
            service.answer = NO_FIGURES;
            IU_OperationalReports screen = open();
            generate(screen);
            JTable table = screen.getSummaryTable();
            assertRow(table, 0, "Total occupancy rate", "Not available");
            assertRow(table, 1, "Average waiting time", "Not available");
            assertRow(table, 2, "Minimum waiting time", "Not available");
            assertRow(table, 3, "Maximum waiting time", "Not available");
            assertRow(table, 4, "Cancelled appointments", "1 (33.3 %)");
            assertRoom(screen.getRoomTable(), 0, "R1", "0", "0", "Not available");
        });
    }

    @Test
    @DisplayName("TC16C-09 an empty period shows the empty message without figures")
    void showsEmptyMessage() throws Exception {
        onEventThread(() -> {
            service.answer = P0;
            IU_OperationalReports screen = open();
            generate(screen);
            assertEquals(0, screen.getSummaryTable().getRowCount());
            assertEquals(0, screen.getRoomTable().getRowCount());
            assertEquals(EMPTY, screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC16C-10 a wrong date format is rejected before calling the service")
    void rejectsWrongDates() throws Exception {
        onEventThread(() -> {
            service.answer = P1;
            IU_OperationalReports screen = open();
            setPeriod(screen, "31-01-2026", "30/11/2026");
            generate(screen);
            assertEquals(BAD_DATES, screen.getStatusMessage());
            setPeriod(screen, "01/11/2026", "");
            generate(screen);
            assertEquals(BAD_DATES, screen.getStatusMessage());
            assertEquals(0, service.calls);
        });
    }

    @Test
    @DisplayName("TC16C-11 the text of the server for a reversed period is shown")
    void showsValidationText() throws Exception {
        onEventThread(() -> {
            service.invalid = new ValidationException(List.of(REVERSED));
            IU_OperationalReports screen = open();
            generate(screen);
            assertEquals(REVERSED, screen.getStatusMessage());
            assertEquals(0, screen.getSummaryTable().getRowCount());
            assertEquals(0, screen.getRoomTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC16C-12 a denied access disables the inputs and keeps Back enabled")
    void showsAccessDenied() throws Exception {
        onEventThread(() -> {
            service.denied = true;
            IU_OperationalReports screen = open();
            generate(screen);
            assertEquals(DENIED, screen.getStatusMessage());
            assertDisabledExceptBack(screen);
        });
    }

    @Test
    @DisplayName("TC16C-13 an unexpected error shows a generic message")
    void showsGenericMessage() throws Exception {
        onEventThread(() -> {
            service.failure = new IllegalStateException("boom");
            IU_OperationalReports screen = open();
            generate(screen);
            assertEquals(FAILED, screen.getStatusMessage());
            assertEquals(0, screen.getSummaryTable().getRowCount());
            assertEquals(0, screen.getRoomTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC16C-14 a denied read of the test types disables the screen")
    void deniedWhenLoadingTestTypes() throws Exception {
        onEventThread(() -> {
            parameters.deniedTypes = true;
            IU_OperationalReports screen = open();
            assertEquals(DENIED, screen.getStatusMessage());
            assertDisabledExceptBack(screen);
        });
    }

    @Test
    @DisplayName("TC16C-15 a denied read of the schedules disables the screen")
    void deniedWhenLoadingSchedules() throws Exception {
        onEventThread(() -> {
            parameters.deniedSchedules = true;
            IU_OperationalReports screen = open();
            assertEquals(DENIED, screen.getStatusMessage());
            assertDisabledExceptBack(screen);
        });
    }

    @Test
    @DisplayName("TC16C-16 a second report replaces the rows of the first one")
    void secondReportReplacesRows() throws Exception {
        onEventThread(() -> {
            service.answer = P1;
            IU_OperationalReports screen = open();
            generate(screen);
            service.answer = NO_FIGURES;
            generate(screen);
            assertEquals(5, screen.getSummaryTable().getRowCount());
            assertRow(screen.getSummaryTable(), 4, "Cancelled appointments", "1 (33.3 %)");
            assertEquals(1, screen.getRoomTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC16C-17 an error removes the rows of a good result")
    void errorClearsRows() throws Exception {
        onEventThread(() -> {
            service.answer = P1;
            IU_OperationalReports screen = open();
            generate(screen);
            assertEquals(5, screen.getSummaryTable().getRowCount());
            assertEquals(2, screen.getRoomTable().getRowCount());
            service.failure = new IllegalStateException("boom");
            generate(screen);
            assertEquals(0, screen.getSummaryTable().getRowCount());
            assertEquals(0, screen.getRoomTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC16C-18 Back runs its action once and is enabled in every state")
    void backIsAlwaysEnabled() throws Exception {
        onEventThread(() -> {
            IU_OperationalReports screen = open();
            assertTrue(button(screen, "Back").isEnabled());
            assertEquals(0, backs);
            button(screen, "Back").doClick(0);
            assertEquals(1, backs);
        });
    }

    /** Creates the screen and loads its filters, as {@code Main} does. */
    private IU_OperationalReports open() {
        IU_OperationalReports screen = new IU_OperationalReports(service, parameters.proxy(), REQUESTER,
                () -> backs++);
        screen.loadFilters();
        return screen;
    }

    private static void setPeriod(IU_OperationalReports screen, String from, String to) {
        screen.getFromField().setText(from);
        screen.getToField().setText(to);
    }

    private static void generate(IU_OperationalReports screen) {
        screen.onGenerateReport();
    }

    private static void assertRow(JTable table, int row, String metric, String value) {
        assertEquals(metric, table.getValueAt(row, 0));
        assertEquals(value, table.getValueAt(row, 1));
    }

    private static void assertRoom(JTable table, int row, String room, String booked, String offered,
            String occupancy) {
        assertEquals(room, table.getValueAt(row, 0));
        assertEquals(booked, table.getValueAt(row, 1));
        assertEquals(offered, table.getValueAt(row, 2));
        assertEquals(occupancy, table.getValueAt(row, 3));
    }

    private static void assertDisabledExceptBack(IU_OperationalReports screen) {
        assertFalse(button(screen, "Generate report").isEnabled());
        assertFalse(screen.getFromField().isEnabled());
        assertFalse(screen.getToField().isEnabled());
        assertFalse(screen.getTestTypeCombo().isEnabled());
        assertFalse(screen.getRoomCombo().isEnabled());
        assertTrue(button(screen, "Back").isEnabled());
    }

    private static void onEventThread(Runnable test) throws InterruptedException, InvocationTargetException {
        SwingUtilities.invokeAndWait(test);
    }

    private static TestType type(String id, String name) {
        return new TestType(id, name, "MR", "R1", 30, null, false, false, null, "P1", false, true);
    }

    private static Schedule schedule(String room, boolean active) {
        return new Schedule(room, Set.of(DayOfWeek.MONDAY), LocalTime.of(8, 0), LocalTime.of(14, 0), active);
    }

    private static JButton button(Container root, String text) {
        JButton found = findComponent(root, JButton.class, candidate -> text.equals(candidate.getText()));
        assertNotNull(found, "the screen needs a " + text + " button");
        return found;
    }

    private static <T extends Component> T findComponent(Container root, Class<T> type, Predicate<T> matcher) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && matcher.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T nested = findComponent(container, type, matcher);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    /** Hand-written fake of {@link IOperationalReportService}: it records the arguments and gives the answer. */
    private static final class FakeReportService implements IOperationalReportService {
        private int calls;
        private String requester;
        private LocalDate from;
        private LocalDate to;
        private String testTypeId;
        private String room;
        private OperationalReport answer = P0;
        private boolean denied;
        private ValidationException invalid;
        private RuntimeException failure;

        @Override
        public OperationalReport generateOperationalReport(String requester, LocalDate fromDate, LocalDate toDate,
                String testTypeId, String room) throws AccessDeniedException, ValidationException {
            calls++;
            this.requester = requester;
            this.from = fromDate;
            this.to = toDate;
            this.testTypeId = testTypeId;
            this.room = room;
            if (denied) {
                throw new AccessDeniedException(requester);
            }
            if (invalid != null) {
                throw invalid;
            }
            if (failure != null) {
                throw failure;
            }
            return answer;
        }
    }

    /** Fake of {@link ISystemParameterService}: only the test types and the schedules are answered. */
    private static final class FakeParameters {
        private boolean deniedTypes;
        private boolean deniedSchedules;

        ISystemParameterService proxy() {
            return (ISystemParameterService) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] {ISystemParameterService.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "getTestTypes":
                                if (deniedTypes) {
                                    throw new AccessDeniedException((String) args[0]);
                                }
                                return new ArrayList<>(List.of(T1, T2));
                            case "getSchedules":
                                if (deniedSchedules) {
                                    throw new AccessDeniedException((String) args[0]);
                                }
                                return new ArrayList<>(List.of(schedule("R2", true), schedule("R1", true),
                                        schedule("R1", true), schedule("R3", false)));
                            default:
                                throw new UnsupportedOperationException(method.getName());
                        }
                    });
        }
    }
}
