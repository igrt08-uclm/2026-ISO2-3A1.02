package es.uclm.esi.iso2.client.portal.presentation;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.CANCELLED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.EXECUTED;
import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.RESCHEDULED;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.CARE_QUALITY;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.COMMUNICATION;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.FACILITIES;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.WAITING_TIME;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.portal.contracts.IPatientFeedbackService;
import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import es.uclm.esi.iso2.common.portal.domain.SurveyAspect;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Exercises the UC04 patient feedback panel on the EDT without opening a window. */
class IU_PatientFeedbackTest {
    private static final String REQUESTER = "patient";
    private static final String EMPTY = "You have no appointments available for feedback.";
    private static final String DENIED = "Access denied: you do not have permission to use the patient portal.";
    private static final String REFRESH_FAILED = "Feedback submitted, but the appointment list could not be refreshed.";
    private static final String DESCRIPTION = "Long delay at reception";
    private static final String COMMENTS = "Very attentive staff";
    private static final LocalDateTime SUBMITTED_AT = LocalDateTime.of(2026, 11, 29, 10, 0);

    private static final PatientAppointmentView A1 = view("A1", LocalDateTime.of(2026, 11, 28, 9, 0),
            "R1", "Radiograph", BOOKED);
    private static final PatientAppointmentView A2 = view("A2", LocalDateTime.of(2026, 12, 2, 11, 0),
            "R2", "Ultrasound", RESCHEDULED);
    private static final PatientAppointmentView A3 = view("A3", LocalDateTime.of(2026, 12, 3, 12, 0),
            "R3", "MRI", CANCELLED);
    private static final PatientAppointmentView A4 = view("A4", LocalDateTime.of(2026, 11, 27, 8, 30),
            "R1", "CT Scan", EXECUTED);

    private final FakeService service = new FakeService();
    private int backs;

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC04C-05 loads appointments in service order")
    void loadsAppointmentsInServiceOrder() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.appointments = List.of(A3, A2, A1, A4);

            IU_PatientFeedback screen = open();

            JTable table = screen.getAppointmentsTable();
            assertEquals(List.of("load:" + REQUESTER), service.calls);
            assertNotNull(component(screen, JLabel.class,
                    label -> "Incident Reports & Satisfaction Surveys".equals(label.getText())));
            assertEquals(5, table.getColumnCount());
            List<String> columns = new ArrayList<>();
            for (int col = 0; col < table.getColumnCount(); col++) {
                columns.add(table.getColumnName(col));
                for (int row = 0; row < table.getRowCount(); row++) {
                    assertFalse(table.isCellEditable(row, col));
                }
            }
            assertEquals(List.of("ID", "Date & Time", "Test Type", "Room", "Status"), columns);
            assertEquals(ListSelectionModel.SINGLE_SELECTION, table.getSelectionModel().getSelectionMode());
            assertEquals(4, table.getRowCount());
            assertRowPrefix(table, 0, "A3", "03/12/2026 12:00", "MRI", "R3");
            assertRowPrefix(table, 1, "A2", "02/12/2026 11:00", "Ultrasound", "R2");
            assertRowPrefix(table, 2, "A1", "28/11/2026 09:00", "Radiograph", "R1");
            assertRowPrefix(table, 3, "A4", "27/11/2026 08:30", "CT Scan", "R1");
            for (int row = 0; row < 4; row++) {
                assertNotNull(table.getValueAt(row, 4), "Status populated");
            }
            JTabbedPane tabs = tabs(screen);
            assertEquals(2, tabs.getTabCount());
            assertEquals("Incident report", tabs.getTitleAt(0));
            assertEquals("Satisfaction survey", tabs.getTitleAt(1));
            assertNotNull(component(tabs.getComponentAt(0), JLabel.class, l -> "Description".equals(l.getText())));
            assertNotNull(component(tabs.getComponentAt(1), JLabel.class, l -> "Care quality (1\u20135)".equals(l.getText())));
            assertNotNull(component(tabs.getComponentAt(1), JLabel.class, l -> "Waiting time (1\u20135)".equals(l.getText())));
            assertNotNull(component(tabs.getComponentAt(1), JLabel.class, l -> "Communication (1\u20135)".equals(l.getText())));
            assertNotNull(component(tabs.getComponentAt(1), JLabel.class, l -> "Facilities (1\u20135)".equals(l.getText())));
            assertNotNull(component(tabs.getComponentAt(1), JLabel.class, l -> "Comments (optional)".equals(l.getText())));
            List<JComboBox<?>> combos = ratingCombos(screen);
            assertEquals(4, combos.size());
            for (JComboBox<?> combo : combos) {
                assertEquals("", combo.getSelectedItem());
                assertEquals(6, combo.getItemCount());
                assertEquals("", combo.getItemAt(0));
                assertEquals("1", combo.getItemAt(1));
                assertEquals("5", combo.getItemAt(5));
            }
        });
    }

    @Test
    @DisplayName("TC04C-06 shows empty list message")
    void showsEmptyListMessage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.appointments = List.of();

            IU_PatientFeedback screen = open();

            assertEquals(List.of("load:" + REQUESTER), service.calls);
            assertEmptyState(screen);
        });
    }

    @Test
    @DisplayName("TC04C-07 clears stale rows on denied load")
    void clearsStaleRowsOnDeniedLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();
            service.loadFailure = denied();

            screen.loadData();

            assertEquals(List.of("load:" + REQUESTER, "load:" + REQUESTER), service.calls);
            assertDenied(screen);
        });
    }

    @Test
    @DisplayName("TC04C-08 shows validation error on load")
    void showsValidationErrorOnLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = invalid("No patient record is linked to this user account");

            IU_PatientFeedback screen = open();

            assertEquals(List.of("load:" + REQUESTER), service.calls);
            assertEquals(0, screen.getAppointmentsTable().getRowCount());
            assertError(screen, "No patient record is linked to this user account");
        });
    }

    @Test
    @DisplayName("TC04C-09 shows unexpected error on load")
    void showsUnexpectedErrorOnLoad() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = offline();

            IU_PatientFeedback screen = open();

            assertEquals(List.of("load:" + REQUESTER), service.calls);
            assertError(screen, "Offline");
        });
    }

    @Test
    @DisplayName("TC04C-10 recovers from denied load with appointments")
    void recoversFromDeniedLoadWithAppointments() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();
            service.loadFailure = denied();
            screen.loadData();
            service.loadFailure = null;
            service.appointments = List.of(A4);

            screen.loadData();
            select(screen, 0);

            assertEquals(3, service.calls.size());
            assertEquals(1, screen.getAppointmentsTable().getRowCount());
            assertEquals("A4", screen.getAppointmentsTable().getValueAt(0, 0));
            assertSubmitButtons(screen, true, true);
        });
    }

    @Test
    @DisplayName("TC04C-11 recovers from denied load with empty list")
    void recoversFromDeniedLoadWithEmptyList() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();
            service.loadFailure = denied();
            screen.loadData();
            service.loadFailure = null;
            service.appointments = List.of();

            screen.loadData();

            assertEquals(3, service.calls.size());
            assertEmptyState(screen);
            assertTrue(backButton(screen).isEnabled());
        });
    }

    @Test
    @DisplayName("TC04C-12 disables submit buttons without selection")
    void disablesSubmitButtonsWithoutSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = open();

            screen.getIncidentButton().doClick(0);
            screen.getSurveyButton().doClick(0);

            assertSubmitButtons(screen, false, false);
            assertButton(screen.getIncidentButton(), "Submit incident report", KeyEvent.VK_I);
            assertButton(screen.getSurveyButton(), "Submit satisfaction survey", KeyEvent.VK_S);
            assertButton(backButton(screen), "Back", KeyEvent.VK_K);
            assertTrue(backButton(screen).isEnabled());
            assertEquals(List.of("load:" + REQUESTER), service.calls);
        });
    }

    @Test
    @DisplayName("TC04C-13 enables submit buttons for any selected appointment")
    void enablesSubmitButtonsForAnySelectedAppointment() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.appointments = List.of(A1, A2, A3);
            IU_PatientFeedback screen = open();

            for (int row = 0; row < 3; row++) {
                select(screen, row);
                assertSubmitButtons(screen, true, true);
            }
            assertEquals(List.of("load:" + REQUESTER), service.calls);
        });
    }

    @Test
    @DisplayName("TC04C-14 disables submit buttons when selection cleared")
    void disablesSubmitButtonsWhenSelectionCleared() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();

            screen.getAppointmentsTable().clearSelection();

            assertSubmitButtons(screen, false, false);
            assertEquals(List.of("load:" + REQUESTER), service.calls);
        });
    }

    @Test
    @DisplayName("TC04C-15 runs back callback when access is denied")
    void runsBackCallbackWhenAccessIsDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.loadFailure = denied();
            IU_PatientFeedback screen = open();

            backButton(screen).doClick(0);

            assertEquals(1, backs);
            assertEquals(List.of("load:" + REQUESTER), service.calls);
        });
    }

    @Test
    @DisplayName("TC04C-16 submits incident report, clears form and reloads")
    void submitsIncidentReportClearsFormAndReloads() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();
            descriptionArea(screen).setText(DESCRIPTION);

            screen.getIncidentButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "incident:" + REQUESTER + ":A1", "load:" + REQUESTER),
                    service.calls);
            assertEquals(DESCRIPTION, service.lastDescription);
            assertEquals("", descriptionArea(screen).getText());
            assertSuccess(screen, "Incident report INC-0001 submitted.");
        });
    }

    @Test
    @DisplayName("TC04C-17 shows blank incident description error and keeps field")
    void showsBlankIncidentDescriptionErrorAndKeepsField() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.incidentFailure = invalid("The incident description is required");
            IU_PatientFeedback screen = openWithFirstSelected();
            descriptionArea(screen).setText("   ");

            screen.getIncidentButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "incident:" + REQUESTER + ":A1"), service.calls);
            assertEquals("   ", service.lastDescription);
            assertEquals("   ", descriptionArea(screen).getText());
            assertError(screen, "The incident description is required");
        });
    }

    @Test
    @DisplayName("TC04C-18 shows overlong incident description error and keeps field")
    void showsOverlongIncidentDescriptionErrorAndKeepsField() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String overlong = "x".repeat(1001);
            service.incidentFailure = invalid("The incident description must be at most 1000 characters");
            IU_PatientFeedback screen = openWithFirstSelected();
            descriptionArea(screen).setText(overlong);

            screen.getIncidentButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "incident:" + REQUESTER + ":A1"), service.calls);
            assertEquals(overlong, service.lastDescription);
            assertEquals(overlong, descriptionArea(screen).getText());
            assertError(screen, "The incident description must be at most 1000 characters");
        });
    }

    @Test
    @DisplayName("TC04C-19 shows unknown appointment incident error and keeps field")
    void showsUnknownAppointmentIncidentErrorAndKeepsField() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.incidentFailure = invalid("The appointment A1 was not found for your account");
            IU_PatientFeedback screen = openWithFirstSelected();
            descriptionArea(screen).setText(DESCRIPTION);

            screen.getIncidentButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "incident:" + REQUESTER + ":A1"), service.calls);
            assertEquals(DESCRIPTION, descriptionArea(screen).getText());
            assertError(screen, "The appointment A1 was not found for your account");
        });
    }

    @Test
    @DisplayName("TC04C-20 shows incident access denied")
    void showsIncidentAccessDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.incidentFailure = denied();
            IU_PatientFeedback screen = openWithFirstSelected();
            descriptionArea(screen).setText(DESCRIPTION);

            screen.getIncidentButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "incident:" + REQUESTER + ":A1"), service.calls);
            assertDenied(screen);
        });
    }

    @Test
    @DisplayName("TC04C-21 shows incident refresh failure")
    void showsIncidentRefreshFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();
            descriptionArea(screen).setText(DESCRIPTION);
            service.loadFailure = invalid("Temporary error");

            screen.getIncidentButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "incident:" + REQUESTER + ":A1", "load:" + REQUESTER),
                    service.calls);
            assertEquals("", descriptionArea(screen).getText());
            assertError(screen, REFRESH_FAILED);
        });
    }

    @Test
    @DisplayName("TC04C-22 shows unexpected incident error and keeps field")
    void showsUnexpectedIncidentErrorAndKeepsField() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.incidentFailure = offline();
            IU_PatientFeedback screen = openWithFirstSelected();
            descriptionArea(screen).setText(DESCRIPTION);

            screen.getIncidentButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "incident:" + REQUESTER + ":A1"), service.calls);
            assertEquals(DESCRIPTION, descriptionArea(screen).getText());
            assertError(screen, "Offline");
        });
    }

    @Test
    @DisplayName("TC04C-23 submits satisfaction survey, clears form and reloads")
    void submitsSatisfactionSurveyClearsFormAndReloads() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "5", "4", "3", "2");
            commentsArea(screen).setText(COMMENTS);

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1", "load:" + REQUESTER),
                    service.calls);
            Map<SurveyAspect, Integer> expectedRatings = new EnumMap<>(SurveyAspect.class);
            expectedRatings.put(CARE_QUALITY, 5);
            expectedRatings.put(WAITING_TIME, 4);
            expectedRatings.put(COMMUNICATION, 3);
            expectedRatings.put(FACILITIES, 2);
            assertEquals(expectedRatings, service.lastRatings);
            assertEquals(COMMENTS, service.lastComments);
            assertEquals("", commentsArea(screen).getText());
            for (JComboBox<?> combo : ratingCombos(screen)) {
                assertEquals("", combo.getSelectedItem());
            }
            assertSuccess(screen, "Satisfaction survey SRV-0001 submitted. Thank you for your feedback.");
        });
    }

    @Test
    @DisplayName("TC04C-24 submits satisfaction survey with empty comments")
    void submitsSatisfactionSurveyWithEmptyComments() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.nextSurveyId = "SRV-0002";
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "1", "5", "4", "3");
            commentsArea(screen).setText("");

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1", "load:" + REQUESTER),
                    service.calls);
            assertEquals("", service.lastComments);
            for (JComboBox<?> combo : ratingCombos(screen)) {
                assertEquals("", combo.getSelectedItem());
            }
            assertSuccess(screen, "Satisfaction survey SRV-0002 submitted. Thank you for your feedback.");
        });
    }

    @Test
    @DisplayName("TC04C-25 sends null for unselected rating combo and keeps fields on error")
    void sendsNullForUnselectedRatingComboAndKeepsFieldsOnError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.surveyFailure = invalid("A rating for every aspect is required");
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "5", "4", "3", "");
            commentsArea(screen).setText(COMMENTS);

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1"), service.calls);
            assertEquals(5, service.lastRatings.get(CARE_QUALITY));
            assertEquals(4, service.lastRatings.get(WAITING_TIME));
            assertEquals(3, service.lastRatings.get(COMMUNICATION));
            assertTrue(service.lastRatings.containsKey(FACILITIES));
            assertNull(service.lastRatings.get(FACILITIES));
            assertError(screen, "A rating for every aspect is required");
            assertEquals("5", ratingCombos(screen).get(0).getSelectedItem());
            assertEquals("", ratingCombos(screen).get(3).getSelectedItem());
            assertEquals(COMMENTS, commentsArea(screen).getText());
        });
    }

    @Test
    @DisplayName("TC04C-26 shows cancelled appointment survey error")
    void showsCancelledAppointmentSurveyError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.appointments = List.of(A3);
            service.surveyFailure = invalid("Cancelled appointments cannot receive a satisfaction survey");
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "4", "4", "4", "4");

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A3"), service.calls);
            assertError(screen, "Cancelled appointments cannot receive a satisfaction survey");
            assertEquals("4", ratingCombos(screen).get(0).getSelectedItem());
        });
    }

    @Test
    @DisplayName("TC04C-27 shows not-past appointment survey error")
    void showsNotPastAppointmentSurveyError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.appointments = List.of(A2);
            service.surveyFailure = invalid("Satisfaction surveys can only be submitted for past appointments");
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "4", "4", "4", "4");

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A2"), service.calls);
            assertError(screen, "Satisfaction surveys can only be submitted for past appointments");
            assertEquals("4", ratingCombos(screen).get(0).getSelectedItem());
        });
    }

    @Test
    @DisplayName("TC04C-28 shows duplicate survey error")
    void showsDuplicateSurveyError() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.surveyFailure = invalid("A satisfaction survey has already been submitted for this appointment");
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "5", "5", "5", "5");

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1"), service.calls);
            assertError(screen, "A satisfaction survey has already been submitted for this appointment");
            assertEquals("5", ratingCombos(screen).get(0).getSelectedItem());
        });
    }

    @Test
    @DisplayName("TC04C-29 shows multiple survey errors together and keeps fields")
    void showsMultipleSurveyErrorsTogetherAndKeepsFields() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String overlong = "c".repeat(1001);
            service.surveyFailure = invalid(
                    "A rating for every aspect is required",
                    "Comments must be at most 1000 characters");
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "5", "", "4", "3");
            commentsArea(screen).setText(overlong);

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1"), service.calls);
            assertNull(service.lastRatings.get(WAITING_TIME));
            assertEquals(overlong, service.lastComments);
            assertError(screen, "A rating for every aspect is required", "Comments must be at most 1000 characters");
            assertEquals("5", ratingCombos(screen).get(0).getSelectedItem());
            assertEquals("", ratingCombos(screen).get(1).getSelectedItem());
            assertEquals(overlong, commentsArea(screen).getText());
        });
    }

    @Test
    @DisplayName("TC04C-30 shows survey access denied")
    void showsSurveyAccessDenied() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.surveyFailure = denied();
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "5", "4", "3", "2");

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1"), service.calls);
            assertDenied(screen);
        });
    }

    @Test
    @DisplayName("TC04C-31 shows survey refresh failure")
    void showsSurveyRefreshFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "5", "4", "3", "2");
            commentsArea(screen).setText(COMMENTS);
            service.loadFailure = denied();

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1", "load:" + REQUESTER),
                    service.calls);
            assertEquals("", commentsArea(screen).getText());
            for (JComboBox<?> combo : ratingCombos(screen)) {
                assertEquals("", combo.getSelectedItem());
            }
            assertError(screen, REFRESH_FAILED);
        });
    }

    @Test
    @DisplayName("TC04C-32 shows unexpected survey error and keeps fields")
    void showsUnexpectedSurveyErrorAndKeepsFields() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            service.surveyFailure = offline();
            IU_PatientFeedback screen = openWithFirstSelected();
            setRatings(screen, "5", "4", "3", "2");
            commentsArea(screen).setText(COMMENTS);

            screen.getSurveyButton().doClick(0);

            assertEquals(List.of("load:" + REQUESTER, "survey:" + REQUESTER + ":A1"), service.calls);
            assertError(screen, "Offline");
            assertEquals("5", ratingCombos(screen).get(0).getSelectedItem());
            assertEquals(COMMENTS, commentsArea(screen).getText());
        });
    }

    private IU_PatientFeedback open() {
        return new IU_PatientFeedback(service, REQUESTER, () -> backs++);
    }

    private IU_PatientFeedback openWithFirstSelected() {
        IU_PatientFeedback screen = open();
        select(screen, 0);
        return screen;
    }

    private static void select(IU_PatientFeedback screen, int row) {
        screen.getAppointmentsTable().setRowSelectionInterval(row, row);
    }

    private static void assertRowPrefix(JTable table, int row, String... expected) {
        for (int col = 0; col < expected.length; col++) {
            assertEquals(expected[col], table.getValueAt(row, col), table.getColumnName(col));
        }
    }

    private static void assertSubmitButtons(IU_PatientFeedback screen, boolean incident, boolean survey) {
        assertEquals(incident, screen.getIncidentButton().isEnabled(), "Submit incident report");
        assertEquals(survey, screen.getSurveyButton().isEnabled(), "Submit satisfaction survey");
    }

    private static void assertEmptyState(IU_PatientFeedback screen) {
        assertEquals(0, screen.getAppointmentsTable().getRowCount());
        assertEquals(EMPTY, screen.getStatusMessage());
        assertEquals(new JLabel().getForeground(), statusColor(screen));
        assertSubmitButtons(screen, false, false);
    }

    private static void assertDenied(IU_PatientFeedback screen) {
        assertError(screen, DENIED);
        assertEquals(0, screen.getAppointmentsTable().getRowCount());
        assertEquals(-1, screen.getAppointmentsTable().getSelectedRow());
        assertSubmitButtons(screen, false, false);
        assertTrue(backButton(screen).isEnabled());
    }

    private static void assertError(IU_PatientFeedback screen, String... expectedMessages) {
        String actual = screen.getStatusMessage();
        for (String message : expectedMessages) {
            assertTrue(actual.contains(message), actual);
        }
        Color color = statusColor(screen);
        assertTrue(color.getRed() > color.getGreen() && color.getRed() > color.getBlue(), "Error is red");
    }

    private static void assertSuccess(IU_PatientFeedback screen, String expected) {
        assertEquals(expected, screen.getStatusMessage());
        Color color = statusColor(screen);
        assertTrue(color.getGreen() > color.getRed() && color.getGreen() > color.getBlue(), "Success is green");
    }

    private static void assertButton(JButton button, String label, int mnemonic) {
        assertEquals(label, button.getText());
        assertEquals(mnemonic, button.getMnemonic());
    }

    private static JTabbedPane tabs(IU_PatientFeedback screen) {
        JTabbedPane pane = component(screen, JTabbedPane.class, candidate -> true);
        assertNotNull(pane, "Tabs");
        return pane;
    }

    private static JTextArea descriptionArea(IU_PatientFeedback screen) {
        JTextArea area = component(tabs(screen).getComponentAt(0), JTextArea.class, candidate -> true);
        assertNotNull(area, "Description text area");
        return area;
    }

    private static JTextArea commentsArea(IU_PatientFeedback screen) {
        JTextArea area = component(tabs(screen).getComponentAt(1), JTextArea.class, candidate -> true);
        assertNotNull(area, "Comments text area");
        return area;
    }

    private static List<JComboBox<?>> ratingCombos(IU_PatientFeedback screen) {
        List<JComboBox<?>> result = new ArrayList<>();
        collectComponents(tabs(screen).getComponentAt(1), JComboBox.class, result);
        return result;
    }

    private static void setRatings(IU_PatientFeedback screen, String... values) {
        List<JComboBox<?>> combos = ratingCombos(screen);
        assertEquals(values.length, combos.size());
        for (int index = 0; index < values.length; index++) {
            combos.get(index).setSelectedItem(values[index]);
        }
    }

    private static JButton backButton(IU_PatientFeedback screen) {
        JButton button = component(screen, JButton.class, candidate -> "Back".equals(candidate.getText()));
        assertNotNull(button, "Back button");
        return button;
    }

    private static Color statusColor(IU_PatientFeedback screen) {
        JLabel label = component(screen, JLabel.class, candidate -> screen.getStatusMessage().equals(candidate.getText()));
        assertNotNull(label, "Status label");
        return label.getForeground();
    }

    private static <T extends Component> T component(Component root, Class<T> type, Predicate<T> matches) {
        if (type.isInstance(root) && matches.test(type.cast(root))) {
            return type.cast(root);
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                T match = component(child, type, matches);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Component> void collectComponents(Component root, Class<?> type, List<T> out) {
        if (type.isInstance(root)) {
            out.add((T) root);
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                collectComponents(child, type, out);
            }
        }
    }

    private static PatientAppointmentView view(String id, LocalDateTime start, String room, String testName,
            AppointmentStatus status) {
        Appointment appointment = new Appointment(id, "NEED-" + id, "P1", "T-" + id, room, "physician",
                start, start.plusMinutes(30), status, false);
        return new PatientAppointmentView(appointment, testName, "", false);
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException(REQUESTER);
    }

    private static ValidationException invalid(String... messages) {
        return new ValidationException(List.of(messages));
    }

    private static IllegalStateException offline() {
        return new IllegalStateException("Offline");
    }

    /** Hand-written fake of {@link IPatientFeedbackService} returning scripted outcomes. */
    private static final class FakeService implements IPatientFeedbackService {
        private final List<String> calls = new ArrayList<>();
        private List<PatientAppointmentView> appointments = List.of(A1);
        private Exception loadFailure;
        private Exception incidentFailure;
        private Exception surveyFailure;
        private String nextReportId = "INC-0001";
        private String nextSurveyId = "SRV-0001";
        private String lastDescription;
        private Map<SurveyAspect, Integer> lastRatings;
        private String lastComments;

        @Override
        public List<PatientAppointmentView> getMyAppointments(String requester)
                throws AccessDeniedException, ValidationException {
            calls.add("load:" + requester);
            throwIfSet(loadFailure);
            return appointments;
        }

        @Override
        public IncidentReport submitIncidentReport(String requester, String appointmentId, String description)
                throws AccessDeniedException, ValidationException {
            calls.add("incident:" + requester + ":" + appointmentId);
            lastDescription = description;
            throwIfSet(incidentFailure);
            return new IncidentReport(nextReportId, appointmentId, "P1", SUBMITTED_AT, description);
        }

        @Override
        public SatisfactionSurvey submitSatisfactionSurvey(String requester, String appointmentId,
                Map<SurveyAspect, Integer> ratings, String comments)
                throws AccessDeniedException, ValidationException {
            calls.add("survey:" + requester + ":" + appointmentId);
            lastRatings = ratings == null ? null : new EnumMap<>(ratings);
            lastComments = comments;
            throwIfSet(surveyFailure);
            return new SatisfactionSurvey(nextSurveyId, appointmentId, "P1", SUBMITTED_AT, ratings, comments);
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
