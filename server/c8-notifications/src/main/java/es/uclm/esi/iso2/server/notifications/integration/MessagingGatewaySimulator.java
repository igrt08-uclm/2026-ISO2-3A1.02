package es.uclm.esi.iso2.server.notifications.integration;

import es.uclm.esi.iso2.common.notifications.domain.NotificationChannel;

/**
 * Simulated gateway (D-016): it never sends a real message. It works as long as it is available; the tests can switch it
 * off with {@link #setAvailable(boolean)} to force failed deliveries (D92).
 */
public class MessagingGatewaySimulator implements IMessagingGateway {
    private volatile boolean available = true;

    /**
     * Switches the simulated gateway on or off.
     *
     * @param available {@code true} to accept messages, {@code false} to make every send fail
     */
    public void setAvailable(boolean available) {
        this.available = available;
    }

    @Override
    public boolean send(NotificationChannel channel, String address, String text) {
        return available;
    }
}
