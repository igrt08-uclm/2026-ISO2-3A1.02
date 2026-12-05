package es.uclm.esi.iso2.client.statistics.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.statistics.contracts.IGlobalStatisticsService;
import es.uclm.esi.iso2.common.statistics.domain.GlobalStatisticsReport;
import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.InvocationTargetException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the screen {@code IU_GlobalStatistics}, written from {@code UC21-client-test-design.md} (TC21C-01 to
 * TC21C-15) before the screen exists. They run on the Swing event thread without opening a window. The screen gives
 * {@code getFromField()}, {@code getToField()}, {@code getMetricsTable()}, {@code getStatusTable()},
 * {@code getRoleTable()}, {@code getTypeTable()} and {@code getStatusMessage()} to read it.
 */
class IU_GlobalStatisticsTest {
    private static final String REQUESTER = "admin";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String NO_ACTIVITY = "No activity was recorded in the selected period.";
    private static final String BAD_DATES = "Enter valid dates in dd/MM/yyyy format.";
    private static final String DENIED = "You do not have permission to generate global statistics.";
    private static final String FAILED = "The global statistics could not be generated.";
    private static final String REVERSED = "The end date cannot be before the start date.";

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);
    private static final GlobalStatisticsReport G1 = new GlobalStatisticsReport(FROM, TO, 120, 30, 15,
            statuses(5, 2, 3, 4), 4, 3, 20, 2, counts("ADMIN", 12, "PHYSICIAN", 8),
            counts("LOGIN_OK", 20, "LOGIN_FAILED", 2));
    private static final GlobalStatisticsReport G0 = new GlobalStatisticsReport(FROM, TO, 120, 30, 0,
            statuses(0, 0, 0, 0), 0, 0, 0, 0, Map.of(), Map.of());

    private final FakeStatisticsService service = new FakeStatisticsService();
    private int backs;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC21C-01 the period is the last 30 days by default and nothing is read")
    void defaultPeriod() throws Exception {
        onEventThread(() -> {
            IU_GlobalStatistics screen = open();
            LocalDate today = LocalDate.now();
            assertEquals(today.minusDays(30).format(DATE), screen.getFromField().getText());
            assertEquals(today.format(DATE), screen.getToField().getText());
            assertEquals(0, service.calls);
        });
    }

    @Test
    @DisplayName("TC21C-02 generating sends the requester and the period")
    void generatesForThePeriod() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            setPeriod(screen, "01/11/2026", "30/11/2026");
            generate(screen);
            assertEquals(1, service.calls);
            assertEquals(REQUESTER, service.requester);
            assertEquals(FROM, service.from);
            assertEquals(TO, service.to);
        });
    }

    @Test
    @DisplayName("TC21C-03 the metric table shows the seven figures in order")
    void showsTheMetrics() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            generate(screen);
            JTable table = screen.getMetricsTable();
            assertEquals("Metric", table.getColumnName(0));
            assertEquals("Value", table.getColumnName(1));
            assertEquals(7, table.getRowCount());
            assertRow(table, 0, "Active patients (current)", "120");
            assertRow(table, 1, "Inactive patients (current)", "30");
            assertRow(table, 2, "Orders created", "15");
            assertRow(table, 3, "Procedures performed", "4");
            assertRow(table, 4, "Reports validated", "3");
            assertRow(table, 5, "Logins", "20");
            assertRow(table, 6, "Failed logins", "2");
        });
    }

    @Test
    @DisplayName("TC21C-04 the table of appointments shows every status in order")
    void showsTheStatuses() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            generate(screen);
            JTable table = screen.getStatusTable();
            assertEquals("Status", table.getColumnName(0));
            assertEquals("Count", table.getColumnName(1));
            assertEquals(4, table.getRowCount());
            assertRow(table, 0, "Booked", "5");
            assertRow(table, 1, "Rescheduled", "2");
            assertRow(table, 2, "Cancelled", "3");
            assertRow(table, 3, "Executed", "4");
        });
    }

    @Test
    @DisplayName("TC21C-05 the table of actions by role keeps the order of the report")
    void showsTheRoles() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            generate(screen);
            JTable table = screen.getRoleTable();
            assertEquals("Role", table.getColumnName(0));
            assertEquals("Actions", table.getColumnName(1));
            assertEquals(2, table.getRowCount());
            assertRow(table, 0, "ADMIN", "12");
            assertRow(table, 1, "PHYSICIAN", "8");
        });
    }

    @Test
    @DisplayName("TC21C-06 the table of actions by type keeps the order of the report")
    void showsTheTypes() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            generate(screen);
            JTable table = screen.getTypeTable();
            assertEquals("Action", table.getColumnName(0));
            assertEquals("Count", table.getColumnName(1));
            assertEquals(2, table.getRowCount());
            assertRow(table, 0, "LOGIN_OK", "20");
            assertRow(table, 1, "LOGIN_FAILED", "2");
        });
    }

    @Test
    @DisplayName("TC21C-07 a period with activity shows no message")
    void showsNoMessageWithActivity() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            generate(screen);
            assertEquals(" ", screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC21C-08 a period without activity shows the message and the zeros")
    void showsZerosWithoutActivity() throws Exception {
        onEventThread(() -> {
            service.answer = G0;
            IU_GlobalStatistics screen = open();
            generate(screen);
            assertEquals(NO_ACTIVITY, screen.getStatusMessage());
            assertEquals(7, screen.getMetricsTable().getRowCount());
            assertRow(screen.getMetricsTable(), 0, "Active patients (current)", "120");
            assertRow(screen.getMetricsTable(), 1, "Inactive patients (current)", "30");
            assertRow(screen.getMetricsTable(), 2, "Orders created", "0");
            assertEquals(4, screen.getStatusTable().getRowCount());
            for (int row = 0; row < 4; row++) {
                assertEquals("0", screen.getStatusTable().getValueAt(row, 1));
            }
            assertEquals(0, screen.getRoleTable().getRowCount());
            assertEquals(0, screen.getTypeTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC21C-09 a wrong date format is rejected before calling the service")
    void rejectsWrongDates() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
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
    @DisplayName("TC21C-10 the text of the server for a reversed period is shown")
    void showsValidationText() throws Exception {
        onEventThread(() -> {
            service.invalid = new ValidationException(List.of(REVERSED));
            IU_GlobalStatistics screen = open();
            generate(screen);
            assertEquals(REVERSED, screen.getStatusMessage());
            assertAllEmpty(screen);
        });
    }

    @Test
    @DisplayName("TC21C-11 a denied access disables the inputs and keeps Back enabled")
    void showsAccessDenied() throws Exception {
        onEventThread(() -> {
            service.denied = true;
            IU_GlobalStatistics screen = open();
            generate(screen);
            assertEquals(DENIED, screen.getStatusMessage());
            assertFalse(button(screen, "Generate statistics").isEnabled());
            assertFalse(screen.getFromField().isEnabled());
            assertFalse(screen.getToField().isEnabled());
            assertTrue(button(screen, "Back").isEnabled());
        });
    }

    @Test
    @DisplayName("TC21C-12 an unexpected error shows a generic message")
    void showsGenericMessage() throws Exception {
        onEventThread(() -> {
            service.failure = new IllegalStateException("boom");
            IU_GlobalStatistics screen = open();
            generate(screen);
            assertEquals(FAILED, screen.getStatusMessage());
            assertAllEmpty(screen);
        });
    }

    @Test
    @DisplayName("TC21C-13 a second report replaces the rows of the first one")
    void secondReportReplacesRows() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            generate(screen);
            service.answer = G0;
            generate(screen);
            assertEquals(7, screen.getMetricsTable().getRowCount());
            assertRow(screen.getMetricsTable(), 2, "Orders created", "0");
            assertEquals(4, screen.getStatusTable().getRowCount());
            assertEquals(0, screen.getRoleTable().getRowCount());
            assertEquals(0, screen.getTypeTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC21C-14 an error removes the rows of a good result")
    void errorClearsRows() throws Exception {
        onEventThread(() -> {
            service.answer = G1;
            IU_GlobalStatistics screen = open();
            generate(screen);
            assertEquals(7, screen.getMetricsTable().getRowCount());
            service.failure = new IllegalStateException("boom");
            generate(screen);
            assertAllEmpty(screen);
        });
    }

    @Test
    @DisplayName("TC21C-15 Back runs its action once and is enabled in every state")
    void backIsAlwaysEnabled() throws Exception {
        onEventThread(() -> {
            IU_GlobalStatistics screen = open();
            assertTrue(button(screen, "Back").isEnabled());
            assertEquals(0, backs);
            button(screen, "Back").doClick(0);
            assertEquals(1, backs);
        });
    }

    private IU_GlobalStatistics open() {
        return new IU_GlobalStatistics(service, REQUESTER, () -> backs++);
    }

    private static void setPeriod(IU_GlobalStatistics screen, String from, String to) {
        screen.getFromField().setText(from);
        screen.getToField().setText(to);
    }

    private static void generate(IU_GlobalStatistics screen) {
        screen.onGenerateStatistics();
    }

    private static void assertRow(JTable table, int row, String first, String second) {
        assertEquals(first, table.getValueAt(row, 0));
        assertEquals(second, table.getValueAt(row, 1));
    }

    private static void assertAllEmpty(IU_GlobalStatistics screen) {
        assertEquals(0, screen.getMetricsTable().getRowCount());
        assertEquals(0, screen.getStatusTable().getRowCount());
        assertEquals(0, screen.getRoleTable().getRowCount());
        assertEquals(0, screen.getTypeTable().getRowCount());
    }

    private static Map<AppointmentStatus, Integer> statuses(int booked, int rescheduled, int cancelled,
            int executed) {
        Map<AppointmentStatus, Integer> counts = new LinkedHashMap<>();
        counts.put(AppointmentStatus.BOOKED, booked);
        counts.put(AppointmentStatus.RESCHEDULED, rescheduled);
        counts.put(AppointmentStatus.CANCELLED, cancelled);
        counts.put(AppointmentStatus.EXECUTED, executed);
        return counts;
    }

    private static Map<String, Integer> counts(String first, int firstCount, String second, int secondCount) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put(first, firstCount);
        counts.put(second, secondCount);
        return counts;
    }

    private static void onEventThread(Runnable test) throws InterruptedException, InvocationTargetException {
        SwingUtilities.invokeAndWait(test);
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

    /** Hand-written fake of {@link IGlobalStatisticsService}: it records the arguments and gives the answer. */
    private static final class FakeStatisticsService implements IGlobalStatisticsService {
        private int calls;
        private String requester;
        private LocalDate from;
        private LocalDate to;
        private GlobalStatisticsReport answer = G0;
        private boolean denied;
        private ValidationException invalid;
        private RuntimeException failure;

        @Override
        public GlobalStatisticsReport generateGlobalStatistics(String requester, LocalDate fromDate,
                LocalDate toDate) throws AccessDeniedException, ValidationException {
            calls++;
            this.requester = requester;
            this.from = fromDate;
            this.to = toDate;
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
}
