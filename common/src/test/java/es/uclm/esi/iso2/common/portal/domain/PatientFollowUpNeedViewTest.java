package es.uclm.esi.iso2.common.portal.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Verifies {@link PatientFollowUpNeedView} against the UC05 server T.04 test design.
 */
class PatientFollowUpNeedViewTest {
    @Test
    @DisplayName("TC05S-26 exposes booked need fields")
    void exposesBookedNeedFields() {
        LocalDate dueDate = LocalDate.of(2026, 12, 10);

        PatientFollowUpNeedView view = new PatientFollowUpNeedView(dueDate, true);

        assertEquals(dueDate, view.getDueDate());
        assertTrue(view.isBooked());
    }

    @Test
    @DisplayName("TC05S-27 exposes pending need fields")
    void exposesPendingNeedFields() {
        LocalDate dueDate = LocalDate.of(2026, 11, 30);

        PatientFollowUpNeedView view = new PatientFollowUpNeedView(dueDate, false);

        assertEquals(dueDate, view.getDueDate());
        assertFalse(view.isBooked());
    }
}
