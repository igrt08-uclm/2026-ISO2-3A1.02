package es.uclm.esi.iso2.server.notifications.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.notifications.domain.NotificationChannel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link MessagingGatewaySimulator}, written from {@code UC02-server-test-design.md} (TC02S-59, TC02S-60). */
class MessagingGatewaySimulatorTest {
    private final MessagingGatewaySimulator simulator = new MessagingGatewaySimulator();

    @Test
    @DisplayName("TC02S-59 by default the simulator accepts every message")
    void acceptsByDefault() {
        assertTrue(simulator.send(NotificationChannel.EMAIL, "ana@example.com", "text"));
        assertTrue(simulator.send(NotificationChannel.SMS, "600000001", "text"));
    }

    @Test
    @DisplayName("TC02S-60 when it is not available the answer is false, and true again after")
    void followsAvailability() {
        simulator.setAvailable(false);
        assertFalse(simulator.send(NotificationChannel.EMAIL, "ana@example.com", "text"));
        simulator.setAvailable(true);
        assertTrue(simulator.send(NotificationChannel.EMAIL, "ana@example.com", "text"));
    }
}
