package es.uclm.esi.iso2.client.reports.presentation;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.RESCHEDULED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.ScheduleEntry;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.Sex;
import es.uclm.esi.iso2.common.reports.contracts.IProcedureExecutionService;
import es.uclm.esi.iso2.common.reports.domain.ExecutionFormView;
import es.uclm.esi.iso2.common.reports.domain.ProcedureExecution;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Exercises the UC10 physician panel on the Swing event dispatch thread with no window or dialogs. */
class IU_RecordExecutionTest {
    private static final String REQUESTER = "p1";
    private static final String BAD_DATE = "The date must be written as dd/MM/yyyy";
    private static final String DENIED = "Access denied: you do not have permission to record procedure executions.";
    private static final String REFRESH_FAILED = "Execution recorded, but the worklist could not be refreshed.";
    private static final String QUESTION = "Record the execution of appointment A1? It cannot be changed afterwards.";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final LocalDate DAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate NEXT_DAY = DAY.plusDays(1);
    private static final ScheduleEntry ENTRY_A1 = entry("A1", "R1", DAY.atTime(9, 0), BOOKED);
    private static final ScheduleEntry ENTRY_A2 = entry("A2", "R2", DAY.atTime(11, 0), RESCHEDULED);
    private static final ScheduleEntry ENTRY_A3 = entry("A3", "R3", NEXT_DAY.atTime(10, 0), BOOKED);
    private static final Patient PATIENT = new Patient("P1", "HC-01", "", "Test Patient", LocalDate.of(1980, 1, 1),
            Sex.FEMALE, "Address", "600000000", "patient@example.com", true);

    private final FakeExecutionService service = new FakeExecutionService();
    private final List<String> prompts = new ArrayList<>();
    private boolean answer = true;
    private int backs;
    private IU_RecordExecution screen;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC10C-04 opens with today and disabled form")
    void opensWithTodayAndDisabledForm() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LocalDate before = LocalDate.now();

            open();

            LocalDate shown = LocalDate.parse(date().getText(), DATE_FORMAT);
            assertTrue(shown.equals(before) || shown.equals(LocalDate.now()));
            assertEquals(DATE_FORMAT.format(shown), date().getText());
            assertTrue(hasLabel("Procedure Execution"));
            assertEquals(0, table().getRowCount());
            assertEmptyForm();
            assertTrue(date().isEnabled());
            assertTrue(button("Load worklist").isEnabled());
            assertTrue(button("Back").isEnabled());
            assertMnemonics();
            assertCalls();
        });
    }

    @Test
    @DisplayName("TC10C-05 loads worklist from date field")
    void loadsWorklistFromDateField() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            date().setText("30/11/2026");

            button("Load worklist").doClick(0);

            assertCalls(load(DAY));
            assertEquals(2, table().getRowCount());
            List<String> expected = List.of("Time", "Appointment", "Patient", "Test type", "Room");
            assertEquals(expected.size(), table().getColumnCount());
            for (int column = 0; column < expected.size(); column++) {
                assertEquals(expected.get(column), table().getColumnName(column));
            }
            assertRow(0, "09:00", "A1", "Test Patient", "Radiograph", "R1");
            assertRow(1, "11:00", "A2", "Test Patient", "Radiograph", "R2");
        });
    }

    @Test
    @DisplayName("TC10C-06 loading another day replaces rows and clears form")
    void loadingAnotherDayReplacesRowsAndClearsForm() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.upcoming = List.of(ENTRY_A3);

            screen.loadWorklist(NEXT_DAY);

            assertCalls(load(DAY), start("A1"), load(NEXT_DAY));
            assertEquals("01/12/2026", date().getText());
            assertEquals(1, table().getRowCount());
            assertRow(0, "10:00", "A3", "Test Patient", "Radiograph", "R3");
            assertEmptyForm();
        });
    }

    @Test
    @DisplayName("TC10C-07 shows empty worklist")
    void showsEmptyWorklist() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.upcoming = List.of();
            open();

            screen.loadWorklist(DAY);

            assertCalls(load(DAY));
            assertEquals(0, table().getRowCount());
            assertEquals("You have no pending procedures for this day.", screen.getStatusMessage());
            assertEmptyForm();
        });
    }

    @Test
    @DisplayName("TC10C-08 rejects date in wrong format")
    void rejectsDateInWrongFormat() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            date().setText("2026-11-30");

            button("Load worklist").doClick(0);

            assertCalls();
            assertMessages(BAD_DATE);
        });
    }

    @Test
    @DisplayName("TC10C-09 rejects impossible calendar date")
    void rejectsImpossibleCalendarDate() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            date().setText("31/11/2026");

            button("Load worklist").doClick(0);

            assertCalls();
            assertMessages(BAD_DATE);
        });
    }

    @Test
    @DisplayName("TC10C-10 shows worklist validation and clears old data")
    void showsWorklistValidationAndClearsOldData() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.loadFailure = invalid("Fixture worklist validation error");

            screen.loadWorklist(NEXT_DAY);

            assertCalls(load(DAY), start("A1"), load(NEXT_DAY));
            assertMessages("Fixture worklist validation error");
            assertEquals(0, table().getRowCount());
            assertEmptyForm();
        });
    }

    @Test
    @DisplayName("TC10C-11 shows worklist denial")
    void showsWorklistDenial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            service.loadFailure = denied();

            screen.loadWorklist(NEXT_DAY);

            assertCalls(load(DAY), start("A1"), load(NEXT_DAY));
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC10C-12 shows unexpected worklist error")
    void showsUnexpectedWorklistError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = offline();
            open();

            screen.loadWorklist(DAY);

            assertCalls(load(DAY));
            assertMessages("The worklist could not be read: Offline");
            assertEquals(0, table().getRowCount());
            assertEmptyForm();
        });
    }

    @Test
    @DisplayName("TC10C-13 opens selected procedure and shows requirements")
    void opensSelectedProcedureAndShowsRequirements() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openAndLoad();

            select(1);

            assertCalls(load(DAY), start("A2"));
            assertEquals("Test Patient", field("Patient").getText());
            assertEquals("Radiograph", field("Test type").getText());
            assertEquals("Check the safety checklist", area("Safety information").getText());
            assertFalse(field("Patient").isEditable());
            assertFalse(field("Test type").isEditable());
            assertFalse(area("Safety information").isEditable());
            assertTrue(checkBox("Procedure performed").isSelected());
            assertTrue(checkBox("Procedure performed").isEnabled());
            assertTrue(checkBox("Safety checks completed").isEnabled());
            assertFalse(checkBox("Safety checks completed").isSelected());
            assertFalse(checkBox("Patient consent confirmed").isSelected());
            assertTrue(checkBox("Incident").isEnabled());
            assertFalse(checkBox("Incident").isSelected());
            assertEquals("", field("Contrast substance").getText());
            assertEquals("", field("Contrast dose").getText());
            assertEquals("", area("Incident description").getText());
            assertFalse(area("Incident description").isEnabled());
            assertTrue(button("Save execution").isEnabled());
            assertRequirements(true, true);
        });
    }

    @Test
    @DisplayName("TC10C-14 disables optional fields when neither required")
    void disablesOptionalFieldsWhenNeitherRequired() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.setRequirements(false, false);
            openAndLoad();

            select(0);

            assertCalls(load(DAY), start("A1"));
            assertRequirements(false, false);
            assertTrue(checkBox("Safety checks completed").isEnabled());
            assertTrue(button("Save execution").isEnabled());
        });
    }

    @Test
    @DisplayName("TC10C-15 enables consent independently of contrast")
    void enablesConsentIndependentlyOfContrast() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.setRequirements(true, false);
            openAndLoad();

            select(0);

            assertCalls(load(DAY), start("A1"));
            assertRequirements(true, false);
        });
    }

    @Test
    @DisplayName("TC10C-16 enables contrast independently of consent")
    void enablesContrastIndependentlyOfConsent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.setRequirements(false, true);
            openAndLoad();

            select(0);

            assertCalls(load(DAY), start("A1"));
            assertRequirements(false, true);
        });
    }

    @Test
    @DisplayName("TC10C-17 shows form validation without stale draft")
    void showsFormValidationWithoutStaleDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.startFailure = invalid("The appointment A2 is cancelled");

            select(1);

            assertCalls(load(DAY), start("A1"), start("A2"));
            assertMessages("The appointment A2 is cancelled");
            assertEmptyForm();
        });
    }

    @Test
    @DisplayName("TC10C-18 shows form access denial")
    void showsFormAccessDenial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openAndLoad();
            service.startFailure = denied();

            select(1);

            assertCalls(load(DAY), start("A2"));
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC10C-19 shows unexpected form error")
    void showsUnexpectedFormError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openAndLoad();
            service.startFailure = offline();

            select(1);

            assertCalls(load(DAY), start("A2"));
            assertMessages("The form could not be opened: Offline");
            assertEmptyForm();
        });
    }

    @Test
    @DisplayName("TC10C-20 toggles incident description")
    void togglesIncidentDescription() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            JCheckBox incident = checkBox("Incident");

            incident.doClick(0);

            assertTrue(area("Incident description").isEnabled());
            incident.doClick(0);
            assertFalse(area("Incident description").isEnabled());
            assertCalls(load(DAY), start("A1"));
        });
    }

    @Test
    @DisplayName("TC10C-21 keeps requirements enabled when not performed")
    void keepsRequirementsEnabledWhenNotPerformed() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();

            checkBox("Procedure performed").doClick(0);

            assertFalse(checkBox("Procedure performed").isSelected());
            assertRequirements(true, true);
            assertTrue(checkBox("Safety checks completed").isEnabled());
        });
    }

    @Test
    @DisplayName("TC10C-22 does not save without an open form")
    void doesNotSaveWithoutAnOpenForm() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();

            button("Save execution").doClick(0);

            assertFalse(button("Save execution").isEnabled());
            assertCalls();
            assertTrue(prompts.isEmpty());
        });
    }

    @Test
    @DisplayName("TC10C-23 keeps draft when save declined")
    void keepsDraftWhenSaveDeclined() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            setIncident("Observed reaction");
            Draft before = draft();
            answer = false;

            button("Save execution").doClick(0);

            assertEquals(List.of(QUESTION), prompts);
            assertCalls(load(DAY), start("A1"));
            assertEquals(before, draft());
        });
    }

    @Test
    @DisplayName("TC10C-24 saves performed execution and reloads same day")
    void savesPerformedExecutionAndReloadsSameDay() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            date().setText("01/12/2026");
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1.");
            assertClinicalPayload(true, true, true, "Contrast A", "10 mL", false, "");
            assertEquals(1, table().getRowCount());
            assertRow(0, "11:00", "A2", "Test Patient", "Radiograph", "R2");
        });
    }

    @Test
    @DisplayName("TC10C-25 adds incident confirmation")
    void addsIncidentConfirmation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            setIncident("Observed reaction");
            service.resultHasIncident = true;
            service.upcoming = List.of();

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1. The incident has been registered.");
            assertClinicalPayload(true, true, true, "Contrast A", "10 mL", true, "Observed reaction");
            assertEquals(0, table().getRowCount());
        });
    }

    @Test
    @DisplayName("TC10C-26 saves unperformed procedure with reason")
    void savesUnperformedProcedureWithReason() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.setRequirements(false, false);
            openSelected();
            checkBox("Procedure performed").doClick(0);
            setIncident("Patient did not attend");
            service.resultHasIncident = true;
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1. The incident has been registered.");
            assertClinicalPayload(false, false, false, "", "", true, "Patient did not attend");
        });
    }

    @Test
    @DisplayName("TC10C-27 omits values of disabled fields")
    void omitsValuesOfDisabledFields() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.setRequirements(false, false);
            openSelected();
            checkBox("Safety checks completed").setSelected(true);
            checkBox("Patient consent confirmed").setSelected(true);
            field("Contrast substance").setText("Disabled substance");
            field("Contrast dose").setText("Disabled dose");
            setIncident("Discarded description");
            checkBox("Incident").doClick(0);
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1.");
            assertClinicalPayload(true, true, false, "", "", false, "");
        });
    }

    @Test
    @DisplayName("TC10C-28 keeps draft on safety validation")
    void keepsDraftOnSafetyValidation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            checkBox("Safety checks completed").setSelected(false);
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The safety checks must be confirmed");
        });
    }

    @Test
    @DisplayName("TC10C-29 shows all validation errors and preserves draft")
    void showsAllValidationErrorsAndPreservesDraft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            field("Contrast substance").setText("");
            setIncident("");
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before,
                    "The contrast substance is required", "The incident description is required");
        });
    }

    @Test
    @DisplayName("TC10C-30 shows save access denial")
    void showsSaveAccessDenial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.saveFailure = denied();

            button("Save execution").doClick(0);

            assertCalls(load(DAY), start("A1"), save());
            assertDenied();
        });
    }

    @Test
    @DisplayName("TC10C-31 shows unexpected save error")
    void showsUnexpectedSaveError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.saveFailure = offline();

            button("Save execution").doClick(0);

            assertCalls(load(DAY), start("A1"), save());
            assertMessages("The execution could not be recorded: Offline");
        });
    }

    @Test
    @DisplayName("TC10C-32 reports validation failure refreshing after save")
    void reportsValidationFailureRefreshingAfterSave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.loadFailure = invalid("Fixture read error");

            button("Save execution").doClick(0);

            assertRefreshFailure();
        });
    }

    @Test
    @DisplayName("TC10C-33 reports unexpected failure refreshing after save")
    void reportsUnexpectedFailureRefreshingAfterSave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.loadFailure = offline();

            button("Save execution").doClick(0);

            assertRefreshFailure();
        });
    }

    @Test
    @DisplayName("TC10C-34 disables inputs when refresh is denied")
    void disablesInputsWhenRefreshIsDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.loadFailure = denied();

            button("Save execution").doClick(0);

            assertCalls(load(DAY), start("A1"), save(), load(DAY));
            assertDeniedControls();
        });
    }

    @Test
    @DisplayName("TC10C-35 runs back callback after denial")
    void runsBackCallbackAfterDenial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = denied();
            openAndLoad();

            button("Back").doClick(0);

            assertEquals(1, backs);
            assertCalls(load(DAY));
            assertTrue(prompts.isEmpty());
        });
    }

    @Test
    @DisplayName("TC10C-40 keeps draft on consent validation")
    void keepsDraftOnConsentValidation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            checkBox("Patient consent confirmed").setSelected(false);
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The patient's consent must be confirmed");
        });
    }

    @Test
    @DisplayName("TC10C-41 reload restores date of loaded list")
    void reloadRestoresDateOfLoadedList() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            date().setText("01/12/2026");
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1.");
            assertEquals("30/11/2026", date().getText());
        });
    }

    @Test
    @DisplayName("TC10C-42 shows access denied message when refresh is denied after save")
    void showsAccessDeniedMessageWhenRefreshIsDeniedAfterSave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.loadFailure = denied();

            button("Save execution").doClick(0);

            assertCalls(load(DAY), start("A1"), save(), load(DAY));
            assertDenied();
            assertFalse(screen.getStatusMessage().contains("EXE-0001"));
        });
    }

    @Test
    @DisplayName("TC10C-43 trims surrounding spaces in date field")
    void trimsSurroundingSpacesInDateField() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();
            date().setText("  30/11/2026  ");

            button("Load worklist").doClick(0);

            assertCalls(load(DAY));
            assertEquals(2, table().getRowCount());
            assertRow(0, "09:00", "A1", "Test Patient", "Radiograph", "R1");
            assertRow(1, "11:00", "A2", "Test Patient", "Radiograph", "R2");
        });
    }

    @Test
    @DisplayName("TC10C-44 trims surrounding spaces in clinical fields")
    void trimsSurroundingSpacesInClinicalFields() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            checkBox("Safety checks completed").setSelected(true);
            checkBox("Patient consent confirmed").setSelected(true);
            field("Contrast substance").setText("  Contrast A  ");
            field("Contrast dose").setText("  10 mL  ");
            setIncident("  Mild nausea  ");
            service.resultHasIncident = true;
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertClinicalPayload(true, true, true, "Contrast A", "10 mL", true, "Mild nausea");
            assertSaved("Execution EXE-0001 recorded for appointment A1. The incident has been registered.");
        });
    }

    @Test
    @DisplayName("TC10C-45 keeps success message when refresh after save is empty")
    void keepsSuccessMessageWhenRefreshAfterSaveIsEmpty() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            service.upcoming = List.of();

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1.");
            assertEquals(0, table().getRowCount());
            assertFalse(screen.getStatusMessage().contains("You have no pending procedures for this day."));
        });
    }

    @Test
    @DisplayName("TC10C-46 keeps draft on unexpected save failure")
    void keepsDraftOnUnexpectedSaveFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            setIncident("Mild nausea");
            Draft before = draft();
            service.saveFailure = offline();

            button("Save execution").doClick(0);

            assertRejectedSave(before, "The execution could not be recorded: Offline");
        });
    }

    @Test
    @DisplayName("TC10C-47 clears worklist and form on invalid date")
    void clearsWorklistAndFormOnInvalidDate() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            date().setText("30-11-2026");

            button("Load worklist").doClick(0);

            assertCalls(load(DAY), start("A1"));
            assertMessages(BAD_DATE);
            assertEquals(0, table().getRowCount());
            assertEmptyForm();
        });
    }

    @Test
    @DisplayName("TC7P-01 blocks save before confirmation when safety checks are unchecked and required")
    void blocksSaveWhenSafetyUncheckedAndRequired() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            checkBox("Safety checks completed").setSelected(false);
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The safety checks must be confirmed");
        });
    }

    @Test
    @DisplayName("TC7P-02 allows save when safety checks are unchecked and test type has blank safety info")
    void allowsSaveWhenSafetyUncheckedAndSafetyInfoBlank() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.safetyInfo = "";
            openSelected();
            fillPerformed();
            checkBox("Safety checks completed").setSelected(false);
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1.");
            assertClinicalPayload(true, false, true, "Contrast A", "10 mL", false, "");
        });
    }

    @Test
    @DisplayName("TC7P-03 blocks save before confirmation when required consent is unchecked")
    void blocksSaveWhenConsentUncheckedAndRequired() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            checkBox("Patient consent confirmed").setSelected(false);
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The patient's consent must be confirmed");
        });
    }

    @Test
    @DisplayName("TC7P-04 blocks save before confirmation when required contrast substance is blank")
    void blocksSaveWhenContrastSubstanceBlankAndRequired() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            field("Contrast substance").setText("   ");
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The contrast substance is required");
        });
    }

    @Test
    @DisplayName("TC7P-05 blocks save before confirmation when required contrast dose is blank")
    void blocksSaveWhenContrastDoseBlankAndRequired() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            field("Contrast dose").setText("   ");
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The contrast dose is required");
        });
    }

    @Test
    @DisplayName("TC7P-06 allows save when consent and contrast are not required by the test type")
    void allowsSaveWhenOptionalRequirementsAbsent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.setRequirements(false, false);
            openSelected();
            checkBox("Safety checks completed").setSelected(true);
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1.");
            assertClinicalPayload(true, true, false, "", "", false, "");
        });
    }

    @Test
    @DisplayName("TC7P-07 blocks save before confirmation when procedure is not performed and incident is unchecked")
    void blocksSaveWhenNotPerformedWithoutIncident() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            checkBox("Procedure performed").doClick(0);
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before,
                    "A procedure that was not performed needs an incident with the reason");
        });
    }

    @Test
    @DisplayName("TC7P-08 blocks save before confirmation when not performed with incident and blank description")
    void blocksSaveWhenNotPerformedWithIncidentAndBlankDescription() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            checkBox("Procedure performed").doClick(0);
            setIncident("   ");
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The incident description is required");
        });
    }

    @Test
    @DisplayName("TC7P-09 allows save when not performed with incident reason even if test type requires checks")
    void allowsSaveWhenNotPerformedWithIncidentAndReasonIgnoringClinicalRequirements() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            checkBox("Procedure performed").doClick(0);
            setIncident("Patient refused");
            service.resultHasIncident = true;
            service.upcoming = List.of(ENTRY_A2);

            button("Save execution").doClick(0);

            assertSaved("Execution EXE-0001 recorded for appointment A1. The incident has been registered.");
            assertClinicalPayload(false, false, false, "", "", true, "Patient refused");
        });
    }

    @Test
    @DisplayName("TC7P-10 blocks save before confirmation when performed with incident and blank description")
    void blocksSaveWhenPerformedWithIncidentAndBlankDescription() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            setIncident("   ");
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before, "The incident description is required");
        });
    }

    @Test
    @DisplayName("TC7P-11 blocks save before confirmation and joins all client validation errors with semicolon")
    void blocksSaveAndJoinsAllClientValidationErrorsWithSemicolon() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            setIncident("   ");
            Draft before = draft();

            button("Save execution").doClick(0);

            assertBlockedBeforeConfirmation(before,
                    "The safety checks must be confirmed",
                    "The patient's consent must be confirmed",
                    "The contrast substance is required",
                    "The contrast dose is required",
                    "The incident description is required");
        });
    }

    @Test
    @DisplayName("TC7P-12 shows a single error without a separator")
    void showsSingleErrorWithoutSeparator() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();

            screen.showErrors(List.of("The safety checks must be confirmed"));

            assertEquals("⚠ The safety checks must be confirmed", screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC7P-13 joins multiple errors with semicolon and space")
    void joinsMultipleErrorsWithSemicolonAndSpace() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            open();

            screen.showErrors(List.of("First error", "Second error"));
            assertEquals("⚠ First error; Second error", screen.getStatusMessage());

            screen.showErrors(List.of("First error", "Second error", "Third error"));
            assertEquals("⚠ First error; Second error; Third error", screen.getStatusMessage());
        });
    }

    @Test
    @DisplayName("TC7P-14 joins multiple server validation errors with semicolon after valid confirmation")
    void joinsMultipleServerValidationErrorsWithSemicolonAfterValidConfirmation() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            openSelected();
            fillPerformed();
            Draft before = draft();
            service.saveFailure = invalid(
                    "The appointment A1 is cancelled",
                    "The appointment A1 has already been executed");

            button("Save execution").doClick(0);

            assertEquals(List.of(QUESTION), prompts);
            assertCalls(load(DAY), start("A1"), save());
            assertEquals("⚠ The appointment A1 is cancelled; The appointment A1 has already been executed",
                    screen.getStatusMessage());
            assertEquals(before, draft());
            assertTrue(button("Save execution").isEnabled());
        });
    }

    private void open() {
        screen = new IU_RecordExecution(service, REQUESTER, prompt -> {
            prompts.add(prompt);
            return answer;
        }, () -> backs++);
    }

    private void openAndLoad() {
        open();
        screen.loadWorklist(DAY);
    }

    private void openSelected() {
        openAndLoad();
        select(0);
    }

    private void select(int row) {
        table().setRowSelectionInterval(row, row);
    }

    private JTable table() {
        return screen.getWorklistTable();
    }

    private JTextField date() {
        return field("Date");
    }

    private boolean hasLabel(String text) {
        return find(screen, JLabel.class, label -> text.equals(label.getText())) != null;
    }

    private JLabel label(String text) {
        JLabel label = find(screen, JLabel.class, candidate -> text.equals(candidate.getText()));
        assertNotNull(label, text);
        return label;
    }

    private JTextField field(String text) {
        return JTextField.class.cast(label(text).getLabelFor());
    }

    private JTextArea area(String text) {
        return JTextArea.class.cast(label(text).getLabelFor());
    }

    private JButton button(String text) {
        JButton button = find(screen, JButton.class, candidate -> text.equals(candidate.getText()));
        assertNotNull(button, text);
        return button;
    }

    private JCheckBox checkBox(String text) {
        JCheckBox checkBox = find(screen, JCheckBox.class, candidate -> text.equals(candidate.getText()));
        assertNotNull(checkBox, text);
        return checkBox;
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
        assertEquals(KeyEvent.VK_D, label("Date").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_L, button("Load worklist").getMnemonic());
        assertEquals(KeyEvent.VK_P, checkBox("Procedure performed").getMnemonic());
        assertEquals(KeyEvent.VK_S, checkBox("Safety checks completed").getMnemonic());
        assertEquals(KeyEvent.VK_C, checkBox("Patient consent confirmed").getMnemonic());
        assertEquals(KeyEvent.VK_U, label("Contrast substance").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_O, label("Contrast dose").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_I, checkBox("Incident").getMnemonic());
        assertEquals(KeyEvent.VK_E, label("Incident description").getDisplayedMnemonic());
        assertEquals(KeyEvent.VK_A, button("Save execution").getMnemonic());
        assertEquals(KeyEvent.VK_K, button("Back").getMnemonic());
    }

    private void assertRow(int row, String... values) {
        for (int column = 0; column < values.length; column++) {
            assertEquals(values[column], table().getValueAt(row, column), "Column " + table().getColumnName(column));
        }
    }

    private void assertRequirements(boolean consent, boolean contrast) {
        assertEquals(consent, checkBox("Patient consent confirmed").isEnabled());
        assertEquals(contrast, field("Contrast substance").isEnabled());
        assertEquals(contrast, field("Contrast dose").isEnabled());
    }

    private void assertEmptyForm() {
        assertEquals("", field("Patient").getText());
        assertEquals("", field("Test type").getText());
        assertEquals("", area("Safety information").getText());
        assertEquals("", field("Contrast substance").getText());
        assertEquals("", field("Contrast dose").getText());
        assertEquals("", area("Incident description").getText());
        for (String text : List.of("Procedure performed", "Safety checks completed", "Patient consent confirmed", "Incident")) {
            assertFalse(checkBox(text).isEnabled(), text);
        }
        assertRequirements(false, false);
        assertFalse(area("Incident description").isEnabled());
        assertFalse(button("Save execution").isEnabled());
    }

    private void assertDenied() {
        assertMessages(DENIED);
        assertDeniedControls();
    }

    private void assertDeniedControls() {
        assertEquals(0, table().getRowCount());
        assertFalse(table().isEnabled());
        assertFalse(date().isEnabled());
        assertFalse(button("Load worklist").isEnabled());
        assertEmptyForm();
        assertTrue(button("Back").isEnabled());
    }

    private void assertMessages(String... expected) {
        String actual = screen.getStatusMessage();
        for (String message : expected) {
            assertTrue(actual.contains(message), actual);
        }
    }

    private void assertSaved(String message) {
        assertEquals(List.of(QUESTION), prompts);
        assertCalls(load(DAY), start("A1"), save(), load(DAY));
        assertEquals(message, screen.getStatusMessage());
        assertEmptyForm();
    }

    private void assertRefreshFailure() {
        assertCalls(load(DAY), start("A1"), save(), load(DAY));
        assertMessages(REFRESH_FAILED);
        assertEmptyForm();
    }

    private void assertRejectedSave(Draft before, String... messages) {
        assertCalls(load(DAY), start("A1"), save());
        assertMessages(messages);
        assertEquals(before, draft());
        assertTrue(button("Save execution").isEnabled());
    }

    private void assertBlockedBeforeConfirmation(Draft before, String... expectedErrors) {
        assertTrue(prompts.isEmpty(), "Confirmation must not be asked when client validation fails");
        assertCalls(load(DAY), start("A1"));
        assertNull(service.submitted);
        assertJoinedErrors(expectedErrors);
        assertEquals(before, draft());
        assertTrue(button("Save execution").isEnabled());
    }

    private void assertJoinedErrors(String... expectedErrors) {
        String actual = screen.getStatusMessage();
        assertTrue(actual.startsWith("⚠ "), actual);
        if (expectedErrors.length == 1) {
            assertEquals("⚠ " + expectedErrors[0], actual);
            return;
        }
        List<String> parts = List.of(actual.substring("⚠ ".length()).split("; ", -1));
        assertEquals(expectedErrors.length, parts.size(), actual);
        assertEquals(Set.of(expectedErrors), Set.copyOf(parts), actual);
    }

    private void assertClinicalPayload(boolean performed, boolean safety, boolean consent, String substance,
            String dose, boolean incident, String description) {
        ProcedureExecution sent = service.submitted;
        assertNotNull(sent);
        assertEquals("A1", sent.getAppointmentId());
        assertTrue(unset(sent.getExecutionId()), "executionId belongs to the server");
        assertTrue(unset(sent.getPatientId()), "patientId belongs to the server");
        assertTrue(unset(sent.getTestTypeId()), "testTypeId belongs to the server");
        assertTrue(unset(sent.getPhysician()), "physician belongs to the server");
        assertNull(sent.getExecutedAt());
        assertEquals(performed, sent.isPerformed());
        assertEquals(safety, sent.isSafetyChecked());
        assertEquals(consent, sent.isConsentChecked());
        assertEquals(substance, sent.getContrastSubstance());
        assertEquals(dose, sent.getContrastDose());
        assertEquals(incident, sent.isIncident());
        assertEquals(description, sent.getIncidentDescription());
    }

    private static boolean unset(String text) {
        return text == null || text.isEmpty();
    }

    private void fillPerformed() {
        checkBox("Safety checks completed").setSelected(true);
        checkBox("Patient consent confirmed").setSelected(true);
        field("Contrast substance").setText("Contrast A");
        field("Contrast dose").setText("10 mL");
    }

    private void setIncident(String description) {
        checkBox("Incident").setSelected(true);
        area("Incident description").setText(description);
    }

    private Draft draft() {
        return new Draft(checkBox("Procedure performed").isSelected(), checkBox("Safety checks completed").isSelected(),
                checkBox("Patient consent confirmed").isSelected(), field("Contrast substance").getText(),
                field("Contrast dose").getText(), checkBox("Incident").isSelected(), area("Incident description").getText());
    }

    private void assertCalls(Call... calls) {
        assertEquals(List.of(calls), service.calls);
    }

    private static Call load(LocalDate date) {
        return new Call("load", REQUESTER, date);
    }

    private static Call start(String id) {
        return new Call("start", REQUESTER, id);
    }

    private static Call save() {
        return new Call("save", REQUESTER, "A1");
    }

    private static ScheduleEntry entry(String id, String room, LocalDateTime start, AppointmentStatus status) {
        Appointment appointment = new Appointment(id, "NEED-" + id, "P1", "T1", room, REQUESTER, start,
                start.plusMinutes(30), status);
        return new ScheduleEntry(appointment, "Test Patient", "Radiograph", "");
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

    private record Draft(boolean performed, boolean safety, boolean consent, String substance, String dose,
            boolean incident, String description) { }

    private record Call(String action, String requester, Object argument) { }

    /** Records component calls and supplies independently scripted worklist, form and save outcomes. */
    private static final class FakeExecutionService implements IProcedureExecutionService {
        private final List<Call> calls = new ArrayList<>();
        private List<ScheduleEntry> upcoming = List.of(ENTRY_A1, ENTRY_A2);
        private boolean consentRequired = true;
        private boolean contrastRequired = true;
        private String safetyInfo = "Check the safety checklist";
        private boolean resultHasIncident;
        private ProcedureExecution submitted;
        private Exception loadFailure;
        private Exception startFailure;
        private Exception saveFailure;

        @Override
        public List<ScheduleEntry> getMyWorklist(String requester, LocalDate date)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("load", requester, date));
            throwIfSet(loadFailure);
            return upcoming;
        }

        @Override
        public ExecutionFormView startExecution(String requester, String id)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("start", requester, id));
            throwIfSet(startFailure);
            Appointment appointment = upcoming.stream().map(ScheduleEntry::getAppointment)
                    .filter(candidate -> candidate.getAppointmentId().equals(id)).findFirst().orElseThrow();
            TestType type = new TestType("T1", "Radiograph", "Imaging", "R1", 30, "", contrastRequired,
                    consentRequired, safetyInfo, "ROUTINE", false, true);
            return new ExecutionFormView(appointment, PATIENT, type);
        }

        @Override
        public ProcedureExecution recordExecution(String requester, ProcedureExecution execution)
                throws AccessDeniedException, ValidationException {
            calls.add(new Call("save", requester, execution.getAppointmentId()));
            submitted = execution;
            throwIfSet(saveFailure);
            return new ProcedureExecution("EXE-0001", execution.getAppointmentId(), "P1", "T1", requester,
                    DAY.atTime(9, 30), execution.isPerformed(), execution.isSafetyChecked(), execution.isConsentChecked(),
                    execution.getContrastSubstance(), execution.getContrastDose(), resultHasIncident,
                    execution.getIncidentDescription());
        }

        private void setRequirements(boolean consent, boolean contrast) {
            consentRequired = consent;
            contrastRequired = contrast;
        }

        private static void throwIfSet(Exception failure) throws AccessDeniedException, ValidationException {
            if (failure instanceof AccessDeniedException denied) {
                throw denied;
            }
            if (failure instanceof ValidationException invalid) {
                throw invalid;
            }
            if (failure instanceof RuntimeException unexpected) {
                throw unexpected;
            }
        }
    }
}
