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

/** Tests of the button of UC08 in the welcome panel. */
class IU_WelcomeOrderTrackingTest {
    private static final Permission ORDERS = new Permission("ORDER_PROCEDURES", "Order procedures");
    private static final Permission MANAGE = new Permission("MANAGE_APPOINTMENTS", "Manage appointments");
    private static final UserAccount PHYSICIAN = new UserAccount("doc1", "Dr. Doc", "doc@example.com",
            true, List.of(), null);

    @BeforeAll
    static void useHeadlessSwing() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    @DisplayName("TC08C-13 shows the My Orders & Schedules button to a physician and opens the screen")
    void showsTheButtonAndInvokesTheCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};
            IU_Welcome welcome = welcome(List.of(ORDERS), () -> opened[0]++);

            JButton tracking = trackingButton(welcome);
            assertNotNull(tracking);
            tracking.doClick(0);

            assertEquals(KeyEvent.VK_T, tracking.getMnemonic());
            assertEquals(1, opened[0]);
            List<String> labels = buttons(welcome).stream().map(JButton::getText).toList();
            assertEquals("Log out", labels.get(labels.size() - 1));
            assertEquals("My Orders & Schedules", labels.get(labels.size() - 2));
        });
    }

    @Test
    @DisplayName("TC08C-13 hides the My Orders & Schedules button without the permission")
    void hidesTheButtonWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertNull(trackingButton(welcome(List.of(MANAGE), () -> { }))));
    }

    @Test
    @DisplayName("TC08C-13 hides the My Orders & Schedules button without callback")
    void hidesTheButtonWithoutCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertNull(trackingButton(welcome(List.of(ORDERS), null))));
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openTracking) {
        return new IU_Welcome(PHYSICIAN, () -> { }, null, permissions, null, null, null, null, null, null, null, null,
                null, null, () -> { }, () -> { }, null, null, openTracking);
    }

    private static List<JButton> buttons(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents()).filter(JButton.class::isInstance).map(JButton.class::cast)
                .toList();
    }

    private static JButton trackingButton(IU_Welcome welcome) {
        return buttons(welcome).stream().filter(button -> "My Orders & Schedules".equals(button.getText()))
                .findFirst().orElse(null);
    }
}
