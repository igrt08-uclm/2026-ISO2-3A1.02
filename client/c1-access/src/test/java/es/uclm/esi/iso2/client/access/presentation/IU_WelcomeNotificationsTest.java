package es.uclm.esi.iso2.client.access.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the button <em>My notifications</em> of the welcome panel, written from
 * {@code UC02-client-test-design.md} (TC02C-13 to TC02C-16) before the button exists. The new constructor has one more
 * {@code Runnable} at the end (19 arguments); the 18-argument one delegates to it with {@code null}.
 */
class IU_WelcomeNotificationsTest {
    private static final Permission PORTAL = new Permission("USE_PATIENT_PORTAL", "Use the patient portal");
    private static final Permission MANAGE = new Permission("MANAGE_APPOINTMENTS", "Manage appointments");
    private static final UserAccount PATIENT = new UserAccount("jfernandez", "Juan Fernandez", "patient@example.com",
            true, List.of(), "P-0001");

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC02C-13 shows My notifications with the permission and runs its action once")
    void showsButtonAndRunsAction() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};
            IU_Welcome welcome = welcome(List.of(PORTAL), () -> opened[0]++);
            JButton notifications = notificationsButton(welcome);
            assertNotNull(notifications);
            notifications.doClick(0);
            assertEquals(1, opened[0]);
        });
    }

    @Test
    @DisplayName("TC02C-14 hides My notifications without the permission")
    void hidesButtonWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_Welcome welcome = welcome(List.of(MANAGE), () -> { });
            assertNull(notificationsButton(welcome));
            assertEquals(List.of("Log out"), labels(welcome));
        });
    }

    @Test
    @DisplayName("TC02C-15 hides My notifications without an action")
    void hidesButtonWithoutAction() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_Welcome welcome = welcome(List.of(PORTAL), null);
            assertNull(notificationsButton(welcome));
            assertEquals(List.of("My appointments", "Incidents & surveys", "My Follow-ups", "Log out"),
                    labels(welcome));
        });
    }

    @Test
    @DisplayName("TC02C-16 the other buttons stay as they were and the previous constructor still works")
    void keepsTheOtherButtons() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_Welcome welcome = welcome(List.of(PORTAL), () -> { });
            assertEquals(List.of("My appointments", "Incidents & surveys", "My Follow-ups", "My notifications",
                    "Log out"), labels(welcome));
            int[] logouts = {0};
            IU_Welcome previous = new IU_Welcome(PATIENT, () -> logouts[0]++, null, List.of(PORTAL), null, null, null,
                    null, null, null, null, null, null, null, () -> { }, () -> { }, null, null, () -> { });
            buttons(previous).stream().filter(button -> "Log out".equals(button.getText()))
                    .findFirst().orElseThrow().doClick(0);
            assertNull(notificationsButton(previous));
            assertEquals(1, logouts[0]);
        });
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openNotifications) {
        return new IU_Welcome(PATIENT, () -> { }, null, permissions, null, null, null, null, null, null, null, null,
                null, null, () -> { }, () -> { }, null, () -> { }, null, openNotifications);
    }

    private static List<JButton> buttons(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents()).filter(JButton.class::isInstance).map(JButton.class::cast)
                .toList();
    }

    private static List<String> labels(IU_Welcome welcome) {
        return buttons(welcome).stream().map(JButton::getText).toList();
    }

    private static JButton notificationsButton(IU_Welcome welcome) {
        return buttons(welcome).stream().filter(button -> "My notifications".equals(button.getText()))
                .findFirst().orElse(null);
    }
}
