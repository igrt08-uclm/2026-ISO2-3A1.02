package es.uclm.esi.iso2.common.patients.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link DischargeResult} (UC12 discharge, #282). Each test checks one case of
 * {@code UC12-discharge-server-test-design.md} (TC12D-36 to TC12D-37).
 */
@DisplayName("DischargeResult")
class DischargeResultTest {
    private static Patient dischargedLucia() {
        return new Patient("P-0001", "HC-0000001", "", "Lucía Ejemplo Prueba", LocalDate.of(1980, 3, 14), Sex.FEMALE,
                "Calle Inventada 1, 13001 Ciudad Real", "600000001", "lucia.ejemplo@example.test", false);
    }

    @Test
    @DisplayName("TC12D-36: getters return the discharged patient and non-empty id lists")
    void gettersReturnGivenPatientAndNonEmptyIdLists() {
        // Arrange
        Patient patient = dischargedLucia();
        List<String> appointments = List.of("APT-0001");
        List<String> waitlistEntries = List.of("WL-0001");
        List<String> needs = List.of("NEED-0001");

        // Act
        DischargeResult result = new DischargeResult(patient, appointments, waitlistEntries, needs);

        // Assert
        assertAll(
                () -> assertSame(patient, result.getPatient()),
                () -> assertEquals(List.of("APT-0001"), result.getCancelledAppointmentIds()),
                () -> assertEquals(List.of("WL-0001"), result.getRemovedWaitlistEntryIds()),
                () -> assertEquals(List.of("NEED-0001"), result.getCancelledNeedIds()));
    }

    @Test
    @DisplayName("TC12D-37: getters return the discharged patient and empty id lists")
    void gettersReturnGivenPatientAndEmptyIdLists() {
        // Arrange
        Patient patient = dischargedLucia();

        // Act
        DischargeResult result = new DischargeResult(patient, List.of(), List.of(), List.of());

        // Assert
        assertAll(
                () -> assertSame(patient, result.getPatient()),
                () -> assertEquals(List.of(), result.getCancelledAppointmentIds()),
                () -> assertEquals(List.of(), result.getRemovedWaitlistEntryIds()),
                () -> assertEquals(List.of(), result.getCancelledNeedIds()));
    }
}
