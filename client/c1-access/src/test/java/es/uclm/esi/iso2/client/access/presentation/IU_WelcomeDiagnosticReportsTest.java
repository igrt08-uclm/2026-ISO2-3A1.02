package es.uclm.esi.iso2.client.access.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies permission and callback gating for the UC09 button in the Welcome panel. */
class IU_WelcomeDiagnosticReportsTest {
    private static final Permission WRITE = new Permission("WRITE_REPORTS", "Write diagnostic reports");
    private static final Permission RECORD = new Permission("RECORD_EXECUTIONS", "Record procedure executions");
    private static final Permission PORTAL = new Permission("USE_PATIENT_PORTAL", "Use patient portal");
    private static final UserAccount PHYSICIAN = new UserAccount("p1", "Test Physician", "physician@example.com",
            true, List.of());

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC09C-43 shows diagnostic reports and invokes callback")
    void showsDiagnosticReportsAndInvokesCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};
            IU_Welcome welcome = welcome(List.of(RECORD, WRITE, PORTAL), () -> opened[0]++);

            JButton reports = reportsButton(welcome);
            assertNotNull(reports);
            reports.doClick(0);

            assertEquals(KeyEvent.VK_G, reports.getMnemonic());
            assertEquals(1, opened[0]);
            List<String> labels = buttons(welcome).stream().map(JButton::getText).toList();
            int position = labels.indexOf("Diagnostic reports");
            assertTrue(position > 0 && position < labels.size() - 2);
            assertEquals("Record execution", labels.get(position - 1));
            assertEquals("My appointments", labels.get(position + 1));
            assertEquals("Log out", labels.get(position + 2));
        });
    }

    @Test
    @DisplayName("TC09C-44 hides diagnostic reports without permission")
    void hidesDiagnosticReportsWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};

            IU_Welcome welcome = welcome(List.of(RECORD), () -> opened[0]++);

            assertNull(reportsButton(welcome));
            assertEquals(0, opened[0]);
        });
    }

    @Test
    @DisplayName("TC09C-45 hides diagnostic reports without callback")
    void hidesDiagnosticReportsWithoutCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Permission> permissions = List.of(RECORD, WRITE);

            IU_Welcome welcome = welcome(permissions, null);

            assertNull(reportsButton(welcome));
        });
    }

    @Test
    @DisplayName("TC09C-46 keeps previous welcome constructor working")
    void keepsPreviousWelcomeConstructorWorking() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] logouts = {0};
            IU_Welcome welcome = new IU_Welcome(PHYSICIAN, () -> logouts[0]++, null, List.of(WRITE), null, null, null,
                    null, null, null, null, null, null, null, null);

            buttons(welcome).stream().filter(button -> "Log out".equals(button.getText()))
                    .findFirst().orElseThrow().doClick(0);

            assertNull(reportsButton(welcome));
            assertEquals(1, logouts[0]);
        });
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openReports) {
        return new IU_Welcome(PHYSICIAN, () -> { }, null, permissions, null, null, null, null, null, null, null, null,
                null, () -> { }, () -> { }, null, openReports);
    }

    private static List<JButton> buttons(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents()).filter(JButton.class::isInstance).map(JButton.class::cast).toList();
    }

    private static JButton reportsButton(IU_Welcome welcome) {
        return buttons(welcome).stream().filter(button -> "Diagnostic reports".equals(button.getText()))
                .findFirst().orElse(null);
    }
}
