package es.uclm.esi.iso2.client.statistics.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IOwnMetricsService;
import es.uclm.esi.iso2.common.statistics.domain.OwnMetricsReport;
import es.uclm.esi.iso2.common.statistics.domain.WaitingTimeSummary;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the screen {@code IU_OwnMetrics}, written from {@code UC11-client-test-design.md} (TC11C-01 to TC11C-15)
 * before the screen exists. They run on the Swing event thread without opening a window. The screen gives
 * {@code getTestTypeCombo()}, {@code getFromField()}, {@code getToField()}, {@code getMetricsTable()} and
 * {@code getStatusMessage()} to read it.
 */
class IU_OwnMetricsTest {
    private static final String REQUESTER = "physician";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String EMPTY = "No orders found in the selected period.";
    private static final String BAD_DATES = "Enter valid dates in dd/MM/yyyy format.";
    private static final String DENIED = "You do not have permission to consult own order metrics.";
    private static final String FAILED = "The metrics could not be loaded.";
    private static final String REVERSED = "The end date cannot be before the start date.";

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);
    private static final TestType T1 = type("T1", "MRI");
    private static final TestType T2 = type("T2", "X-Ray");
    private static final OwnMetricsReport R1 = new OwnMetricsReport(FROM, TO, null, 3,
            new WaitingTimeSummary(2, 2.5, 1L, 4L), 90L, 360L, 25.0, 2, 1, 50.0);
    private static final OwnMetricsReport R0 = new OwnMetricsReport(FROM, TO, null, 0,
            new WaitingTimeSummary(0, null, null, null), 0L, 0L, null, 0, 0, null);
    private static final OwnMetricsReport NO_FIGURES = new OwnMetricsReport(FROM, TO, null, 2,
            new WaitingTimeSummary(0, null, null, null), 0L, 0L, null, 0, 0, null);

    private final FakeMetricsService service = new FakeMetricsService();
    private final FakeParameters parameters = new FakeParameters();
    private int backs;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC11C-01 the combo lists All test types and the configured types")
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
    @DisplayName("TC11C-02 the period is the last 30 days by default")
    void defaultPeriod() throws Exception {
        onEventThread(() -> {
            IU_OwnMetrics screen = open();
            LocalDate today = LocalDate.now();
            assertEquals(today.minusDays(30).format(DATE), screen.getFromField().getText());
            assertEquals(today.format(DATE), screen.getToField().getText());
        });
    }

    @Test
    @DisplayName("TC11C-03 calculating with All test types sends no test type")
    void calculatesForAllTypes() throws Exception {
        onEventThread(() -> {
            service.answer = R1;
            IU_OwnMetrics screen = open();
            setPeriod(screen, "01/11/2026", "30/11/2026");
            calculate(screen);
            assertEquals(1, service.calls);
            assertEquals(REQUESTER, service.requester);
            assertEquals(FROM, service.from);
            assertEquals(TO, service.to);
            assertNull(service.testTypeId);
        });
    }

    @Test
    @DisplayName("TC11C-04 a selected test type is sent by its id")
    void calculatesForOneType() throws Exception {
        onEventThread(() -> {
            service.answer = R1;
            IU_OwnMetrics screen = open();
            screen.getTestTypeCombo().setSelectedIndex(1);
            calculate(screen);
            assertEquals("T1", service.testTypeId);
        });
    }

    @Test
    @DisplayName("TC11C-05 the table shows the six metrics in order")
    void showsTheMetrics() throws Exception {
        onEventThread(() -> {
            service.answer = R1;
            IU_OwnMetrics screen = open();
            calculate(screen);
            JTable table = screen.getMetricsTable();
            assertEquals("Metric", table.getColumnName(0));
            assertEquals("Value", table.getColumnName(1));
            assertEquals(6, table.getRowCount());
            assertRow(table, 0, "Orders in period", "3");
            assertRow(table, 1, "Average waiting time", "2.5 days");
            assertRow(table, 2, "Minimum waiting time", "1 days");
            assertRow(table, 3, "Maximum waiting time", "4 days");
            assertRow(table, 4, "Resource utilisation", "25.0 %");
            assertRow(table, 5, "Follow-up adherence", "50.0 %");
        });
    }

    @Test
    @DisplayName("TC11C-06 unavailable figures show Not available")
    void showsNotAvailable() throws Exception {
        onEventThread(() -> {
            service.answer = NO_FIGURES;
            IU_OwnMetrics screen = open();
            calculate(screen);
            JTable table = screen.getMetricsTable();
            assertRow(table, 0, "Orders in period", "2");
            for (int row = 1; row < 6; row++) {
                assertEquals("Not available", table.getValueAt(row, 1));
            }
        });
    }

    @Test
    @DisplayName("TC11C-07 an empty period shows the empty message without figures")
    void showsEmptyMessage() throws Exception {
        onEventThread(() -> {
            service.answer = R0;
            IU_OwnMetrics screen = open();
            calculate(screen);
            assertEquals(0, screen.getMetricsTable().getRowCount());
            assertEquals(EMPTY, screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC11C-08 a wrong date format is rejected before calling the service")
    void rejectsWrongDates() throws Exception {
        onEventThread(() -> {
            service.answer = R1;
            IU_OwnMetrics screen = open();
            setPeriod(screen, "31-01-2026", "30/11/2026");
            calculate(screen);
            assertEquals(BAD_DATES, screen.getStatusMessage());
            setPeriod(screen, "01/11/2026", "");
            calculate(screen);
            assertEquals(BAD_DATES, screen.getStatusMessage());
            assertEquals(0, service.calls);
        });
    }

    @Test
    @DisplayName("TC11C-09 the text of the server for a reversed period is shown")
    void showsValidationText() throws Exception {
        onEventThread(() -> {
            service.invalid = new ValidationException(List.of(REVERSED));
            IU_OwnMetrics screen = open();
            calculate(screen);
            assertEquals(REVERSED, screen.getStatusMessage());
            assertEquals(0, screen.getMetricsTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC11C-10 a denied access disables the inputs and keeps Back enabled")
    void showsAccessDenied() throws Exception {
        onEventThread(() -> {
            service.denied = true;
            IU_OwnMetrics screen = open();
            calculate(screen);
            assertEquals(DENIED, screen.getStatusMessage());
            assertFalse(button(screen, "Calculate").isEnabled());
            assertFalse(screen.getFromField().isEnabled());
            assertFalse(screen.getToField().isEnabled());
            assertFalse(screen.getTestTypeCombo().isEnabled());
            assertTrue(button(screen, "Back").isEnabled());
        });
    }

    @Test
    @DisplayName("TC11C-11 an unexpected error shows a generic message")
    void showsGenericMessage() throws Exception {
        onEventThread(() -> {
            service.failure = new IllegalStateException("boom");
            IU_OwnMetrics screen = open();
            calculate(screen);
            assertEquals(FAILED, screen.getStatusMessage());
            assertEquals(0, screen.getMetricsTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC11C-12 a denied read of the test types disables the screen")
    void deniedWhenLoadingFilters() throws Exception {
        onEventThread(() -> {
            parameters.denied = true;
            IU_OwnMetrics screen = open();
            assertEquals(DENIED, screen.getStatusMessage());
            assertFalse(button(screen, "Calculate").isEnabled());
            assertTrue(button(screen, "Back").isEnabled());
        });
    }

    @Test
    @DisplayName("TC11C-13 a second calculation replaces the rows of the first one")
    void secondCalculationReplacesRows() throws Exception {
        onEventThread(() -> {
            service.answer = R1;
            IU_OwnMetrics screen = open();
            calculate(screen);
            service.answer = NO_FIGURES;
            calculate(screen);
            assertEquals(6, screen.getMetricsTable().getRowCount());
            assertRow(screen.getMetricsTable(), 0, "Orders in period", "2");
        });
    }

    @Test
    @DisplayName("TC11C-14 an error removes the rows of a good result")
    void errorClearsRows() throws Exception {
        onEventThread(() -> {
            service.answer = R1;
            IU_OwnMetrics screen = open();
            calculate(screen);
            assertEquals(6, screen.getMetricsTable().getRowCount());
            service.failure = new IllegalStateException("boom");
            calculate(screen);
            assertEquals(0, screen.getMetricsTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC11C-15 Back runs its action once and is enabled in every state")
    void backIsAlwaysEnabled() throws Exception {
        onEventThread(() -> {
            IU_OwnMetrics screen = open();
            assertTrue(button(screen, "Back").isEnabled());
            assertEquals(0, backs);
            button(screen, "Back").doClick(0);
            assertEquals(1, backs);
        });
    }

    /** Creates the screen and loads its filters, as {@code Main} does. */
    private IU_OwnMetrics open() {
        IU_OwnMetrics screen = new IU_OwnMetrics(service, parameters.proxy(), REQUESTER, () -> backs++);
        screen.loadFilters();
        return screen;
    }

    private static void setPeriod(IU_OwnMetrics screen, String from, String to) {
        screen.getFromField().setText(from);
        screen.getToField().setText(to);
    }

    private static void calculate(IU_OwnMetrics screen) {
        screen.onCalculateMetrics();
    }

    private static void assertRow(JTable table, int row, String metric, String value) {
        assertEquals(metric, table.getValueAt(row, 0));
        assertEquals(value, table.getValueAt(row, 1));
    }

    private static void onEventThread(Runnable test) throws InterruptedException, InvocationTargetException {
        SwingUtilities.invokeAndWait(test);
    }

    private static TestType type(String id, String name) {
        return new TestType(id, name, "MR", "R1", 30, null, false, false, null, "P1", false, true);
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

    /** Hand-written fake of {@link IOwnMetricsService}: it records the arguments and gives the scripted answer. */
    private static final class FakeMetricsService implements IOwnMetricsService {
        private int calls;
        private String requester;
        private LocalDate from;
        private LocalDate to;
        private String testTypeId;
        private OwnMetricsReport answer = R0;
        private boolean denied;
        private ValidationException invalid;
        private RuntimeException failure;

        @Override
        public OwnMetricsReport getOwnMetrics(String requester, LocalDate fromDate, LocalDate toDate,
                String testTypeId) throws AccessDeniedException, ValidationException {
            calls++;
            this.requester = requester;
            this.from = fromDate;
            this.to = toDate;
            this.testTypeId = testTypeId;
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

    /** Fake of {@link ISystemParameterService}: only the list of test types is answered. */
    private static final class FakeParameters {
        private boolean denied;

        ISystemParameterService proxy() {
            return (ISystemParameterService) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] {ISystemParameterService.class}, (proxy, method, args) -> {
                        if (!"getTestTypes".equals(method.getName())) {
                            throw new UnsupportedOperationException(method.getName());
                        }
                        if (denied) {
                            throw new AccessDeniedException((String) args[0]);
                        }
                        return new ArrayList<>(List.of(T1, T2));
                    });
        }
    }
}
