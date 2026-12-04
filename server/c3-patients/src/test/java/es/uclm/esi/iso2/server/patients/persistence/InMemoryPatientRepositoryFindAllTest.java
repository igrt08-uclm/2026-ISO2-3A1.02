package es.uclm.esi.iso2.server.patients.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.Sex;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of {@code findAll()} of the in-memory repository, added by C3 1.1.1 (#348). Cases: TC-C3P11-12 to -14. */
@DisplayName("InMemoryPatientRepository.findAll (C3 1.1.1, #348)")
class InMemoryPatientRepositoryFindAllTest {
    private InMemoryPatientRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPatientRepository();
    }

    /** A valid patient with the given id, active or discharged. */
    private static Patient patient(String patientId, boolean active) {
        return new Patient(patientId, "HC-1000001", "00000000T", "Paciente Inventado", LocalDate.of(1990, 5, 10),
                Sex.FEMALE, "Calle Falsa 1", "600111222", "paciente@example.test", active);
    }

    @Test
    @DisplayName("TC-C3P11-12: findAll on an empty repository gives an empty list")
    void findAllOnEmptyRepositoryGivesEmptyList() {
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    @DisplayName("TC-C3P11-13: findAll returns both the active and the inactive patients")
    void findAllReturnsActiveAndInactivePatients() {
        repository.save(patient("P-0001", true));
        repository.save(patient("P-0002", false));

        List<String> ids = repository.findAll().stream().map(Patient::getPatientId).toList();

        assertEquals(2, ids.size());
        assertTrue(ids.containsAll(List.of("P-0001", "P-0002")));
    }

    @Test
    @DisplayName("TC-C3P11-14: the list from findAll is unmodifiable and does not change with later saves")
    void findAllReturnsUnmodifiableSnapshot() {
        repository.save(patient("P-0001", true));
        List<Patient> snapshot = repository.findAll();

        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(patient("P-0009", true)));
        repository.save(patient("P-0002", true));

        assertEquals(1, snapshot.size());
    }
}
