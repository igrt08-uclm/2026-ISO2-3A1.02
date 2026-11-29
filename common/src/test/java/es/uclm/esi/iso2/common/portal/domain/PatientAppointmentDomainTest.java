package es.uclm.esi.iso2.common.portal.domain;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus.HANDLED;
import static es.uclm.esi.iso2.common.portal.domain.RescheduleRequestStatus.PENDING;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the UC01 portal view and the immutable reschedule request in common. */
class PatientAppointmentDomainTest {
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 11, 29, 10, 0);

    @Test
    @DisplayName("TC01C-01 exposes the appointment view fields")
    void viewExposesItsFields() {
        Appointment appointment = new Appointment("A1", "NEED-01", "P1", "T1", "Room 1", "physician",
                TIME.plusHours(1), TIME.plusHours(2), BOOKED);

        PatientAppointmentView view = new PatientAppointmentView(appointment, "Radiograph", "Remove jewellery", true);

        assertAll(
                () -> assertSame(appointment, view.getAppointment()),
                () -> assertEquals("Radiograph", view.getTestTypeName()),
                () -> assertEquals("Remove jewellery", view.getPreparation()),
                () -> assertTrue(view.isPendingRescheduleRequest()));
    }

    @Test
    @DisplayName("TC01C-02 handling preserves all fields except the status of the copy")
    void handlingKeepsTheOriginalAndCopiesItsFields() {
        RescheduleRequest original = new RescheduleRequest(
                "REQ-0001", "A1", "P1", TIME, "Tuesday", "Unavailable", PENDING);

        RescheduleRequest handled = original.handled();

        assertNotSame(original, handled);
        assertRequest(original, PENDING);
        assertRequest(handled, HANDLED);
    }

    @Test
    @DisplayName("TC01C-03 exposes the two reschedule request statuses")
    void exposesTheRequestStatuses() {
        RescheduleRequestStatus[] statuses = RescheduleRequestStatus.values();

        assertEquals(Set.of(PENDING, HANDLED), Set.of(statuses));
    }

    private static void assertRequest(RescheduleRequest request, RescheduleRequestStatus status) {
        assertAll(
                () -> assertEquals("REQ-0001", request.getRequestId()),
                () -> assertEquals("A1", request.getAppointmentId()),
                () -> assertEquals("P1", request.getPatientId()),
                () -> assertEquals(TIME, request.getRequestedAt()),
                () -> assertEquals("Tuesday", request.getPreferredDates()),
                () -> assertEquals("Unavailable", request.getReason()),
                () -> assertEquals(status, request.getStatus()));
    }
}
