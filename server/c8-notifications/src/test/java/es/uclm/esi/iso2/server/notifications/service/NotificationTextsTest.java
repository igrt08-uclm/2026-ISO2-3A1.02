package es.uclm.esi.iso2.server.notifications.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@link NotificationTexts}, written from {@code UC02-server-test-design.md} (TC02S-33 to TC02S-36). */
class NotificationTextsTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 10, 18, 30);

    @Test
    @DisplayName("TC02S-33 reminder with preparation")
    void reminderWithPreparation() {
        assertEquals("Reminder: you have an appointment for MRI on 10/11/2026 at 18:30 in room R1."
                + " Preparation: Fast for 6 hours", NotificationTexts.reminderText("MRI", START, "R1", "Fast for 6 hours"));
    }

    @Test
    @DisplayName("TC02S-34 reminder without preparation, null or blank")
    void reminderWithoutPreparation() {
        String expected = "Reminder: you have an appointment for MRI on 10/11/2026 at 18:30 in room R1."
                + " No preparation is needed.";
        assertEquals(expected, NotificationTexts.reminderText("MRI", START, "R1", null));
        assertEquals(expected, NotificationTexts.reminderText("MRI", START, "R1", "  "));
    }

    @Test
    @DisplayName("TC02S-35 reminder without the test name")
    void reminderWithoutTestName() {
        assertEquals("Reminder: you have an appointment on 10/11/2026 at 18:30 in room R1."
                + " Preparation: Fast for 6 hours", NotificationTexts.reminderText(null, START, "R1", "Fast for 6 hours"));
    }

    @Test
    @DisplayName("TC02S-36 report notice")
    void reportNotice() {
        assertEquals("A new diagnostic report is available. You can consult it in the patient portal.",
                NotificationTexts.reportNoticeText());
    }
}
