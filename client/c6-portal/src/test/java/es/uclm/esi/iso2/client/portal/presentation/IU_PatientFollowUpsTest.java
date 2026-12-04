package es.uclm.esi.iso2.client.portal.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.portal.contracts.IPatientFollowUpService;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpNeedView;
import es.uclm.esi.iso2.common.portal.domain.PatientFollowUpView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Exercises the UC05 patient follow-ups and clinical guidelines panel on the Swing EDT without opening a window. */
class IU_PatientFollowUpsTest {
    private static final String REQUESTER = "patient1";
    private static final String DENIED = "Access denied: you do not have permission to use the patient portal.";
    private static final String NO_FOLLOW_UPS = "No follow-ups.";
    private static final String NO_NEEDS = "No open scheduling needs.";
    private static final String NO_GUIDELINES = "No clinical guidelines are available for this test type.";
    private static final String TYPE_UNAVAILABLE = "Test type unavailable.";
    private static final String LOAD_FAILED = "The follow-ups could not be loaded.";
    private static final String GUIDELINES_FAILED = "The clinical guidelines could not be loaded.";

    private static final PatientFollowUpView F1 = new PatientFollowUpView("ORD-0001", "TT-01", "Chest X-Ray", 6,
            List.of(new PatientFollowUpNeedView(LocalDate.of(2026, 12, 1), true),
                    new PatientFollowUpNeedView(LocalDate.of(2026, 12, 15), false)));
    private static final PatientFollowUpView F2 = new PatientFollowUpView("ORD-0002", "TT-02", "MRI Brain", 12,
            List.of());
    private static final PatientFollowUpView F3 = new PatientFollowUpView("ORD-0003", "TT-03", "Abdominal Ultrasound",
            3, List.of(new PatientFollowUpNeedView(LocalDate.of(2026, 11, 30), false)));
    private static final PatientFollowUpView F4 = new PatientFollowUpView("ORD-0004", "", "Unknown Exam", 6,
            List.of(new PatientFollowUpNeedView(LocalDate.of(2026, 12, 20), true)));
    private static final PatientFollowUpView F5 = new PatientFollowUpView("ORD-0005", "TT-9999", "Retired Exam", 6,
            List.of(new PatientFollowUpNeedView(LocalDate.of(2026, 12, 22), false)));
    private static final PatientFollowUpView F6 = new PatientFollowUpView("ORD-0006", "TT-06", "", 9, List.of());

    private final FakePatientFollowUpService service = new FakePatientFollowUpService();
    private int backs;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC05C-01 loads follow-ups in service order")
    void loadsFollowUpsInServiceOrder() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1, F2);

            IU_PatientFollowUps screen = open();

            JTable table = screen.getFollowUpsTable();
            assertEquals(List.of("getMyFollowUps:" + REQUESTER), service.calls);
            assertNotNull(findComponent(screen, JLabel.class, label -> "My Follow-ups".equals(label.getText())));
            assertEquals(2, table.getColumnCount());
            assertEquals("Test type", table.getColumnName(0));
            assertEquals("Recurrence interval (months)", table.getColumnName(1));
            assertEquals(ListSelectionModel.SINGLE_SELECTION, table.getSelectionModel().getSelectionMode());
            assertEquals(2, table.getRowCount());
            assertEquals(-1, table.getSelectedRow());
            assertEquals("Chest X-Ray", table.getValueAt(0, 0));
            assertEquals(6, table.getValueAt(0, 1));
            assertEquals("MRI Brain", table.getValueAt(1, 0));
            assertEquals(12, table.getValueAt(1, 1));
            assertFalse(table.isCellEditable(0, 0));
            assertFalse(table.isCellEditable(0, 1));
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-02 shows empty state when patient has no follow-ups")
    void showsEmptyStateWhenPatientHasNoFollowUps() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of();

            IU_PatientFollowUps screen = open();

            assertEquals(List.of("getMyFollowUps:" + REQUESTER), service.calls);
            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertEquals(NO_FOLLOW_UPS, screen.getStatusMessage());
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-03 clears screen and keeps Back enabled on denied load")
    void clearsScreenAndKeepsBackEnabledOnDeniedLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");
            service.loadError = new AccessDeniedException(REQUESTER);

            screen.loadData();

            assertTrue(screen.getStatusMessage().contains(DENIED));
            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-04 shows validation error on load")
    void showsValidationErrorOnLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");
            service.calls.clear();
            service.loadError = new ValidationException(List.of("No patient record is linked to this user account"));

            screen.loadData();

            assertEquals(List.of("getMyFollowUps:" + REQUESTER), service.calls);
            assertTrue(screen.getStatusMessage().contains("No patient record is linked to this user account"));
            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-05 shows error on unexpected load failure")
    void showsErrorOnUnexpectedLoadFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");
            service.calls.clear();
            service.loadError = new RuntimeException("Offline");

            screen.loadData();

            assertEquals(List.of("getMyFollowUps:" + REQUESTER), service.calls);
            assertTrue(screen.getStatusMessage().contains(LOAD_FAILED));
            assertFalse(screen.getStatusMessage().contains("Offline"));
            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-06 recovers from denied load when subsequent load returns follow-ups")
    void recoversFromDeniedLoadWhenSubsequentLoadReturnsFollowUps() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadError = new AccessDeniedException(REQUESTER);
            IU_PatientFollowUps screen = open();
            service.loadError = null;
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("Annual protocol"));

            screen.loadData();
            screen.onSelectFollowUp("ORD-0001");

            assertFalse(screen.getStatusMessage().contains(DENIED));
            assertEquals(1, screen.getFollowUpsTable().getRowCount());
            assertEquals(2, screen.getNeedsTable().getRowCount());
            assertEquals("Annual protocol", screen.getGuidelinesText());
        });
    }

    @Test
    @DisplayName("TC05C-07 recovers from denied load when subsequent load is empty")
    void recoversFromDeniedLoadWhenSubsequentLoadIsEmpty() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadError = new AccessDeniedException(REQUESTER);
            IU_PatientFollowUps screen = open();
            service.loadError = null;
            service.followUps = List.of();

            screen.loadData();

            assertFalse(screen.getStatusMessage().contains(DENIED));
            assertEquals(NO_FOLLOW_UPS, screen.getStatusMessage());
            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-08 shows open needs and clinical guidelines for selected follow-up")
    void showsOpenNeedsAndClinicalGuidelinesForSelectedFollowUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1, F2);
            service.guidelines.put("TT-01", Optional.of("Annual chest X-ray protocol."));
            IU_PatientFollowUps screen = open();
            service.calls.clear();

            screen.onSelectFollowUp("ORD-0001");

            JTable needs = screen.getNeedsTable();
            assertEquals(List.of("getClinicalGuidelines:" + REQUESTER + ":TT-01"), service.calls);
            assertEquals(2, needs.getColumnCount());
            assertEquals("Due date", needs.getColumnName(0));
            assertEquals("Status", needs.getColumnName(1));
            assertEquals(2, needs.getRowCount());
            assertEquals("01/12/2026", needs.getValueAt(0, 0));
            assertEquals("Booked", needs.getValueAt(0, 1));
            assertEquals("15/12/2026", needs.getValueAt(1, 0));
            assertEquals("Pending", needs.getValueAt(1, 1));
            assertFalse(needs.isCellEditable(0, 0));
            assertNotNull(findComponent(screen, JLabel.class, label -> "Clinical guidelines".equals(label.getText())));
            assertEquals("Annual chest X-ray protocol.", screen.getGuidelinesText());
        });
    }

    @Test
    @DisplayName("TC05C-09 shows no open needs message while loading guidelines")
    void showsNoOpenNeedsMessageWhileLoadingGuidelines() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F2);
            service.guidelines.put("TT-02", Optional.of("Brain MRI follow-up protocol."));
            IU_PatientFollowUps screen = open();
            service.calls.clear();

            screen.onSelectFollowUp("ORD-0002");

            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertNotNull(findComponent(screen, JLabel.class, label -> NO_NEEDS.equals(label.getText())));
            assertEquals(List.of("getClinicalGuidelines:" + REQUESTER + ":TT-02"), service.calls);
            assertEquals("Brain MRI follow-up protocol.", screen.getGuidelinesText());
        });
    }

    @Test
    @DisplayName("TC05C-10 replaces previous needs and guidelines when switching selection")
    void replacesPreviousNeedsAndGuidelinesWhenSwitchingSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1, F3);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            service.guidelines.put("TT-03", Optional.of("Protocol 3"));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");
            service.calls.clear();

            screen.onSelectFollowUp("ORD-0003");

            JTable needs = screen.getNeedsTable();
            assertEquals(List.of("getClinicalGuidelines:" + REQUESTER + ":TT-03"), service.calls);
            assertEquals(1, needs.getRowCount());
            assertEquals("30/11/2026", needs.getValueAt(0, 0));
            assertEquals("Pending", needs.getValueAt(0, 1));
            assertEquals("Protocol 3", screen.getGuidelinesText());
        });
    }

    @Test
    @DisplayName("TC05C-11 clears previous details when switching to order without needs or guidelines")
    void clearsPreviousDetailsWhenSwitchingToOrderWithoutNeedsOrGuidelines() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1, F2);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            service.guidelines.put("TT-02", Optional.empty());
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");

            screen.onSelectFollowUp("ORD-0002");

            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertNotNull(findComponent(screen, JLabel.class, label -> NO_NEEDS.equals(label.getText())));
            assertEquals(NO_GUIDELINES, screen.getGuidelinesText());
        });
    }

    @Test
    @DisplayName("TC05C-12 clears previous selection details on reload")
    void clearsPreviousSelectionDetailsOnReload() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");
            service.calls.clear();
            service.followUps = List.of(F3);

            screen.loadData();

            assertEquals(List.of("getMyFollowUps:" + REQUESTER), service.calls);
            assertEquals(1, screen.getFollowUpsTable().getRowCount());
            assertEquals("Abdominal Ultrasound", screen.getFollowUpsTable().getValueAt(0, 0));
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
        });
    }

    @Test
    @DisplayName("TC05C-13 shows no guidelines message when optional is empty")
    void showsNoGuidelinesMessageWhenOptionalIsEmpty() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.empty());
            IU_PatientFollowUps screen = open();

            screen.onSelectFollowUp("ORD-0001");

            assertEquals(NO_GUIDELINES, screen.getGuidelinesText());
            assertEquals(2, screen.getNeedsTable().getRowCount());
            assertEquals("Booked", screen.getNeedsTable().getValueAt(0, 1));
            assertEquals("Pending", screen.getNeedsTable().getValueAt(1, 1));
        });
    }

    @Test
    @DisplayName("TC05C-14 shows no guidelines message when guideline text is blank")
    void showsNoGuidelinesMessageWhenGuidelineTextIsBlank() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("   "));
            IU_PatientFollowUps screen = open();

            screen.onSelectFollowUp("ORD-0001");

            assertEquals(NO_GUIDELINES, screen.getGuidelinesText());
            assertEquals(2, screen.getNeedsTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC05C-15 shows test type unavailable and keeps schedule on blank test type id")
    void showsTestTypeUnavailableAndKeepsScheduleOnBlankTestTypeId() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F4);
            service.guidelineErrors.put("", new ValidationException(List.of("The test type is required")));
            IU_PatientFollowUps screen = open();

            screen.onSelectFollowUp("ORD-0004");

            assertEquals(TYPE_UNAVAILABLE, screen.getGuidelinesText());
            assertEquals(1, screen.getNeedsTable().getRowCount());
            assertEquals("20/12/2026", screen.getNeedsTable().getValueAt(0, 0));
            assertEquals("Booked", screen.getNeedsTable().getValueAt(0, 1));
        });
    }

    @Test
    @DisplayName("TC05C-16 shows test type unavailable and keeps schedule on unknown test type id")
    void showsTestTypeUnavailableAndKeepsScheduleOnUnknownTestTypeId() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F5);
            service.guidelineErrors.put("TT-9999",
                    new ValidationException(List.of("There is no test type with the id TT-9999")));
            IU_PatientFollowUps screen = open();

            screen.onSelectFollowUp("ORD-0005");

            assertEquals(TYPE_UNAVAILABLE, screen.getGuidelinesText());
            assertEquals(1, screen.getNeedsTable().getRowCount());
            assertEquals("22/12/2026", screen.getNeedsTable().getValueAt(0, 0));
            assertEquals("Pending", screen.getNeedsTable().getValueAt(0, 1));
        });
    }

    @Test
    @DisplayName("TC05C-17 keeps schedule visible on unexpected guideline error")
    void keepsScheduleVisibleOnUnexpectedGuidelineError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelineErrors.put("TT-01", new RuntimeException("Offline"));
            IU_PatientFollowUps screen = open();

            screen.onSelectFollowUp("ORD-0001");

            assertEquals(GUIDELINES_FAILED, screen.getGuidelinesText());
            assertEquals(2, screen.getNeedsTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC05C-18 clears previous guidelines and keeps new schedule when guideline lookup fails")
    void clearsPreviousGuidelinesAndKeepsNewScheduleWhenGuidelineLookupFails() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1, F5);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            service.guidelineErrors.put("TT-9999",
                    new ValidationException(List.of("There is no test type with the id TT-9999")));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");

            screen.onSelectFollowUp("ORD-0005");

            assertEquals(TYPE_UNAVAILABLE, screen.getGuidelinesText());
            assertEquals(1, screen.getNeedsTable().getRowCount());
            assertEquals("22/12/2026", screen.getNeedsTable().getValueAt(0, 0));
            assertEquals("Pending", screen.getNeedsTable().getValueAt(0, 1));
        });
    }

    @Test
    @DisplayName("TC05C-19 shows access denied when guideline lookup is denied")
    void showsAccessDeniedWhenGuidelineLookupIsDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelineErrors.put("TT-01", new AccessDeniedException(REQUESTER));
            IU_PatientFollowUps screen = open();

            screen.onSelectFollowUp("ORD-0001");

            assertTrue(screen.getStatusMessage().contains(DENIED));
            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-20 runs back callback in normal state")
    void runsBackCallbackInNormalState() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            IU_PatientFollowUps screen = open();
            service.calls.clear();

            backButton(screen).doClick(0);

            assertEquals(1, backs);
            assertTrue(service.calls.isEmpty());
        });
    }

    @Test
    @DisplayName("TC05C-21 runs back callback when access is denied")
    void runsBackCallbackWhenAccessIsDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadError = new AccessDeniedException(REQUESTER);
            IU_PatientFollowUps screen = open();
            service.calls.clear();

            backButton(screen).doClick(0);

            assertEquals(1, backs);
            assertTrue(service.calls.isEmpty());
        });
    }

    @Test
    @DisplayName("TC05C-22 clears details silently when selecting unknown follow-up")
    void clearsDetailsSilentlyWhenSelectingUnknownFollowUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");
            service.calls.clear();

            screen.onSelectFollowUp("ORD-9999");

            assertTrue(service.calls.isEmpty());
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
            assertNull(findComponent(screen, JLabel.class, label -> NO_NEEDS.equals(label.getText())));
        });
    }

    @Test
    @DisplayName("TC05C-27 shows empty state when service returns null list")
    void showsEmptyStateWhenServiceReturnsNullList() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = null;

            IU_PatientFollowUps screen = open();

            assertEquals(List.of("getMyFollowUps:" + REQUESTER), service.calls);
            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertEquals(NO_FOLLOW_UPS, screen.getStatusMessage());
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC05C-28 displays empty test type name without fallback")
    void displaysEmptyTestTypeNameWithoutFallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F6);

            IU_PatientFollowUps screen = open();

            assertEquals(1, screen.getFollowUpsTable().getRowCount());
            assertEquals("", screen.getFollowUpsTable().getValueAt(0, 0));
            assertEquals(9, screen.getFollowUpsTable().getValueAt(0, 1));
        });
    }

    @Test
    @DisplayName("TC05C-29 selects follow-up via table selection listener")
    void selectsFollowUpViaTableSelectionListener() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1, F2);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            IU_PatientFollowUps screen = open();
            service.calls.clear();

            screen.getFollowUpsTable().setRowSelectionInterval(0, 0);

            assertEquals(List.of("getClinicalGuidelines:" + REQUESTER + ":TT-01"), service.calls);
            assertEquals(2, screen.getNeedsTable().getRowCount());
            assertEquals("Protocol 1", screen.getGuidelinesText());

            service.calls.clear();
            screen.getFollowUpsTable().clearSelection();

            assertTrue(service.calls.isEmpty());
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
        });
    }

    @Test
    @DisplayName("TC05C-30 shows long clinical guidelines from beginning")
    void showsLongClinicalGuidelinesFromBeginning() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String longOne = "Line 1: Fasting 8 hours.\n".repeat(30);
            String longThree = "Line 1: Drink water before ultrasound.\n".repeat(30);
            service.followUps = List.of(F1, F3);
            service.guidelines.put("TT-01", Optional.of(longOne));
            service.guidelines.put("TT-03", Optional.of(longThree));
            IU_PatientFollowUps screen = open();
            JTextArea guidelinesArea = findComponent(screen, JTextArea.class, area -> true);

            screen.onSelectFollowUp("ORD-0001");
            assertEquals(longOne, screen.getGuidelinesText());
            assertEquals(0, guidelinesArea.getCaretPosition());

            screen.onSelectFollowUp("ORD-0003");
            assertEquals(longThree, screen.getGuidelinesText());
            assertEquals(0, guidelinesArea.getCaretPosition());
            assertFalse(guidelinesArea.isEditable());
        });
    }

    @Test
    @DisplayName("TC05C-31 joins multiple validation errors on load")
    void joinsMultipleValidationErrorsOnLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            IU_PatientFollowUps screen = open();
            service.loadError = new ValidationException(List.of("Error one", "Error two"));

            screen.loadData();

            assertEquals(0, screen.getFollowUpsTable().getRowCount());
            assertTrue(screen.getStatusMessage().contains("Error one"));
            assertTrue(screen.getStatusMessage().contains("Error two"));
        });
    }

    @Test
    @DisplayName("TC05C-32 clears details silently when selecting null follow-up")
    void clearsDetailsSilentlyWhenSelectingNullFollowUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.followUps = List.of(F1);
            service.guidelines.put("TT-01", Optional.of("Protocol 1"));
            IU_PatientFollowUps screen = open();
            screen.onSelectFollowUp("ORD-0001");
            service.calls.clear();

            screen.onSelectFollowUp(null);

            assertTrue(service.calls.isEmpty());
            assertEquals(0, screen.getNeedsTable().getRowCount());
            assertEquals("", screen.getGuidelinesText());
        });
    }

    private IU_PatientFollowUps open() {
        return new IU_PatientFollowUps(service, REQUESTER, () -> backs++);
    }

    private static JButton backButton(Container root) {
        return findComponent(root, JButton.class, button -> "Back".equals(button.getText()));
    }

    private static <T extends Component> T findComponent(Container root, Class<T> type, Predicate<T> matcher) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                T candidate = type.cast(child);
                if (matcher.test(candidate)) {
                    return candidate;
                }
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

    /** Hand-written fake for {@link IPatientFollowUpService} that records calls and returns scripted responses. */
    private static final class FakePatientFollowUpService implements IPatientFollowUpService {
        private final List<String> calls = new ArrayList<>();
        private final Map<String, Optional<String>> guidelines = new HashMap<>();
        private final Map<String, Exception> guidelineErrors = new HashMap<>();
        private List<PatientFollowUpView> followUps = List.of();
        private Exception loadError;

        @Override
        public List<PatientFollowUpView> getMyFollowUps(String requester)
                throws AccessDeniedException, ValidationException {
            calls.add("getMyFollowUps:" + requester);
            if (loadError instanceof AccessDeniedException denied) {
                throw denied;
            }
            if (loadError instanceof ValidationException validation) {
                throw validation;
            }
            if (loadError instanceof RuntimeException runtime) {
                throw runtime;
            }
            return followUps;
        }

        @Override
        public Optional<String> getClinicalGuidelines(String requester, String testTypeId)
                throws AccessDeniedException, ValidationException {
            calls.add("getClinicalGuidelines:" + requester + ":" + testTypeId);
            Exception error = guidelineErrors.get(testTypeId);
            if (error instanceof AccessDeniedException denied) {
                throw denied;
            }
            if (error instanceof ValidationException validation) {
                throw validation;
            }
            if (error instanceof RuntimeException runtime) {
                throw runtime;
            }
            return guidelines.getOrDefault(testTypeId, Optional.empty());
        }
    }
}
