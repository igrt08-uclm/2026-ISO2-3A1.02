package es.uclm.esi.iso2.server.notifications.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Builds the texts sent to the patients (UC02). The texts are fixed by the design (C8-design.md), so they are kept in one
 * place and tested as plain strings.
 */
public final class NotificationTexts {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String REPORT_NOTICE =
            "A new diagnostic report is available. You can consult it in the patient portal.";
    private static final String NO_PREPARATION = " No preparation is needed.";

    private NotificationTexts() {
        // utility class: no instances
    }

    /**
     * Builds the text of a reminder.
     *
     * @param testTypeName the name of the test, or {@code null} if it is not known; the name is then left out
     * @param start the start of the appointment
     * @param room the room of the appointment
     * @param preparation the preparation of the test, or {@code null} or blank if there is none
     * @return the text of the reminder
     */
    public static String reminderText(String testTypeName, LocalDateTime start, String room, String preparation) {
        String forTest = testTypeName == null ? "" : " for " + testTypeName;
        String when = " on " + start.format(DATE) + " at " + start.format(TIME) + " in room " + room + ".";
        String tail = preparation == null || preparation.isBlank()
                ? NO_PREPARATION
                : " Preparation: " + preparation;
        return "Reminder: you have an appointment" + forTest + when + tail;
    }

    /**
     * Gives the text of a report notice. It never contains the content of the report (#284).
     *
     * @return the text of the report notice
     */
    public static String reportNoticeText() {
        return REPORT_NOTICE;
    }
}
