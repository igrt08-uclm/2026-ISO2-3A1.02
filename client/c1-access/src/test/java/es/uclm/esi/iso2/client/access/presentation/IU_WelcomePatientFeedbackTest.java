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

/** Verifies permission and callback gating for the UC04 button in the Welcome panel. */
class IU_WelcomePatientFeedbackTest {
    private static final Permission PORTAL = new Permission("USE_PATIENT_PORTAL", "Use the patient portal");
    private static final Permission MANAGE = new Permission("MANAGE_APPOINTMENTS", "Manage appointments");
    private static final UserAccount PATIENT = new UserAccount("jfernandez", "Juan Fernandez", "patient@example.com",
            true, List.of(), "P-0001");

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC04C-33 shows patient feedback button and invokes callback")
    void showsPatientFeedbackAndInvokesCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};
            IU_Welcome welcome = welcome(List.of(PORTAL), () -> opened[0]++);

            JButton feedback = feedbackButton(welcome);
            assertNotNull(feedback);
            feedback.doClick(0);

            assertEquals(KeyEvent.VK_S, feedback.getMnemonic());
            assertEquals(1, opened[0]);
            List<String> labels = buttons(welcome).stream().map(JButton::getText).toList();
            int position = labels.indexOf("Incidents & surveys");
            assertTrue(position > 0 && position < labels.size() - 1);
            assertEquals("My appointments", labels.get(position - 1));
            assertEquals("Log out", labels.get(position + 1));
        });
    }

    @Test
    @DisplayName("TC04C-34 hides patient feedback button without permission")
    void hidesPatientFeedbackWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};

            IU_Welcome welcome = welcome(List.of(MANAGE), () -> opened[0]++);

            assertNull(feedbackButton(welcome));
            assertEquals(0, opened[0]);
        });
    }

    @Test
    @DisplayName("TC04C-35 hides patient feedback button without callback")
    void hidesPatientFeedbackWithoutCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Permission> permissions = List.of(PORTAL);

            IU_Welcome welcome = welcome(permissions, null);

            assertNull(feedbackButton(welcome));
        });
    }

    @Test
    @DisplayName("TC04C-36 keeps previous welcome constructor working")
    void keepsPreviousWelcomeConstructorWorking() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] logouts = {0};
            IU_Welcome welcome = new IU_Welcome(PATIENT, () -> logouts[0]++, null, List.of(PORTAL), null, null,
                    null, null, null, null, null, null, null, null, () -> { });

            buttons(welcome).stream().filter(button -> "Log out".equals(button.getText()))
                    .findFirst().orElseThrow().doClick(0);

            assertNull(feedbackButton(welcome));
            assertEquals(1, logouts[0]);
        });
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openFeedback) {
        return new IU_Welcome(PATIENT, () -> { }, null, permissions, null, null, null, null, null, null, null, null,
                null, null, () -> { }, openFeedback);
    }

    private static List<JButton> buttons(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents()).filter(JButton.class::isInstance).map(JButton.class::cast).toList();
    }

    private static JButton feedbackButton(IU_Welcome welcome) {
        return buttons(welcome).stream().filter(button -> "Incidents & surveys".equals(button.getText()))
                .findFirst().orElse(null);
    }
}
