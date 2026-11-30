package es.uclm.esi.iso2.server.configuration.integration;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests of the simulators of the electronic health record, the admissions system and the RIS/PACS (UC20 server, #43,
 * Q6). There is no real system in this version (A5), so every simulator always answers the ping.
 */
@DisplayName("Gateway simulators")
class GatewaySimulatorsTest {

    @Test
    @DisplayName("TC20S-46: the EHR, admissions and RIS/PACS simulators always answer the ping")
    void simulatorsAlwaysAnswer() {
        // Arrange
        IEhrGateway ehr = new EhrGatewaySimulator();
        IAdmissionsGateway admissions = new AdmissionsGatewaySimulator();
        IRisPacsGateway risPacs = new RisPacsGatewaySimulator();

        // Act and Assert
        assertAll(
                () -> assertTrue(ehr.ping()),
                () -> assertTrue(admissions.ping()),
                () -> assertTrue(risPacs.ping()));
    }

    @Test
    @DisplayName("TC20S-47: a simulator answers every ping, not only the first one")
    void simulatorsAnswerEveryTime() {
        // Arrange
        IEhrGateway ehr = new EhrGatewaySimulator();
        IAdmissionsGateway admissions = new AdmissionsGatewaySimulator();
        IRisPacsGateway risPacs = new RisPacsGatewaySimulator();

        // Act
        boolean answered = true;
        for (int i = 0; i < 3; i++) {
            answered &= ehr.ping() && admissions.ping() && risPacs.ping();
        }

        // Assert
        assertTrue(answered);
    }

    @Test
    @DisplayName("TC20S-67: the RIS/PACS simulator uses the clock's local date and names three images")
    void studyUsesClockAndNamesThreeImages() {
        // Arrange
        Clock clock = Clock.fixed(Instant.parse("2026-11-29T23:30:00Z"), ZoneId.of("Europe/Madrid"));
        RisPacsGatewaySimulator simulator = new RisPacsGatewaySimulator(clock);

        // Act
        ImagingStudy study = simulator.getStudy("S");

        // Assert
        assertAll(
                () -> assertEquals("S", study.getStudyId()),
                () -> assertEquals("SIMULATED", study.getModality()),
                () -> assertEquals(LocalDate.of(2026, 11, 30), study.getStudyDate()),
                () -> assertEquals(List.of("S-IMG-1", "S-IMG-2", "S-IMG-3"), study.getImageReferences()));
    }
}
