package es.uclm.esi.iso2.common.appointments.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link PatientCancellation} (C5 patch 1.2.2, #302), following the test design
 * {@code doc/testing/test-cases/C5-patch-1.2.2-test-design.md}.
 */
@DisplayName("PatientCancellation")
class PatientCancellationTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 24, 9, 0);
    private static final LocalDateTime END = LocalDateTime.of(2026, 11, 24, 9, 15);
    private static final LocalDateTime ADDED_AT = LocalDateTime.of(2026, 11, 23, 10, 0);

    private static Appointment sampleAppointment(String id) {
        return new Appointment(id, "NEED-0001", "P-0001", "TT-01", "Room 1", "mgarcia", START, END,
                AppointmentStatus.BOOKED, true);
    }

    private static WaitlistEntry sampleEntry(String id) {
        return new WaitlistEntry(id, "NEED-0002", "P-0001", "TT-01", "URGENT", ADDED_AT, WaitlistStatus.WAITING);
    }

    /** Checks that the getters return the patient id and the lists given to the constructor. */
    @Test
    @DisplayName("TC5P-24 getters return the given patient id, appointments and waitlist entries")
    void gettersReturnGivenValues() {
        // Arrange
        Appointment appointment = sampleAppointment("APT-0001");
        WaitlistEntry entry = sampleEntry("WL-0001");

        // Act
        PatientCancellation cancellation = new PatientCancellation("P-0001", List.of(appointment), List.of(entry));

        // Assert
        assertAll(
                () -> assertEquals("P-0001", cancellation.getPatientId()),
                () -> assertEquals(List.of(appointment), cancellation.getCancelledAppointments()),
                () -> assertEquals(List.of(entry), cancellation.getRemovedEntries()));
    }

    /** Checks that the lists are defensively copied and cannot be modified through the getters. */
    @Test
    @DisplayName("TC5P-25 lists are defensively copied and unmodifiable")
    void listsAreUnmodifiableAndDefensivelyCopied() {
        // Arrange
        Appointment originalAppointment = sampleAppointment("APT-0001");
        WaitlistEntry originalEntry = sampleEntry("WL-0001");
        List<Appointment> givenAppointments = new ArrayList<>(List.of(originalAppointment));
        List<WaitlistEntry> givenEntries = new ArrayList<>(List.of(originalEntry));
        PatientCancellation cancellation = new PatientCancellation("P-0001", givenAppointments, givenEntries);

        // Act
        givenAppointments.add(sampleAppointment("APT-0002"));
        givenEntries.clear();

        // Assert
        assertAll(
                () -> assertEquals(List.of(originalAppointment), cancellation.getCancelledAppointments()),
                () -> assertEquals(List.of(originalEntry), cancellation.getRemovedEntries()),
                () -> assertThrows(UnsupportedOperationException.class,
                        () -> cancellation.getCancelledAppointments().add(sampleAppointment("APT-0003"))),
                () -> assertThrows(UnsupportedOperationException.class,
                        () -> cancellation.getRemovedEntries().clear()));
    }
}
