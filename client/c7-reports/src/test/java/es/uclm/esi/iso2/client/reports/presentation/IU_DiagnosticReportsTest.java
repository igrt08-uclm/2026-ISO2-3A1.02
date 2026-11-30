package es.uclm.esi.iso2.client.reports.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import es.uclm.esi.iso2.common.reports.contracts.IDiagnosticReportService;
import es.uclm.esi.iso2.common.reports.domain.Addendum;
import es.uclm.esi.iso2.common.reports.domain.DiagnosticReport;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.reports.domain.ReportStatus;
import es.uclm.esi.iso2.common.reports.domain.ReportWorkspaceView;
import es.uclm.esi.iso2.common.reports.domain.ReportableExecutionView;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListModel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Exercises the UC09 diagnostic reports panel on the Swing event dispatch thread with no window or dialogs. */
class IU_DiagnosticReportsTest {
    private static final String REQUESTER = "p1";
    private static final String OTHER = "p2";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 29);
    private static final String DENIED = "Access denied: you do not have permission to write diagnostic reports.";
    private static final String RELOAD_FAILED = "Action completed, but the lists could not be refreshed.";
    private static final String STUDY_UNAVAILABLE = "The images of this study could not be loaded from RIS/PACS.";
    private static final String VALIDATE_QUESTION =
            "Validate report REP-0009? A validated report cannot be edited.";

    private static final ProcedureExecution EXEC_1 = execution("E1", "A1", REQUESTER, DAY.atTime(8, 0));
    private static final ProcedureExecution EXEC_2 = execution("E2", "A2", REQUESTER, DAY.atTime(9, 0));
    private static final ProcedureExecution EXEC_3 = execution("E3", "A3", REQUESTER, DAY.atTime(10, 0));
    private static final ProcedureExecution EXEC_5 = execution("E5", "A5", OTHER, DAY.atTime(9, 15));

    private static final ImagingStudy STUDY_1 = study("A1");
    private static final ImagingStudy STUDY_2 = study("A2");
    private static final ImagingStudy STUDY_3 = study("A3");
    private static final ImagingStudy STUDY_5 = study("A5");

    private static final DiagnosticReport DRAFT_2 = new DiagnosticReport("REP-0002", "E2", "P2", REQUESTER,
            DAY.atTime(9, 10), "Mild opacity", "Possible infiltrate", List.of("A2-IMG-1", "A2-IMG-3"),
            ReportStatus.DRAFT, null, null);
    private static final DiagnosticReport VALIDATED_3 = new DiagnosticReport("REP-0003", "E3", "P1", REQUESTER,
            DAY.atTime(10, 10), "Normal brain MRI", "No acute lesion", List.of("A3-IMG-1"), ReportStatus.VALIDATED,
            OTHER, DAY.atTime(10, 30));
    private static final DiagnosticReport REVIEW_DRAFT = new DiagnosticReport("REP-0009", "E5", "P3", OTHER,
            DAY.atTime(9, 30), "Small nodule", "Follow-up recommended", List.of("A5-IMG-2"), ReportStatus.DRAFT, null,
            null);

    private static final Addendum ADDENDUM_1 = new Addendum("ADD-0001", "REP-0003", REQUESTER, DAY.atTime(11, 0),
            "Compared with prior study");
    private static final Addendum ADDENDUM_2 = new Addendum("ADD-0002", "REP-0003", REQUESTER, DAY.atTime(11, 30),
            "Follow-up in 3 months");

    private final FakeReportService service = new FakeReportService();
    private final List<String> prompts = new ArrayList<>();
    private boolean answer = true;
    private int backs;
    private IU_DiagnosticReports screen;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC09C-09 opens and loads both lists with columns and mnemonics")
    void opensAndLoadsBothListsWithColumnsAndMnemonics() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();

            assertCalls(listExecutions(), listToValidate());
            assertTrue(hasLabel("Diagnostic Reports"));
            JTabbedPane tabs = tabs();
            assertEquals("My procedures", tabs.getTitleAt(0));
            assertEquals("Reports to validate", tabs.getTitleAt(1));
            assertEquals(KeyEvent.VK_M, tabs.getMnemonicAt(0));
            assertEquals(KeyEvent.VK_R, tabs.getMnemonicAt(1));

            assertColumns(executionsTable(), List.of("Date", "Execution", "Patient", "Test type", "Report"));
            assertColumns(reportsTable(), List.of("Report", "Patient", "Test type", "Author", "Created"));
            assertFalse(executionsTable().getModel().isCellEditable(0, 0));
            assertFalse(reportsTable().getModel().isCellEditable(0, 0));

            assertEquals(3, executionsTable().getRowCount());
            assertRow(executionsTable(), 0, "29/11/2026 08:00", "E1", "Patient One", "CT Chest", "—");
            assertRow(executionsTable(), 1, "29/11/2026 09:00", "E2", "Patient Two", "MRI Brain", "Draft");
            assertRow(executionsTable(), 2, "29/11/2026 10:00", "E3", "Patient One", "CT Chest", "Validated");

            assertEquals(1, reportsTable().getRowCount());
            assertRow(reportsTable(), 0, "REP-0009", "Patient Three", "CT Chest", OTHER, "29/11/2026 09:30");

            assertFalse(hasLabel("You have no performed procedures to report."));
            assertFalse(hasLabel("There are no reports waiting for validation."));
            assertEmptyWorkspace();
            assertTrue(button("Back").isEnabled());
            assertMnemonics();
        });
    }

    @Test
    @DisplayName("TC09C-10 shows empty messages when both lists are empty")
    void showsEmptyMessagesWhenBothListsAreEmpty() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.myExecutions = List.of();
            service.reportsToValidate = List.of();

            open();

            assertCalls(listExecutions(), listToValidate());
            assertEquals(0, executionsTable().getRowCount());
            assertEquals(0, reportsTable().getRowCount());
            assertTrue(hasLabel("You have no performed procedures to report."));
            assertTrue(hasLabel("There are no reports waiting for validation."));
            assertEmptyWorkspace();
        });
    }

    @Test
    @DisplayName("TC09C-11 shows access denied on initial load")
    void showsAccessDeniedOnInitialLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.executionsFailure = denied();

            open();

            assertCalls(listExecutions());
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC09C-12 shows access denied when reports to validate load is denied")
    void showsAccessDeniedWhenReportsToValidateLoadDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.toValidateFailure = denied();

            open();

            assertCalls(listExecutions(), listToValidate());
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC09C-13 shows unexpected error on loadData")
    void showsUnexpectedErrorOnLoadData() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.executionsFailure = offline();

            open();

            assertCalls(listExecutions());
            assertMessages("The reports could not be read: Offline");
            assertEquals(0, executionsTable().getRowCount());
            assertEquals(0, reportsTable().getRowCount());
            assertEmptyWorkspace();
        });
    }

    @Test
    @DisplayName("TC09C-14 opens own execution without report in author mode")
    void opensOwnExecutionWithoutReportInAuthorMode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();

            selectExecution(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"));
            List<JCheckBox> boxes = imageBoxes();
            assertEquals(3, boxes.size());
            assertEquals(List.of("A1-IMG-1", "A1-IMG-2", "A1-IMG-3"), boxes.stream().map(JCheckBox::getText).toList());
            for (JCheckBox box : boxes) {
                assertFalse(box.isSelected());
                assertTrue(box.isEnabled());
            }
            assertEquals("", area("Findings").getText());
            assertEquals("", area("Impression").getText());
            assertTrue(area("Findings").isEnabled());
            assertTrue(area("Findings").isEditable());
            assertTrue(area("Impression").isEnabled());
            assertTrue(area("Impression").isEditable());
            assertTrue(addendaList().isEnabled());
            assertEquals(0, addendaList().getModel().getSize());
            assertFalse(area("New addendum").isEnabled());
            assertTrue(button("Save draft").isEnabled());
            assertFalse(button("Validate report").isEnabled());
            assertFalse(button("Add addendum").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-15 opens own draft in author mode with linked images")
    void opensOwnDraftInAuthorModeWithLinkedImages() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();

            selectExecution(1);

            assertCalls(listExecutions(), listToValidate(), openCall("E2"));
            assertEquals("Mild opacity", area("Findings").getText());
            assertEquals("Possible infiltrate", area("Impression").getText());
            assertTrue(area("Findings").isEditable());
            assertTrue(area("Impression").isEditable());
            List<JCheckBox> boxes = imageBoxes();
            assertEquals(3, boxes.size());
            assertTrue(boxes.get(0).isSelected());
            assertFalse(boxes.get(1).isSelected());
            assertTrue(boxes.get(2).isSelected());
            for (JCheckBox box : boxes) {
                assertTrue(box.isEnabled());
            }
            assertTrue(button("Save draft").isEnabled());
            assertFalse(button("Validate report").isEnabled());
            assertFalse(area("New addendum").isEnabled());
            assertFalse(button("Add addendum").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-16 opens own validated report in addendum mode")
    void opensOwnValidatedReportInAddendumMode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.workspaces.put("E3", new ReportWorkspaceView(EXEC_3, STUDY_3, VALIDATED_3,
                    List.of(ADDENDUM_1, ADDENDUM_2)));
            open();

            selectExecution(2);

            assertCalls(listExecutions(), listToValidate(), openCall("E3"));
            assertEquals("Normal brain MRI", area("Findings").getText());
            assertEquals("No acute lesion", area("Impression").getText());
            assertTrue(area("Findings").isEnabled());
            assertFalse(area("Findings").isEditable());
            assertTrue(area("Impression").isEnabled());
            assertFalse(area("Impression").isEditable());
            for (JCheckBox box : imageBoxes()) {
                assertFalse(box.isEnabled());
            }
            ListModel<String> addenda = addendaList().getModel();
            assertEquals(2, addenda.getSize());
            assertEquals("ADD-0001 - p1 - 29/11/2026 11:00: Compared with prior study", addenda.getElementAt(0));
            assertEquals("ADD-0002 - p1 - 29/11/2026 11:30: Follow-up in 3 months", addenda.getElementAt(1));
            assertTrue(area("New addendum").isEnabled());
            assertTrue(button("Add addendum").isEnabled());
            assertFalse(button("Save draft").isEnabled());
            assertFalse(button("Validate report").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-17 opens other physician's draft from reports tab in review mode")
    void opensOtherPhysiciansDraftFromReportsTabInReviewMode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);

            selectReportToValidate(0);

            assertEquals(-1, executionsTable().getSelectedRow());
            assertCalls(listExecutions(), listToValidate(), openCall("E1"), openCall("E5"));
            assertEquals("Small nodule", area("Findings").getText());
            assertEquals("Follow-up recommended", area("Impression").getText());
            assertFalse(area("Findings").isEditable());
            assertFalse(area("Impression").isEditable());
            List<JCheckBox> boxes = imageBoxes();
            assertEquals(3, boxes.size());
            assertFalse(boxes.get(0).isSelected());
            assertTrue(boxes.get(1).isSelected());
            assertFalse(boxes.get(2).isSelected());
            for (JCheckBox box : boxes) {
                assertFalse(box.isEnabled());
            }
            assertFalse(area("New addendum").isEnabled());
            assertFalse(button("Save draft").isEnabled());
            assertTrue(button("Validate report").isEnabled());
            assertFalse(button("Add addendum").isEnabled());
            assertTrue(button("Back").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-18 opens report when RIS/PACS unavailable showing linked images")
    void opensReportWhenRisPacsUnavailableShowingLinkedImages() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DiagnosticReport draft = new DiagnosticReport("REP-0002", "E2", "P2", REQUESTER, DAY.atTime(9, 10),
                    "Mild opacity", "Possible infiltrate", List.of("A2-IMG-1", "A2-IMG-2"), ReportStatus.DRAFT, null,
                    null);
            service.workspaces.put("E2", new ReportWorkspaceView(EXEC_2, null, draft, List.of()));
            open();

            selectExecution(1);

            assertMessages(STUDY_UNAVAILABLE);
            List<JCheckBox> boxes = imageBoxes();
            assertEquals(List.of("A2-IMG-1", "A2-IMG-2"), boxes.stream().map(JCheckBox::getText).toList());
            for (JCheckBox box : boxes) {
                assertTrue(box.isSelected());
                assertTrue(box.isEnabled());
            }
            assertTrue(area("Findings").isEditable());
            assertTrue(area("Impression").isEditable());
            assertTrue(button("Save draft").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-19 shows validation error on openReport and clears workspace")
    void showsValidationErrorOnOpenReportAndClearsWorkspace() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);
            area("Findings").setText("Unsaved draft");
            service.openFailure = invalid("The patient of procedure E2 is not assigned to you");

            selectExecution(1);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"), openCall("E2"));
            assertMessages("The patient of procedure E2 is not assigned to you");
            assertEmptyWorkspace();
        });
    }

    @Test
    @DisplayName("TC09C-20 shows access denied on openReport")
    void showsAccessDeniedOnOpenReport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            service.openFailure = denied();

            selectExecution(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"));
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC09C-21 shows unexpected error on openReport")
    void showsUnexpectedErrorOnOpenReport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            service.openFailure = offline();

            selectExecution(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"));
            assertMessages("The report could not be opened: Offline");
            assertEmptyWorkspace();
        });
    }

    @Test
    @DisplayName("TC09C-22 disables validate when non-author workspace has no draft")
    void disablesValidateWhenNonAuthorWorkspaceHasNoDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();

            screen.showWorkspace(new ReportWorkspaceView(EXEC_5, STUDY_5, null, List.of()));
            assertFalse(button("Save draft").isEnabled());
            assertFalse(button("Validate report").isEnabled());
            assertFalse(area("New addendum").isEnabled());
            assertFalse(button("Add addendum").isEnabled());

            DiagnosticReport validatedOther = REVIEW_DRAFT.validated(REQUESTER, DAY.atTime(10, 0));
            screen.showWorkspace(new ReportWorkspaceView(EXEC_5, STUDY_5, validatedOther, List.of()));
            assertFalse(button("Save draft").isEnabled());
            assertFalse(button("Validate report").isEnabled());
            assertFalse(area("New addendum").isEnabled());
            assertFalse(button("Add addendum").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-23 ignores showWorkspace and status after access denied")
    void ignoresShowWorkspaceAndStatusAfterAccessDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            screen.showAccessDenied();

            screen.showWorkspace(new ReportWorkspaceView(EXEC_1, STUDY_1, null, List.of()));
            screen.showErrors(List.of("Ignored error"));
            screen.showConfirmation("Ignored confirmation");

            assertDenied();
            assertFalse(screen.getStatusMessage().contains("Ignored"));
        });
    }

    @Test
    @DisplayName("TC09C-24 saves draft with selected images trimming spaces and reloads")
    void savesDraftWithSelectedImagesTrimmingSpacesAndReloads() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);
            imageBoxes().get(0).setSelected(true);
            imageBoxes().get(2).setSelected(true);
            area("Findings").setText("  Normal chest  ");
            area("Impression").setText("  No acute findings  ");

            button("Save draft").doClick(0);

            assertTrue(prompts.isEmpty());
            assertCalls(listExecutions(), listToValidate(), openCall("E1"), saveCall("E1"), listExecutions(),
                    listToValidate(), openCall("E1"));
            assertEquals("Normal chest", service.savedFindings);
            assertEquals("No acute findings", service.savedImpression);
            assertEquals(List.of("A1-IMG-1", "A1-IMG-3"), service.savedImages);
            assertEquals("Report REP-0001 saved as draft.", screen.getStatusMessage());
            assertTrue(button("Save draft").isEnabled());
            assertEquals("Normal chest", area("Findings").getText());
            assertEquals("No acute findings", area("Impression").getText());
        });
    }

    @Test
    @DisplayName("TC09C-25 saves draft without images when RIS/PACS unavailable")
    void savesDraftWithoutImagesWhenRisPacsUnavailable() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DiagnosticReport draft = new DiagnosticReport("REP-0002", "E2", "P2", REQUESTER, DAY.atTime(9, 10),
                    "Mild opacity", "Possible infiltrate", List.of("A2-IMG-1"), ReportStatus.DRAFT, null, null);
            service.workspaces.put("E2", new ReportWorkspaceView(EXEC_2, null, draft, List.of()));
            open();
            selectExecution(1);
            imageBoxes().get(0).setSelected(false);

            button("Save draft").doClick(0);

            assertEquals(List.of(), service.savedImages);
            assertEquals("Report REP-0002 saved as draft.", screen.getStatusMessage());
            assertCalls(listExecutions(), listToValidate(), openCall("E2"), saveCall("E2"), listExecutions(),
                    listToValidate(), openCall("E2"));
        });
    }

    @Test
    @DisplayName("TC09C-26 keeps typed draft on single validation error")
    void keepsTypedDraftOnSingleValidationError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);
            area("Findings").setText("");
            area("Impression").setText("No acute findings");
            service.saveFailure = invalid("The findings are required");

            button("Save draft").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"), saveCall("E1"));
            assertMessages("The findings are required");
            assertEquals("", area("Findings").getText());
            assertEquals("No acute findings", area("Impression").getText());
            assertTrue(button("Save draft").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-27 joins multiple validation errors with semicolon and preserves draft")
    void joinsMultipleValidationErrorsWithSemicolonAndPreservesDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);
            area("Findings").setText("   ");
            area("Impression").setText("   ");
            service.saveFailure = invalid("The findings are required", "The impression is required");

            button("Save draft").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"), saveCall("E1"));
            assertMessages("The findings are required; The impression is required");
            assertEquals("   ", area("Findings").getText());
            assertEquals("   ", area("Impression").getText());
            assertTrue(button("Save draft").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-28 shows access denied on saveDraft")
    void showsAccessDeniedOnSaveDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);
            service.saveFailure = denied();

            button("Save draft").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"), saveCall("E1"));
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC09C-29 shows unexpected error on saveDraft")
    void showsUnexpectedErrorOnSaveDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);
            service.saveFailure = offline();

            button("Save draft").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"), saveCall("E1"));
            assertMessages("The report could not be saved: Offline");
        });
    }

    @Test
    @DisplayName("TC09C-30 reports reload failure after saveDraft")
    void reportsReloadFailureAfterSaveDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(0);
            area("Findings").setText("Normal chest");
            area("Impression").setText("No acute findings");
            service.openFailure = invalid("Reload failed");

            button("Save draft").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E1"), saveCall("E1"), listExecutions(),
                    listToValidate(), openCall("E1"));
            assertMessages(RELOAD_FAILED);
            assertEmptyWorkspace();
        });
    }

    @Test
    @DisplayName("TC09C-31 declining validation leaves report open and makes no service call")
    void decliningValidationLeavesReportOpenAndMakesNoServiceCall() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectReportToValidate(0);
            answer = false;

            button("Validate report").doClick(0);

            assertEquals(List.of(VALIDATE_QUESTION), prompts);
            assertCalls(listExecutions(), listToValidate(), openCall("E5"));
            assertTrue(button("Validate report").isEnabled());
            assertEquals("Small nodule", area("Findings").getText());
        });
    }

    @Test
    @DisplayName("TC09C-32 validates report after confirmation closes workspace and reloads")
    void validatesReportAfterConfirmationClosesWorkspaceAndReloads() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectReportToValidate(0);
            service.reportsToValidate = List.of();

            button("Validate report").doClick(0);

            assertEquals(List.of(VALIDATE_QUESTION), prompts);
            assertCalls(listExecutions(), listToValidate(), openCall("E5"), validateCall("REP-0009"),
                    listExecutions(), listToValidate());
            assertEquals("Report REP-0009 validated.", screen.getStatusMessage());
            assertEmptyWorkspace();
            assertEquals(0, reportsTable().getRowCount());
        });
    }

    @Test
    @DisplayName("TC09C-33 keeps workspace on validation error during validate")
    void keepsWorkspaceOnValidationErrorDuringValidate() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectReportToValidate(0);
            service.validateFailure = invalid("The report REP-0009 is already validated");

            button("Validate report").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E5"), validateCall("REP-0009"));
            assertMessages("The report REP-0009 is already validated");
            assertEquals("Small nodule", area("Findings").getText());
            assertTrue(button("Validate report").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-34 shows access denied on validateReport")
    void showsAccessDeniedOnValidateReport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectReportToValidate(0);
            service.validateFailure = denied();

            button("Validate report").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E5"), validateCall("REP-0009"));
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC09C-35 shows unexpected error on validateReport")
    void showsUnexpectedErrorOnValidateReport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectReportToValidate(0);
            service.validateFailure = offline();

            button("Validate report").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E5"), validateCall("REP-0009"));
            assertMessages("The report could not be validated: Offline");
        });
    }

    @Test
    @DisplayName("TC09C-36 reports unexpected reload failure after validateReport")
    void reportsUnexpectedReloadFailureAfterValidateReport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectReportToValidate(0);
            service.executionsFailure = offline();

            button("Validate report").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E5"), validateCall("REP-0009"),
                    listExecutions());
            assertMessages(RELOAD_FAILED);
            assertEquals(0, executionsTable().getRowCount());
            assertEquals(0, reportsTable().getRowCount());
            assertEmptyWorkspace();
        });
    }

    @Test
    @DisplayName("TC09C-37 disables inputs when reload after validate is denied")
    void disablesInputsWhenReloadAfterValidateIsDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectReportToValidate(0);
            service.executionsFailure = denied();

            button("Validate report").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E5"), validateCall("REP-0009"),
                    listExecutions());
            assertDeniedControls();
        });
    }

    @Test
    @DisplayName("TC09C-38 adds addendum trimming spaces and reloads report")
    void addsAddendumTrimmingSpacesAndReloadsReport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(2);
            area("New addendum").setText("  Follow-up in 3 months  ");

            button("Add addendum").doClick(0);

            assertTrue(prompts.isEmpty());
            assertCalls(listExecutions(), listToValidate(), openCall("E3"), addendumCall("REP-0003"),
                    listExecutions(), listToValidate(), openCall("E3"));
            assertEquals("Follow-up in 3 months", service.addedText);
            assertEquals("Addendum ADD-0002 added to report REP-0003.", screen.getStatusMessage());
            assertEquals("", area("New addendum").getText());
            ListModel<String> addenda = addendaList().getModel();
            assertEquals(2, addenda.getSize());
            assertEquals("ADD-0002 - p1 - 29/11/2026 11:30: Follow-up in 3 months", addenda.getElementAt(1));
        });
    }

    @Test
    @DisplayName("TC09C-39 keeps addendum text on validation error")
    void keepsAddendumTextOnValidationError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(2);
            area("New addendum").setText("   ");
            service.addendumFailure = invalid("The addendum text is required");

            button("Add addendum").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E3"), addendumCall("REP-0003"));
            assertMessages("The addendum text is required");
            assertEquals("   ", area("New addendum").getText());
            assertTrue(button("Add addendum").isEnabled());
        });
    }

    @Test
    @DisplayName("TC09C-40 shows access denied on addAddendum")
    void showsAccessDeniedOnAddAddendum() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(2);
            service.addendumFailure = denied();

            button("Add addendum").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E3"), addendumCall("REP-0003"));
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC09C-41 shows unexpected error on addAddendum")
    void showsUnexpectedErrorOnAddAddendum() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            selectExecution(2);
            service.addendumFailure = offline();

            button("Add addendum").doClick(0);

            assertCalls(listExecutions(), listToValidate(), openCall("E3"), addendumCall("REP-0003"));
            assertMessages("The addendum could not be added: Offline");
        });
    }

    @Test
    @DisplayName("TC09C-42 runs back callback after access denied")
    void runsBackCallbackAfterAccessDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.executionsFailure = denied();
            open();

            button("Back").doClick(0);

            assertEquals(1, backs);
            assertCalls(listExecutions());
            assertTrue(prompts.isEmpty());
        });
    }

    private void open() {
        screen = new IU_DiagnosticReports(service, REQUESTER, prompt -> {
            prompts.add(prompt);
            return answer;
        }, () -> backs++);
    }

    private JTable executionsTable() {
        return screen.getExecutionsTable();
    }

    private JTable reportsTable() {
        return screen.getReportsTable();
    }

    private void selectExecution(int row) {
        executionsTable().setRowSelectionInterval(row, row);
    }

    private void selectReportToValidate(int row) {
        reportsTable().setRowSelectionInterval(row, row);
    }

    private JTabbedPane tabs() {
        JTabbedPane tabs = find(screen, JTabbedPane.class, candidate -> true);
        assertNotNull(tabs);
        return tabs;
    }

    private boolean hasLabel(String text) {
        return find(screen, JLabel.class, label -> text.equals(label.getText())) != null;
    }

    private JLabel label(String text) {
        JLabel label = find(screen, JLabel.class, candidate -> text.equals(candidate.getText()));
        assertNotNull(label, text);
        return label;
    }

    private JTextArea area(String text) {
        return JTextArea.class.cast(label(text).getLabelFor());
    }

    @SuppressWarnings("unchecked")
    private JList<String> addendaList() {
        return (JList<String>) label("Addenda").getLabelFor();
    }

    private List<JCheckBox> imageBoxes() {
        JPanel panel = JPanel.class.cast(label("Study images").getLabelFor());
        List<JCheckBox> boxes = new ArrayList<>();
        for (Component child : panel.getComponents()) {
            if (child instanceof JCheckBox box) {
                boxes.add(box);
            }
        }
        return boxes;
    }

    private JButton button(String text) {
        JButton button = find(screen, JButton.class, candidate -> text.equals(candidate.getText()));
        assertNotNull(button, text);
        return button;
    }

    private static <T extends Component> T find(Component root, Class<T> type, Predicate<T> matches) {
        if (type.isInstance(root) && matches.test(type.cast(root))) {
            return type.cast(root);
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                T match = find(child, type, matches);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }

    private void assertMnemonics() {
        assertEquals(KeyEvent.VK_U, label("Study images").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_F, label("Findings").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_I, label("Impression").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_D, label("Addenda").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_N, label("New addendum").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_S, button("Save draft").getMnemonic());
        assertEquals(KeyEvent.VK_V, button("Validate report").getMnemonic());
        assertEquals(KeyEvent.VK_A, button("Add addendum").getMnemonic());
        assertEquals(KeyEvent.VK_K, button("Back").getMnemonic());
    }

    private static void assertColumns(JTable table, List<String> expected) {
        assertEquals(expected.size(), table.getColumnCount());
        for (int column = 0; column < expected.size(); column++) {
            assertEquals(expected.get(column), table.getColumnName(column));
        }
    }

    private static void assertRow(JTable table, int row, String... values) {
        for (int column = 0; column < values.length; column++) {
            assertEquals(values[column], table.getValueAt(row, column), "Column " + table.getColumnName(column));
        }
    }

    private void assertEmptyWorkspace() {
        assertTrue(imageBoxes().isEmpty());
        assertEquals("", area("Findings").getText());
        assertEquals("", area("Impression").getText());
        assertEquals("", area("New addendum").getText());
        assertFalse(area("Findings").isEnabled());
        assertFalse(area("Impression").isEnabled());
        assertFalse(area("New addendum").isEnabled());
        assertFalse(addendaList().isEnabled());
        assertEquals(0, addendaList().getModel().getSize());
        assertFalse(button("Save draft").isEnabled());
        assertFalse(button("Validate report").isEnabled());
        assertFalse(button("Add addendum").isEnabled());
    }

    private void assertDenied() {
        assertMessages(DENIED);
        assertDeniedControls();
    }

    private void assertDeniedControls() {
        assertEquals(0, executionsTable().getRowCount());
        assertEquals(0, reportsTable().getRowCount());
        assertFalse(executionsTable().isEnabled());
        assertFalse(reportsTable().isEnabled());
        assertEmptyWorkspace();
        assertTrue(button("Back").isEnabled());
    }

    private void assertMessages(String... expected) {
        String actual = screen.getStatusMessage();
        for (String message : expected) {
            assertTrue(actual.contains(message), actual);
        }
    }

    private void assertCalls(Call... expected) {
        assertEquals(List.of(expected), service.calls);
    }

    private static Call listExecutions() {
        return new Call("listExecutions", REQUESTER, null);
    }

    private static Call listToValidate() {
        return new Call("listToValidate", REQUESTER, null);
    }

    private static Call openCall(String executionId) {
        return new Call("open", REQUESTER, executionId);
    }

    private static Call saveCall(String executionId) {
        return new Call("save", REQUESTER, executionId);
    }

    private static Call validateCall(String reportId) {
        return new Call("validate", REQUESTER, reportId);
    }

    private static Call addendumCall(String reportId) {
        return new Call("addendum", REQUESTER, reportId);
    }

    private static ProcedureExecution execution(String id, String appointmentId, String physician,
            LocalDateTime executedAt) {
        return new ProcedureExecution(id, appointmentId, "P1", "T1", physician, executedAt, true, true, true, "", "",
                false, "");
    }

    private static ImagingStudy study(String studyId) {
        return new ImagingStudy(studyId, "SIMULATED", DAY,
                List.of(studyId + "-IMG-1", studyId + "-IMG-2", studyId + "-IMG-3"));
    }

    private static ValidationException invalid(String... messages) {
        return new ValidationException(List.of(messages));
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException(REQUESTER);
    }

    private static IllegalStateException offline() {
        return new IllegalStateException("Offline");
    }

    private record Call(String action, String requester, String target) { }

    /** Records component calls and supplies independently scripted list, open, save, validate and addendum outcomes. */
    private static final class FakeReportService implements IDiagnosticReportService {
        private final List<Call> calls = new ArrayList<>();
        private final Map<String, ReportWorkspaceView> workspaces = new LinkedHashMap<>();
        private List<ReportableExecutionView> myExecutions = List.of(
                new ReportableExecutionView(EXEC_1, "Patient One", "CT Chest", null),
                new ReportableExecutionView(EXEC_2, "Patient Two", "MRI Brain", DRAFT_2),
                new ReportableExecutionView(EXEC_3, "Patient One", "CT Chest", VALIDATED_3));
        private List<ReportableExecutionView> reportsToValidate = List.of(
                new ReportableExecutionView(EXEC_5, "Patient Three", "CT Chest", REVIEW_DRAFT));
        private Exception executionsFailure;
        private Exception toValidateFailure;
        private Exception openFailure;
        private Exception saveFailure;
        private Exception validateFailure;
        private Exception addendumFailure;
        private String savedFindings;
        private String savedImpression;
        private List<String> savedImages;
        private String addedText;

        private FakeReportService() {
            workspaces.put("E1", new ReportWorkspaceView(EXEC_1, STUDY_1, null, List.of()));
            workspaces.put("E2", new ReportWorkspaceView(EXEC_2, STUDY_2, DRAFT_2, List.of()));
            workspaces.put("E3", new ReportWorkspaceView(EXEC_3, STUDY_3, VALIDATED_3, List.of(ADDENDUM_1)));
            workspaces.put("E5", new ReportWorkspaceView(EXEC_5, STUDY_5, REVIEW_DRAFT, List.of()));
        }

        @Override
        public List<ReportableExecutionView> getMyReportableExecutions(String requester) throws AccessDeniedException {
            calls.add(new Call("listExecutions", requester, null));
            throwAccessOrRuntime(executionsFailure);
            return myExecutions;
        }

        @Override
        public ReportWorkspaceView openReport(String requester, String executionId)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("open", requester, executionId));
            throwIfSet(openFailure);
            return workspaces.get(executionId);
        }

        @Override
        public DiagnosticReport saveDraft(String requester, String executionId, String findings, String impression,
                List<String> imageReferences) throws AccessDeniedException, ValidationException {
            calls.add(new Call("save", requester, executionId));
            savedFindings = findings;
            savedImpression = impression;
            savedImages = imageReferences == null ? null : List.copyOf(imageReferences);
            throwIfSet(saveFailure);
            ReportWorkspaceView current = workspaces.get(executionId);
            String reportId = current.getReport() == null ? "REP-0001" : current.getReport().getReportId();
            DiagnosticReport saved = new DiagnosticReport(reportId, executionId, current.getExecution().getPatientId(),
                    requester, DAY.atTime(10, 0), findings, impression, savedImages, ReportStatus.DRAFT, null, null);
            workspaces.put(executionId, new ReportWorkspaceView(current.getExecution(), current.getStudy(), saved,
                    current.getAddenda()));
            return saved;
        }

        @Override
        public List<ReportableExecutionView> getReportsToValidate(String requester) throws AccessDeniedException {
            calls.add(new Call("listToValidate", requester, null));
            throwAccessOrRuntime(toValidateFailure);
            return reportsToValidate;
        }

        @Override
        public DiagnosticReport validateReport(String requester, String reportId)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("validate", requester, reportId));
            throwIfSet(validateFailure);
            return REVIEW_DRAFT.validated(requester, DAY.atTime(12, 0));
        }

        @Override
        public Addendum addAddendum(String requester, String reportId, String text)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("addendum", requester, reportId));
            addedText = text;
            throwIfSet(addendumFailure);
            Addendum created = new Addendum("ADD-0002", reportId, requester, DAY.atTime(11, 30), text);
            ReportWorkspaceView current = workspaces.get("E3");
            List<Addendum> updated = new ArrayList<>(current.getAddenda());
            updated.add(created);
            workspaces.put("E3", new ReportWorkspaceView(current.getExecution(), current.getStudy(),
                    current.getReport(), updated));
            return created;
        }

        private static void throwAccessOrRuntime(Exception failure) throws AccessDeniedException {
            if (failure instanceof AccessDeniedException denied) {
                throw denied;
            }
            if (failure instanceof RuntimeException unexpected) {
                throw unexpected;
            }
        }

        private static void throwIfSet(Exception failure) throws AccessDeniedException, ValidationException {
            throwAccessOrRuntime(failure);
            if (failure instanceof ValidationException invalid) {
                throw invalid;
            }
        }
    }
}
