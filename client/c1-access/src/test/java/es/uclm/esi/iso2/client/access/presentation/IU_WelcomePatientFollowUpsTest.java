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

/** Verifies permission and callback gating for the UC05 button in the Welcome panel. */
class IU_WelcomePatientFollowUpsTest {
    private static final Permission PORTAL = new Permission("USE_PATIENT_PORTAL", "Use the patient portal");
    private static final Permission MANAGE = new Permission("MANAGE_APPOINTMENTS", "Manage appointments");
    private static final UserAccount PATIENT = new UserAccount("jfernandez", "Juan Fernandez", "patient@example.com",
            true, List.of(), "P-0001");

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC05C-23 shows My Follow-ups button and invokes callback")
    void showsMyFollowUpsAndInvokesCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};
            IU_Welcome welcome = welcome(List.of(PORTAL), () -> opened[0]++);

            JButton followUps = followUpsButton(welcome);
            assertNotNull(followUps, "Expected button 'My Follow-ups' per Design #279 #13");
            followUps.doClick(0);

            assertEquals(KeyEvent.VK_U, followUps.getMnemonic());
            assertEquals(1, opened[0]);
            List<String> labels = buttons(welcome).stream().map(JButton::getText).toList();
            int position = labels.indexOf("My Follow-ups");
            assertTrue(position > 0 && position < labels.size() - 1);
            assertEquals("Incidents & surveys", labels.get(position - 1));
            assertEquals("Log out", labels.get(position + 1));
        });
    }

    @Test
    @DisplayName("TC05C-24 hides My Follow-ups button without permission")
    void hidesMyFollowUpsWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};

            IU_Welcome welcome = welcome(List.of(MANAGE), () -> opened[0]++);

            assertNull(followUpsButton(welcome));
            assertEquals(List.of("Log out"), buttons(welcome).stream().map(JButton::getText).toList());
            assertEquals(0, opened[0]);
        });
    }

    @Test
    @DisplayName("TC05C-25 hides My Follow-ups button without callback")
    void hidesMyFollowUpsWithoutCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Permission> permissions = List.of(PORTAL);

            IU_Welcome welcome = welcome(permissions, null);

            assertNull(followUpsButton(welcome));
            assertEquals(List.of("My appointments", "Incidents & surveys", "Log out"),
                    buttons(welcome).stream().map(JButton::getText).toList());
        });
    }

    @Test
    @DisplayName("TC05C-26 keeps previous welcome constructor working")
    void keepsPreviousWelcomeConstructorWorking() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] logouts = {0};
            IU_Welcome welcome = new IU_Welcome(PATIENT, () -> logouts[0]++, null, List.of(PORTAL), null, null, null,
                    null, null, null, null, null, null, null, () -> { }, () -> { }, null);

            buttons(welcome).stream().filter(button -> "Log out".equals(button.getText()))
                    .findFirst().orElseThrow().doClick(0);

            assertNull(followUpsButton(welcome));
            assertEquals(List.of("My appointments", "Incidents & surveys", "Log out"),
                    buttons(welcome).stream().map(JButton::getText).toList());
            assertEquals(1, logouts[0]);
        });
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openFollowUps) {
        return new IU_Welcome(PATIENT, () -> { }, null, permissions, null, null, null, null, null, null, null, null,
                null, null, () -> { }, () -> { }, null, openFollowUps);
    }

    private static List<JButton> buttons(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents()).filter(JButton.class::isInstance).map(JButton.class::cast)
                .toList();
    }

    private static JButton followUpsButton(IU_Welcome welcome) {
        return buttons(welcome).stream().filter(button -> "My Follow-ups".equals(button.getText()))
                .findFirst().orElse(null);
    }
}
