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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies permission and callback gating for the UC10 button in the Welcome panel. */
class IU_WelcomeRecordExecutionTest {
    private static final Permission RECORD = new Permission("RECORD_EXECUTIONS", "Record procedure executions");
    private static final Permission MANAGE = new Permission("MANAGE_APPOINTMENTS", "Manage appointments");
    private static final UserAccount PHYSICIAN = new UserAccount("p1", "Test Physician", "physician@example.com",
            true, List.of());

    @Test
    @DisplayName("TC10C-36 shows record execution and invokes callback")
    void showsRecordExecutionAndInvokesCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};
            IU_Welcome welcome = welcome(List.of(RECORD, MANAGE), () -> opened[0]++);

            JButton record = recordButton(welcome);
            assertNotNull(record);
            record.doClick(0);

            assertEquals(KeyEvent.VK_R, record.getMnemonic());
            assertEquals(1, opened[0]);
            List<String> labels = buttons(welcome).stream().map(JButton::getText).toList();
            int position = labels.indexOf("Record execution");
            assertTrue(position > 0 && position < labels.size() - 1);
            assertEquals("Daily schedule", labels.get(position - 1));
            assertEquals("Log out", labels.get(position + 1));
        });
    }

    @Test
    @DisplayName("TC10C-37 hides record execution without permission")
    void hidesRecordExecutionWithoutPermission() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] opened = {0};

            IU_Welcome welcome = welcome(List.of(MANAGE), () -> opened[0]++);

            assertNull(recordButton(welcome));
            assertEquals(0, opened[0]);
        });
    }

    @Test
    @DisplayName("TC10C-38 hides record execution without callback")
    void hidesRecordExecutionWithoutCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<Permission> permissions = List.of(RECORD, MANAGE);

            IU_Welcome welcome = welcome(permissions, null);

            assertNull(recordButton(welcome));
        });
    }

    @Test
    @DisplayName("TC10C-39 keeps previous welcome constructor working")
    void keepsPreviousWelcomeConstructorWorking() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] logouts = {0};
            IU_Welcome welcome = new IU_Welcome(PHYSICIAN, () -> logouts[0]++, null, List.of(RECORD), null, null,
                    null, null, null, null, null, null, null);

            buttons(welcome).stream().filter(button -> "Log out".equals(button.getText()))
                    .findFirst().orElseThrow().doClick(0);

            assertNull(recordButton(welcome));
            assertEquals(1, logouts[0]);
        });
    }

    private static IU_Welcome welcome(List<Permission> permissions, Runnable openExecution) {
        return new IU_Welcome(PHYSICIAN, () -> { }, null, permissions, null, null, null, null, null, null, null, null,
                () -> { }, openExecution);
    }

    private static List<JButton> buttons(IU_Welcome welcome) {
        return Arrays.stream(welcome.getComponents()).filter(JButton.class::isInstance).map(JButton.class::cast).toList();
    }

    private static JButton recordButton(IU_Welcome welcome) {
        return buttons(welcome).stream().filter(button -> "Record execution".equals(button.getText()))
                .findFirst().orElse(null);
    }
}
