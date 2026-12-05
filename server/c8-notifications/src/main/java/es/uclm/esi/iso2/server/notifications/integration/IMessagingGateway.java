package es.uclm.esi.iso2.server.notifications.integration;

import es.uclm.esi.iso2.common.notifications.domain.NotificationChannel;

/** Boundary to the service that sends the e-mails and SMS of UC02. */
public interface IMessagingGateway {
    /**
     * Sends a message to a patient.
     *
     * @param channel the channel to use (e-mail or SMS)
     * @param address the e-mail address or the phone number of the patient
     * @param text the text of the message
     * @return {@code true} if the message was sent, {@code false} if the gateway failed
     */
    boolean send(NotificationChannel channel, String address, String text);
}
