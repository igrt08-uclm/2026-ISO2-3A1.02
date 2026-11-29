package es.uclm.esi.iso2.server.portal.persistence;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies storage and query operations of {@link InMemoryIncidentReportRepository}. */
class InMemoryIncidentReportRepositoryTest {
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 11, 29, 10, 0);

    @Test
    @DisplayName("TC04S-44 stores and queries incident reports by id, patient, appointment and all")
    void storesAndQueriesIncidentReports() {
        InMemoryIncidentReportRepository repository = new InMemoryIncidentReportRepository();
        IncidentReport first = new IncidentReport("INC-0001", "A1", "P1", TIME, "Delay");
        IncidentReport second = new IncidentReport("INC-0002", "A1", "P1", TIME.plusMinutes(5), "Equipment noise");
        IncidentReport other = new IncidentReport("INC-0003", "A2", "P2", TIME.plusMinutes(10), "Wrong room");

        assertTrue(repository.findAll().isEmpty());
        assertNull(repository.findById("INC-0001"));

        repository.save(first);
        repository.save(second);
        repository.save(other);

        assertAll(
                () -> assertSame(first, repository.findById("INC-0001")),
                () -> assertNull(repository.findById("INC-9999")),
                () -> assertEquals(List.of(first, second), repository.findByPatient("P1")),
                () -> assertEquals(List.of(first, second), repository.findByAppointment("A1")),
                () -> assertEquals(List.of(first, second, other), repository.findAll()));
    }
}
