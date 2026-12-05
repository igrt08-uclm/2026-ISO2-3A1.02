package es.uclm.esi.iso2.client.access.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the permission and callback for the Operational Reports welcome button. */
class IU_WelcomeOperationalReportsTest {
    private static final String BUTTON_TEXT = "Operational Reports";
    private static final List<Permission> PERMISSIONS = List.of(new Permission("GENERATE_REPORTS", BUTTON_TEXT));
    private static final UserAccount USER = new UserAccount("user", "Test User", "user@example.com", true, List.of());
    private static final Runnable NO_ACTION = () -> { };

    @Test
    @DisplayName("TC16W-01 Shows Operational Reports with permission and callback")
    void showsButtonWithPermissionAndCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_Welcome welcome = welcome(PERMISSIONS, NO_ACTION);

            JButton button = findButton(welcome);

            assertNotNull(button);
        });
    }

    @Test
    @DisplayName("TC16W-02 Hides Operational Reports without permission")
    void hidesButtonWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_Welcome welcome = welcome(List.of(), NO_ACTION);

            JButton button = findButton(welcome);

            assertNull(button);
        });
    }

    @Test
    @DisplayName("TC16W-03 Hides Operational Reports without callback")
    void hidesButtonWithoutCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IU_Welcome welcome = welcome(PERMISSIONS, null);

            JButton button = findButton(welcome);

            assertNull(button);
        });
    }

    @Test
    @DisplayName("TC16W-04 Clicking Operational Reports runs its callback once")
    void clickingButtonRunsCallbackOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicInteger calls = new AtomicInteger();
            IU_Welcome welcome = welcome(PERMISSIONS, calls::incrementAndGet);
            JButton button = findButton(welcome);
            assertNotNull(button);

            button.doClick(0);

            assertEquals(1, calls.get());
        });
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openScreen) {
        return new IU_Welcome(USER, NO_ACTION, null, permissions, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, openScreen, null);
    }

    private static JButton findButton(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents())
                .filter(JButton.class::isInstance)
                .map(JButton.class::cast)
                .filter(button -> BUTTON_TEXT.equals(button.getText()))
                .findFirst().orElse(null);
    }
}
