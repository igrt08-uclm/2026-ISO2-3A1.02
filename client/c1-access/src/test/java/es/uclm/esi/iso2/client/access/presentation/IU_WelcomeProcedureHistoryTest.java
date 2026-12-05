package es.uclm.esi.iso2.client.access.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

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

/** Tests of the button of UC03 in the welcome panel (TC03C-20 of UC03-client-test-design.md). */
class IU_WelcomeProcedureHistoryTest {
    private static final Permission PORTAL = new Permission("USE_PATIENT_PORTAL", "Use the patient portal");
    private static final Permission MANAGE = new Permission("MANAGE_APPOINTMENTS", "Manage appointments");
    private static final UserAccount PATIENT = new UserAccount("jfernandez", "Juan Fernandez", "patient@example.com",
            true, List.of(), "P-0001");

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC03C-20 shows the My Procedure History button to a patient and opens the screen")
    void showsTheButtonAndInvokesTheCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};
            IU_Welcome welcome = welcome(List.of(PORTAL), () -> opened[0]++);

            JButton history = historyButton(welcome);
            assertNotNull(history);
            history.doClick(0);

            assertEquals(KeyEvent.VK_H, history.getMnemonic());
            assertEquals(1, opened[0]);
            List<String> labels = buttons(welcome).stream().map(JButton::getText).toList();
            assertEquals("Log out", labels.get(labels.size() - 1));
            assertEquals("My Procedure History", labels.get(labels.size() - 2));
        });
    }

    @Test
    @DisplayName("TC03C-20 hides the My Procedure History button without the permission")
    void hidesTheButtonWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertNull(historyButton(welcome(List.of(MANAGE), () -> { }))));
    }

    @Test
    @DisplayName("TC03C-20 hides the My Procedure History button without callback")
    void hidesTheButtonWithoutCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertNull(historyButton(welcome(List.of(PORTAL), null))));
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openHistory) {
        return new IU_Welcome(PATIENT, () -> { }, null, permissions, null, null, null, null, null, null, null, null,
                null, null, () -> { }, () -> { }, null, null, null, null, openHistory, null, null, null);
    }

    private static List<JButton> buttons(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents()).filter(JButton.class::isInstance).map(JButton.class::cast)
                .toList();
    }

    private static JButton historyButton(IU_Welcome welcome) {
        return buttons(welcome).stream().filter(button -> "My Procedure History".equals(button.getText()))
                .findFirst().orElse(null);
    }
}
