package es.uclm.esi.iso2.server.patients.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.PatientContact;
import es.uclm.esi.iso2.common.patients.domain.PatientCounts;
import es.uclm.esi.iso2.common.patients.domain.Sex;
import es.uclm.esi.iso2.server.patients.persistence.InMemoryPatientRepository;
import es.uclm.esi.iso2.server.patients.service.RecordingAuditRecorder.AuditEntry;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the two reads added by C3 1.1.1 (#348): {@code getPatientContact} for the Timer of UC02 and
 * {@code countPatients} for the statistics of UC21. Each test names the case of the test design (TC-C3P11-xx) that it
 * checks. The service starts empty; the requester {@code statsuser} is the only one with GENERATE_STATISTICS.
 */
@DisplayName("PatientService contact reader and statistics (C3 1.1.1, #348)")
class PatientContactAndStatisticsTest {
    private static final String ADMISSIONS = "lmartin";
    private static final String STATISTICS_USER = "statsuser";
    private static final String UNKNOWN_ID = "P-9999";
    private static final String PATIENTS = "patients";
    private static final String DENIED = "PATIENT_ACCESS_DENIED";
    private static final LocalDate BIRTH = LocalDate.of(1990, 5, 10);
    private static final String[] NATIONAL_IDS = {"00000000T", "11111111H", "22222222J", "33333333P"};

    private RecordingAuditRecorder audit;
    private InMemoryPatientRepository repository;
    private PatientService service;

    /** The fake of C1 with one extra user: {@code statsuser} has GENERATE_STATISTICS and nothing else. */
    private static class StatisticsRoles extends FakeRoleManagementService {
        @Override
        public boolean hasPermission(String username, String permissionCode) {
            if (STATISTICS_USER.equals(username) && "GENERATE_STATISTICS".equals(permissionCode)) {
                return true;
            }
            return super.hasPermission(username, permissionCode);
        }
    }

    @BeforeEach
    void setUp() {
        audit = new RecordingAuditRecorder();
        repository = new InMemoryPatientRepository();
        IRoleManagementService roles = new StatisticsRoles();
        service = new PatientService(repository, roles, audit,
                new FakeAppointmentService(new ArrayList<>()), new FakeClinicalOrderService(new ArrayList<>()));
    }

    /** Registers a valid patient as Admissions; {@code n} from 1 to 4 keeps identifiers and ids unique. */
    private Patient register(int n) throws Exception {
        Patient patient = new Patient(null, "HC-100000" + n, NATIONAL_IDS[n - 1], "Paciente Inventado " + n, BIRTH,
                Sex.FEMALE, "Calle Falsa 1", "60011122" + n, "paciente" + n + "@example.test", true);
        return service.registerPatient(ADMISSIONS, patient);
    }

    @Test
    @DisplayName("TC-C3P11-01: an active patient gives its contact data with active = true")
    void activePatientGivesItsContact() throws Exception {
        Patient registered = register(1);

        PatientContact contact = service.getPatientContact(registered.getPatientId());

        assertEquals(registered.getPatientId(), contact.getPatientId());
        assertEquals(registered.getFullName(), contact.getFullName());
        assertEquals(registered.getEmail(), contact.getEmail());
        assertEquals(registered.getPhone(), contact.getPhone());
        assertTrue(contact.isActive());
    }

    @Test
    @DisplayName("TC-C3P11-02: a discharged patient is returned with active = false")
    void dischargedPatientIsReturnedAsInactive() throws Exception {
        Patient registered = register(1);
        service.dischargePatient(ADMISSIONS, registered.getPatientId());

        PatientContact contact = service.getPatientContact(registered.getPatientId());

        assertEquals(registered.getEmail(), contact.getEmail());
        assertFalse(contact.isActive());
    }

    @Test
    @DisplayName("TC-C3P11-03: an id with no patient gives null")
    void unknownIdGivesNull() {
        assertNull(service.getPatientContact(UNKNOWN_ID));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("TC-C3P11-04: a null, empty or blank id gives null")
    void blankOrNullIdGivesNull(String patientId) {
        assertNull(service.getPatientContact(patientId));
    }

    @Test
    @DisplayName("TC-C3P11-05: reading the contact registers nothing in the audit log")
    void contactReadIsNotAudited() throws Exception {
        Patient registered = register(1);
        audit.clear();

        service.getPatientContact(registered.getPatientId());
        service.getPatientContact(UNKNOWN_ID);

        assertTrue(audit.entries().isEmpty(), "nothing audited");
    }

    @Test
    @DisplayName("TC-C3P11-06: with no patients the counts are 0 active and 0 inactive")
    void emptyRepositoryGivesZeroCounts() throws Exception {
        PatientCounts counts = service.countPatients(STATISTICS_USER);

        assertEquals(0, counts.getActive());
        assertEquals(0, counts.getInactive());
    }

    @Test
    @DisplayName("TC-C3P11-07: active and inactive patients are counted apart")
    void activeAndInactiveAreCountedApart() throws Exception {
        register(1);
        register(2);
        Patient third = register(3);
        service.dischargePatient(ADMISSIONS, third.getPatientId());

        PatientCounts counts = service.countPatients(STATISTICS_USER);

        assertEquals(2, counts.getActive());
        assertEquals(1, counts.getInactive());
    }

    @Test
    @DisplayName("TC-C3P11-08: a discharged patient moves from the active count to the inactive count")
    void dischargeMovesPatientFromActiveToInactive() throws Exception {
        Patient registered = register(1);
        PatientCounts before = service.countPatients(STATISTICS_USER);

        service.dischargePatient(ADMISSIONS, registered.getPatientId());
        PatientCounts after = service.countPatients(STATISTICS_USER);

        assertEquals(1, before.getActive());
        assertEquals(0, before.getInactive());
        assertEquals(0, after.getActive());
        assertEquals(1, after.getInactive());
    }

    @Test
    @DisplayName("TC-C3P11-09: MANAGE_PATIENTS alone is denied with AccessDeniedException")
    void managePatientsAloneCannotCount() {
        assertThrows(AccessDeniedException.class, () -> service.countPatients(ADMISSIONS));
    }

    @Test
    @DisplayName("TC-C3P11-10: the denied count is audited once as PATIENT_ACCESS_DENIED on patients")
    void deniedCountIsAuditedOnPatients() {
        audit.clear();

        assertThrows(AccessDeniedException.class, () -> service.countPatients(ADMISSIONS));

        assertEquals(List.of(new AuditEntry(ADMISSIONS, DENIED, PATIENTS)), audit.entries());
    }

    @Test
    @DisplayName("TC-C3P11-11: a successful count registers nothing in the audit log")
    void successfulCountIsNotAudited() throws Exception {
        register(1);
        audit.clear();

        service.countPatients(STATISTICS_USER);

        assertTrue(audit.entries().isEmpty(), "nothing audited");
    }
}
