package es.uclm.esi.iso2.server.patients.service;

import static es.uclm.esi.iso2.server.patients.service.FakeRoleManagementService.EXECUTION_USER;
import static es.uclm.esi.iso2.server.patients.service.FakeRoleManagementService.INACTIVE_EXECUTION_USER;
import static es.uclm.esi.iso2.server.patients.service.FakeRoleManagementService.INACTIVE_REPORT_USER;
import static es.uclm.esi.iso2.server.patients.service.FakeRoleManagementService.REPORT_USER;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus;
import es.uclm.esi.iso2.common.appointments.domain.PatientCancellation;
import es.uclm.esi.iso2.common.appointments.domain.WaitlistEntry;
import es.uclm.esi.iso2.common.appointments.domain.WaitlistStatus;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeed;
import es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus;
import es.uclm.esi.iso2.common.patients.contracts.DuplicatePatientException;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.DischargeResult;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.Sex;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.patients.persistence.InMemoryPatientRepository;
import es.uclm.esi.iso2.server.patients.service.RecordingAuditRecorder.AuditEntry;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link PatientService} (UC12 server, #46). Each test names the case of the test design (TC12S-xx) that it
 * checks. The service uses an empty in-memory repository, a fake of the role management of C1 and a recording audit;
 * every test starts with the three seed patients ({@code P-0001} to {@code P-0003}) and an empty audit, so the next
 * id is always {@code P-0004}. The dates "today" and "tomorrow" come from {@link LocalDate#now()}, so the tests do not
 * depend on the day they are run.
 */
@DisplayName("PatientService")
class PatientServiceTest {
    private static final String ADMISSIONS = "lmartin";
    private static final String ADMIN = "admin";
    private static final String PHYSICIAN = "mgarcia";
    private static final String PATIENT_USER = "jfernandez";
    private static final String INACTIVE = "pnavarro";
    private static final String UNKNOWN = "nobody";
    private static final String ORDER_PROCEDURES_USER = "rlopez";
    private static final String APPOINTMENTS_USER = "cruiz";
    private static final String INACTIVE_ORDER_PROCEDURES = "tgil";
    private static final String INACTIVE_APPOINTMENTS = "evega";

    private static final String ACCESSED = "PATIENT_ACCESSED";
    private static final String REGISTERED = "PATIENT_REGISTERED";
    private static final String MODIFIED = "PATIENT_MODIFIED";
    private static final String DENIED = "PATIENT_ACCESS_DENIED";
    private static final String PATIENTS = "patients";

    private static final String PATIENT_REQUIRED = "The patient is required";
    private static final String IDENTIFIER_REQUIRED = "The identifier is required";
    private static final String NAME_REQUIRED = "The full name is required";
    private static final String DATE_REQUIRED = "The date of birth is required";
    private static final String DATE_FUTURE = "The date of birth cannot be in the future";
    private static final String SEX_REQUIRED = "The sex is required";
    private static final String EMAIL_FORM = "The e-mail must have the form name@domain.ext";
    private static final String PHONE_DIGITS = "The phone must have 9 to 15 digits";
    private static final String IDENTIFIER_FIXED = "The identifier cannot be changed";

    private static final LocalDate BIRTH = LocalDate.of(1990, 5, 10);

    private RecordingAuditRecorder audit;
    private InMemoryPatientRepository repository;
    private PatientService service;

    @BeforeEach
    void setUp() {
        audit = new RecordingAuditRecorder();
        repository = new InMemoryPatientRepository();
        service = new PatientService(repository, new FakeRoleManagementService(), audit);
        service.loadSeedData();
    }

    /** The valid patient of the test design. */
    private static Patient ana() {
        return patient("HC-1234567", "Ana Prueba Inventada", BIRTH, Sex.FEMALE, "600111222", "ana.prueba@example.test");
    }

    private static Patient patient(String identifier, String fullName, LocalDate dateOfBirth, Sex sex, String phone,
            String email) {
        return new Patient(null, identifier, "00000000T", fullName, dateOfBirth, sex, "Calle Falsa 1", phone, email,
                true);
    }

    private static Patient withEmail(String email) {
        return patient("HC-1234567", "Ana Prueba Inventada", BIRTH, Sex.FEMALE, "600111222", email);
    }

    private static Patient withPhone(String phone) {
        return patient("HC-1234567", "Ana Prueba Inventada", BIRTH, Sex.FEMALE, phone, "ana.prueba@example.test");
    }

    /** New data for the seed patient P-0001 (Lucía), keeping its identifier. */
    private static Patient luciaChanged(String identifier) {
        return new Patient(null, identifier, "11111111H", "Lucía Ejemplo Cambiada", LocalDate.of(1981, 4, 15),
                Sex.UNSPECIFIED, "Calle Nueva 9, 13002 Ciudad Real", "+34 600 999 888", "lucia.nueva@example.test",
                true);
    }

    private List<Patient> allPatients() throws AccessDeniedException {
        return service.searchPatients(ADMISSIONS, "");
    }

    private List<String> idsOf(List<Patient> patients) {
        return patients.stream().map(Patient::getPatientId).toList();
    }

    /** Runs the act and checks the messages of the {@link ValidationException}. */
    private static void assertErrors(List<String> expected, Executable act) {
        ValidationException exception = assertThrows(ValidationException.class, act);
        assertEquals(expected, exception.getErrors());
    }

    /** Registers a patient that must fail validation and checks that nothing was saved or audited. */
    private void assertRegisterRejected(List<String> expected, Patient patient) throws Exception {
        assertErrors(expected, () -> service.registerPatient(ADMISSIONS, patient));
        assertTrue(audit.entries().isEmpty(), "nothing audited");
        assertEquals(3, allPatients().size(), "nothing saved");
    }

    private void assertAllFieldsEqual(Patient expected, Patient actual) {
        assertAll(
                () -> assertEquals(expected.getPatientId(), actual.getPatientId()),
                () -> assertEquals(expected.getIdentifier(), actual.getIdentifier()),
                () -> assertEquals(expected.getNationalId(), actual.getNationalId()),
                () -> assertEquals(expected.getFullName(), actual.getFullName()),
                () -> assertEquals(expected.getDateOfBirth(), actual.getDateOfBirth()),
                () -> assertEquals(expected.getSex(), actual.getSex()),
                () -> assertEquals(expected.getAddress(), actual.getAddress()),
                () -> assertEquals(expected.getPhone(), actual.getPhone()),
                () -> assertEquals(expected.getEmail(), actual.getEmail()),
                () -> assertEquals(expected.isActive(), actual.isActive()));
    }

    @Nested
    @DisplayName("Permission")
    class PermissionTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        /** Runs the four operations with the requester, checking that each one is denied with its resource. */
        private void assertDeniedInEveryOperation(String requester) throws Exception {
            // Act
            AccessDeniedException search = assertThrows(AccessDeniedException.class,
                    () -> service.searchPatients(requester, ""));
            AccessDeniedException get = assertThrows(AccessDeniedException.class,
                    () -> service.getPatient(requester, "P-0001"));
            AccessDeniedException register = assertThrows(AccessDeniedException.class,
                    () -> service.registerPatient(requester, ana()));
            AccessDeniedException modify = assertThrows(AccessDeniedException.class,
                    () -> service.modifyPatient(requester, "P-0001", luciaChanged("HC-0000001")));

            // Assert
            List<AuditEntry> denials = List.of(
                    new AuditEntry(requester, DENIED, PATIENTS),
                    new AuditEntry(requester, DENIED, "PATIENT:P-0001"),
                    new AuditEntry(requester, DENIED, PATIENTS),
                    new AuditEntry(requester, DENIED, "PATIENT:P-0001"));
            assertAll(
                    () -> assertEquals(requester, search.getRequester()),
                    () -> assertEquals(requester, get.getRequester()),
                    () -> assertEquals(requester, register.getRequester()),
                    () -> assertEquals(requester, modify.getRequester()),
                    () -> assertEquals(denials, audit.entries()));
            // Nothing was saved or changed
            assertAll(
                    () -> assertEquals(List.of("P-0001", "P-0002", "P-0003"), idsOf(allPatients())),
                    () -> assertEquals("Lucía Ejemplo Prueba",
                            service.getPatient(ADMISSIONS, "P-0001").getFullName()));
        }

        @Test
        @DisplayName("TC12S-01: the Admissions staff can use the four operations, and each one is audited")
        void admissionsStaffUsesEveryOperation() throws Exception {
            // Act
            List<Patient> found = service.searchPatients(ADMISSIONS, "");
            Patient read = service.getPatient(ADMISSIONS, "P-0001");
            Patient registered = service.registerPatient(ADMISSIONS, ana());
            Patient modified = service.modifyPatient(ADMISSIONS, "P-0001", luciaChanged("HC-0000001"));

            // Assert
            assertAll(
                    () -> assertEquals(3, found.size()),
                    () -> assertEquals("P-0001", read.getPatientId()),
                    () -> assertEquals("P-0004", registered.getPatientId()),
                    () -> assertEquals("Lucía Ejemplo Cambiada", modified.getFullName()),
                    () -> assertEquals(List.of(
                            new AuditEntry(ADMISSIONS, ACCESSED, PATIENTS),
                            new AuditEntry(ADMISSIONS, ACCESSED, "PATIENT:P-0001"),
                            new AuditEntry(ADMISSIONS, REGISTERED, "PATIENT:P-0004"),
                            new AuditEntry(ADMISSIONS, MODIFIED, "PATIENT:P-0001")), audit.entries()));
        }

        @Test
        @DisplayName("TC12S-02: the administrator does not have MANAGE_PATIENTS and is denied in every operation")
        void administratorIsDenied() throws Exception {
            assertDeniedInEveryOperation(ADMIN);
        }

        @Test
        @DisplayName("TC12S-03: a physician is denied in every operation")
        void physicianIsDenied() throws Exception {
            assertDeniedInEveryOperation(PHYSICIAN);
        }

        @Test
        @DisplayName("TC12S-04: a patient user is denied in every operation")
        void patientUserIsDenied() throws Exception {
            assertDeniedInEveryOperation(PATIENT_USER);
        }

        @Test
        @DisplayName("TC12S-05: an inactive user is denied even if he has MANAGE_PATIENTS")
        void inactiveUserIsDenied() throws Exception {
            assertDeniedInEveryOperation(INACTIVE);
        }

        @Test
        @DisplayName("TC12S-06: an unknown user is denied in every operation")
        void unknownUserIsDenied() throws Exception {
            assertDeniedInEveryOperation(UNKNOWN);
        }

        @Test
        @DisplayName("TC12S-07: a null requester is denied with AccessDeniedException, audited with a null author")
        void nullRequesterIsDenied() throws Exception {
            assertDeniedInEveryOperation(null);
        }

        @Test
        @DisplayName("TC12S-08: the permission is checked before the data, and the resource follows the id given")
        void permissionComesBeforeTheData() {
            // Act
            assertThrows(AccessDeniedException.class, () -> service.registerPatient(ADMIN, null));
            assertThrows(AccessDeniedException.class,
                    () -> service.registerPatient(ADMIN, patient("", "", null, null, "1", "x")));
            assertThrows(AccessDeniedException.class,
                    () -> service.modifyPatient(ADMIN, "P-9999", luciaChanged("HC-0000001")));
            assertThrows(AccessDeniedException.class, () -> service.getPatient(ADMIN, null));

            // Assert
            assertEquals(List.of(
                    new AuditEntry(ADMIN, DENIED, PATIENTS),
                    new AuditEntry(ADMIN, DENIED, PATIENTS),
                    new AuditEntry(ADMIN, DENIED, "PATIENT:P-9999"),
                    new AuditEntry(ADMIN, DENIED, PATIENTS)), audit.entries());
        }

        @Test
        @DisplayName("TC12S-09: after a denial, the same call by the Admissions staff works")
        void denialDoesNotBlockTheNextUser() throws Exception {
            // Act
            assertThrows(AccessDeniedException.class, () -> service.searchPatients(ADMIN, "mario"));
            List<Patient> found = service.searchPatients(ADMISSIONS, "mario");

            // Assert
            assertAll(
                    () -> assertEquals(List.of("P-0002"), idsOf(found)),
                    () -> assertEquals(List.of(
                            new AuditEntry(ADMIN, DENIED, PATIENTS),
                            new AuditEntry(ADMISSIONS, ACCESSED, PATIENTS)), audit.entries()));
        }

        /** Runs the two reads with the requester and checks that they give what the Admissions staff gets. */
        private void assertReadsAllowed(String requester) throws Exception {
            // Arrange
            List<String> expectedIds = idsOf(service.searchPatients(ADMISSIONS, ""));
            Patient expectedMario = service.getPatient(ADMISSIONS, "P-0002");
            audit.clear();

            // Act
            List<Patient> found = service.searchPatients(requester, "");
            Patient read = service.getPatient(requester, "P-0002");

            // Assert
            assertEquals(List.of("P-0001", "P-0002", "P-0003"), expectedIds);
            assertAll(
                    () -> assertEquals(expectedIds, idsOf(found)),
                    () -> assertAllFieldsEqual(expectedMario, read),
                    () -> assertEquals(List.of(
                            new AuditEntry(requester, ACCESSED, PATIENTS),
                            new AuditEntry(requester, ACCESSED, "PATIENT:P-0002")), audit.entries()));
        }

        @Test
        @DisplayName("TC12S-77: a user with only ORDER_PROCEDURES can search and read patients, and each read is "
                + "audited")
        void orderProceduresUserReads() throws Exception {
            assertReadsAllowed(ORDER_PROCEDURES_USER);
        }

        @Test
        @DisplayName("TC12S-78: a user with only MANAGE_APPOINTMENTS can search and read patients, and each read is "
                + "audited")
        void manageAppointmentsUserReads() throws Exception {
            assertReadsAllowed(APPOINTMENTS_USER);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {ORDER_PROCEDURES_USER, APPOINTMENTS_USER})
        @DisplayName("TC12S-79: a user with only a read permission cannot register or modify, and nothing is saved")
        void readOnlyUserCannotWrite(String requester) throws Exception {
            // Act
            AccessDeniedException register = assertThrows(AccessDeniedException.class,
                    () -> service.registerPatient(requester, ana()));
            AccessDeniedException modify = assertThrows(AccessDeniedException.class,
                    () -> service.modifyPatient(requester, "P-0001", luciaChanged("HC-0000001")));

            // Assert
            assertAll(
                    () -> assertEquals(requester, register.getRequester()),
                    () -> assertEquals(requester, modify.getRequester()),
                    () -> assertEquals(List.of(
                            new AuditEntry(requester, DENIED, PATIENTS),
                            new AuditEntry(requester, DENIED, "PATIENT:P-0001")), audit.entries()));
            // Nothing was saved or changed
            assertAll(
                    () -> assertEquals(List.of("P-0001", "P-0002", "P-0003"), idsOf(allPatients())),
                    () -> assertEquals("Lucía Ejemplo Prueba",
                            service.getPatient(ADMISSIONS, "P-0001").getFullName()));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {INACTIVE_ORDER_PROCEDURES, INACTIVE_APPOINTMENTS})
        @DisplayName("TC12S-80: an inactive user is denied in every operation even with a read permission")
        void inactiveReadUserIsDenied(String requester) throws Exception {
            assertDeniedInEveryOperation(requester);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {ORDER_PROCEDURES_USER, APPOINTMENTS_USER})
        @DisplayName("TC12S-81: a read user gets the same error as the Admissions staff for an unknown or null id")
        void readUserGetsTheErrorOfAnUnknownId(String requester) {
            // Act
            assertErrors(List.of("There is no patient with the id P-9999"),
                    () -> service.getPatient(requester, "P-9999"));
            assertErrors(List.of("There is no patient with the id null"),
                    () -> service.getPatient(requester, null));

            // Assert
            assertTrue(audit.entries().isEmpty(), "nothing audited");
        }

        /** Exercises each of the five read permissions in isolation. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {ADMISSIONS, ORDER_PROCEDURES_USER, APPOINTMENTS_USER, EXECUTION_USER, REPORT_USER})
        @DisplayName("TC12S-82: each individual read permission allows the audited patient read")
        void singlePermissionReadsPatient(String requester) throws Exception {
            // Arrange
            Patient expected = repository.findById("P-0002");

            // Act
            Patient read = service.getPatient(requester, "P-0002");

            // Assert
            assertAllFieldsEqual(expected, read);
            assertEquals(List.of(new AuditEntry(requester, ACCESSED, "PATIENT:P-0002")), audit.entries());
            assertAllFieldsEqual(expected, repository.findById("P-0002"));
        }

        /** Checks the denial when all five effective permissions are absent. */
        @Test
        @DisplayName("TC12S-83: an active user without permissions cannot read a patient")
        void noPermissionCannotReadPatient() {
            // Arrange
            List<Patient> original = repository.search("");

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> service.getPatient(PHYSICIAN, "P-0002"));

            // Assert
            assertEquals(PHYSICIAN, denied.getRequester());
            assertEquals(List.of(new AuditEntry(PHYSICIAN, DENIED, "PATIENT:P-0002")), audit.entries());
            assertEquals(original, repository.search(""));
        }

        /** Checks that an inactive account's assigned clinical permission cannot authorize a patient read. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {INACTIVE_EXECUTION_USER, INACTIVE_REPORT_USER})
        @DisplayName("TC12S-84: an inactive user with an assigned clinical permission cannot read a patient")
        void inactiveClinicalUserCannotReadPatient(String requester) {
            // Arrange
            List<Patient> original = repository.search("");

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> service.getPatient(requester, "P-0002"));

            // Assert
            assertEquals(requester, denied.getRequester());
            assertEquals(List.of(new AuditEntry(requester, DENIED, "PATIENT:P-0002")), audit.entries());
            assertEquals(original, repository.search(""));
        }

        /** Checks that neither new clinical permission authorizes a search. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {EXECUTION_USER, REPORT_USER})
        @DisplayName("TC12S-85: either new clinical permission alone is insufficient to search for patients")
        void clinicalUserCannotSearch(String requester) {
            // Arrange
            List<Patient> original = repository.search("");

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> service.searchPatients(requester, ""));

            // Assert
            assertEquals(requester, denied.getRequester());
            assertEquals(List.of(new AuditEntry(requester, DENIED, PATIENTS)), audit.entries());
            assertEquals(original, repository.search(""));
        }

        /** Checks that registration still requires the patient management permission. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {EXECUTION_USER, REPORT_USER})
        @DisplayName("TC12S-86: either new clinical permission alone is insufficient to register a patient")
        void clinicalUserCannotRegister(String requester) {
            // Arrange
            Patient candidate = ana();

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> service.registerPatient(requester, candidate));

            // Assert
            assertEquals(requester, denied.getRequester());
            assertEquals(List.of(new AuditEntry(requester, DENIED, PATIENTS)), audit.entries());
            assertEquals(List.of("P-0001", "P-0002", "P-0003"), idsOf(repository.search("")));
        }

        /** Checks that modification still requires the patient management permission. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {EXECUTION_USER, REPORT_USER})
        @DisplayName("TC12S-87: either new clinical permission alone is insufficient to modify a patient")
        void clinicalUserCannotModify(String requester) {
            // Arrange
            Patient original = repository.findById("P-0001");
            Patient changed = luciaChanged("HC-0000001");

            // Act
            AccessDeniedException denied = assertThrows(AccessDeniedException.class,
                    () -> service.modifyPatient(requester, "P-0001", changed));

            // Assert
            assertEquals(requester, denied.getRequester());
            assertEquals(List.of(new AuditEntry(requester, DENIED, "PATIENT:P-0001")), audit.entries());
            assertAllFieldsEqual(original, repository.findById("P-0001"));
        }
    }

    @Nested
    @DisplayName("Registering a patient: valid data")
    class RegisterValidTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @Test
        @DisplayName("TC12S-15: a valid patient gets P-0004, keeps its data, is active and is audited")
        void validPatientIsRegistered() throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS, ana());

            // Assert
            assertAll(
                    () -> assertEquals("P-0004", saved.getPatientId()),
                    () -> assertEquals("HC-1234567", saved.getIdentifier()),
                    () -> assertEquals("00000000T", saved.getNationalId()),
                    () -> assertEquals("Ana Prueba Inventada", saved.getFullName()),
                    () -> assertEquals(BIRTH, saved.getDateOfBirth()),
                    () -> assertEquals(Sex.FEMALE, saved.getSex()),
                    () -> assertEquals("Calle Falsa 1", saved.getAddress()),
                    () -> assertEquals("600111222", saved.getPhone()),
                    () -> assertEquals("ana.prueba@example.test", saved.getEmail()),
                    () -> assertTrue(saved.isActive()),
                    () -> assertEquals(List.of(new AuditEntry(ADMISSIONS, REGISTERED, "PATIENT:P-0004")),
                            audit.entries()));
            assertAllFieldsEqual(saved, service.getPatient(ADMISSIONS, "P-0004"));
        }

        @Test
        @DisplayName("TC12S-16: the id and the inactive state sent by the client are ignored")
        void sentIdAndActiveAreIgnored() throws Exception {
            // Arrange
            Patient sent = new Patient("P-9999", "HC-1234567", "", "Ana Prueba Inventada", BIRTH, Sex.FEMALE, "", "",
                    "", false);

            // Act
            Patient saved = service.registerPatient(ADMISSIONS, sent);

            // Assert
            assertAll(
                    () -> assertEquals("P-0004", saved.getPatientId()),
                    () -> assertTrue(saved.isActive()),
                    () -> assertThrows(ValidationException.class, () -> service.getPatient(ADMISSIONS, "P-9999")));
        }

        @Test
        @DisplayName("TC12S-17: every text is saved without the spaces at the ends")
        void textsAreStripped() throws Exception {
            // Arrange
            Patient sent = new Patient(null, "  HC-1234567 ", " 00000000T ", "  Ana Prueba Inventada  ", BIRTH,
                    Sex.FEMALE, "  Calle Falsa 1 ", " 600111222  ", "  ana.prueba@example.test ", true);

            // Act
            Patient saved = service.registerPatient(ADMISSIONS, sent);

            // Assert
            assertAllFieldsEqual(new Patient("P-0004", "HC-1234567", "00000000T", "Ana Prueba Inventada", BIRTH,
                    Sex.FEMALE, "Calle Falsa 1", "600111222", "ana.prueba@example.test", true), saved);
            assertAllFieldsEqual(saved, service.getPatient(ADMISSIONS, "P-0004"));
        }

        @ParameterizedTest(name = "optional fields = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "\t"})
        @DisplayName("TC12S-18: the national ID, address, phone and e-mail are optional and saved as empty")
        void optionalFieldsCanBeEmpty(String empty) throws Exception {
            // Arrange
            Patient sent = new Patient(null, "HC-1234567", empty, "Ana Prueba Inventada", BIRTH, Sex.FEMALE, empty,
                    empty, empty, true);

            // Act
            Patient saved = service.registerPatient(ADMISSIONS, sent);

            // Assert
            assertAll(
                    () -> assertEquals("", saved.getNationalId()),
                    () -> assertEquals("", saved.getAddress()),
                    () -> assertEquals("", saved.getPhone()),
                    () -> assertEquals("", saved.getEmail()));
        }

        @Test
        @DisplayName("TC12S-19: two registrations get consecutive ids")
        void idsAreConsecutive() throws Exception {
            // Act
            Patient first = service.registerPatient(ADMISSIONS, ana());
            Patient second = service.registerPatient(ADMISSIONS,
                    patient("HC-7654321", "Bruno Prueba Inventado", BIRTH, Sex.MALE, "", ""));

            // Assert
            assertAll(
                    () -> assertEquals("P-0004", first.getPatientId()),
                    () -> assertEquals("P-0005", second.getPatientId()),
                    () -> assertEquals(5, allPatients().size()));
        }

        @Test
        @DisplayName("TC12S-20: a date of birth of today is valid")
        void dateOfBirthTodayIsValid() throws Exception {
            // Arrange
            LocalDate today = LocalDate.now();

            // Act
            Patient saved = service.registerPatient(ADMISSIONS,
                    patient("HC-1234567", "Bebé Prueba Inventada", today, Sex.UNSPECIFIED, "", ""));

            // Assert
            assertEquals(today, saved.getDateOfBirth());
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(Sex.class)
        @DisplayName("TC12S-21: every value of Sex is accepted")
        void everySexIsAccepted(Sex sex) throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS,
                    patient("HC-1234567", "Ana Prueba Inventada", BIRTH, sex, "", ""));

            // Assert
            assertEquals(sex, saved.getSex());
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"a@b.c", "name.surname@sub.example.test", "ana+urg@example.test"})
        @DisplayName("TC12S-22: e-mails of the form name@domain.ext are accepted, the shortest one too")
        void validEmailsAreAccepted(String email) throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS, withEmail(email));

            // Assert
            assertEquals(email, saved.getEmail());
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"600111222", "346001112223334", "600 111 222", "+34600111222", "+34 600 111 222"})
        @DisplayName("TC12S-23: phones of 9 to 15 digits, with spaces or a leading + sign, are accepted as given")
        void validPhonesAreAccepted(String phone) throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS, withPhone(phone));

            // Assert
            assertEquals(phone, saved.getPhone());
        }
    }

    @Nested
    @DisplayName("Registering a patient: invalid data")
    class RegisterInvalidTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @Test
        @DisplayName("TC12S-24: a null patient is rejected")
        void nullPatientIsRejected() throws Exception {
            assertRegisterRejected(List.of(PATIENT_REQUIRED), null);
        }

        @ParameterizedTest(name = "identifier = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("TC12S-25: the identifier is required")
        void identifierIsRequired(String identifier) throws Exception {
            assertRegisterRejected(List.of(IDENTIFIER_REQUIRED),
                    patient(identifier, "Ana Prueba Inventada", BIRTH, Sex.FEMALE, "", ""));
        }

        @ParameterizedTest(name = "full name = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("TC12S-26: the full name is required")
        void fullNameIsRequired(String fullName) throws Exception {
            assertRegisterRejected(List.of(NAME_REQUIRED),
                    patient("HC-1234567", fullName, BIRTH, Sex.FEMALE, "", ""));
        }

        @Test
        @DisplayName("TC12S-27: the date of birth is required")
        void dateOfBirthIsRequired() throws Exception {
            assertRegisterRejected(List.of(DATE_REQUIRED),
                    patient("HC-1234567", "Ana Prueba Inventada", null, Sex.FEMALE, "", ""));
        }

        @ParameterizedTest(name = "today + {0} days")
        @ValueSource(ints = {1, 365})
        @DisplayName("TC12S-28: a date of birth in the future (tomorrow, in a year) is rejected")
        void futureDateOfBirthIsRejected(int days) throws Exception {
            assertRegisterRejected(List.of(DATE_FUTURE),
                    patient("HC-1234567", "Ana Prueba Inventada", LocalDate.now().plusDays(days), Sex.FEMALE, "", ""));
        }

        @Test
        @DisplayName("TC12S-29: the sex is required")
        void sexIsRequired() throws Exception {
            assertRegisterRejected(List.of(SEX_REQUIRED),
                    patient("HC-1234567", "Ana Prueba Inventada", BIRTH, null, "", ""));
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"ana", "ana@example", "ana.example.test", "ana@@example.test",
            "ana prueba@example.test", "@example.test", "ana@.test", "ana@example."})
        @DisplayName("TC12S-30: an e-mail without the form name@domain.ext is rejected")
        void invalidEmailIsRejected(String email) throws Exception {
            assertRegisterRejected(List.of(EMAIL_FORM), withEmail(email));
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"60011122", "3460011122233344", "60011122a", "+", "++34600111222", "600-111-222",
            "34+600111222"})
        @DisplayName("TC12S-31: a phone that does not have 9 to 15 digits is rejected")
        void invalidPhoneIsRejected(String phone) throws Exception {
            assertRegisterRejected(List.of(PHONE_DIGITS), withPhone(phone));
        }

        @Test
        @DisplayName("TC12S-32: every error comes together, in the order of the rules")
        void everyErrorComesTogether() throws Exception {
            assertRegisterRejected(
                    List.of(IDENTIFIER_REQUIRED, NAME_REQUIRED, DATE_REQUIRED, SEX_REQUIRED, EMAIL_FORM, PHONE_DIGITS),
                    patient(" ", "", null, null, "12", "ana"));
        }

        @Test
        @DisplayName("TC12S-33: with a future date, its message takes the place of the required date")
        void everyErrorWithAFutureDate() throws Exception {
            assertRegisterRejected(
                    List.of(IDENTIFIER_REQUIRED, NAME_REQUIRED, DATE_FUTURE, SEX_REQUIRED, EMAIL_FORM, PHONE_DIGITS),
                    patient(null, null, LocalDate.now().plusDays(1), null, "+", "ana@"));
        }

        @Test
        @DisplayName("TC12S-34: invalid data with an existing identifier is a validation error, not a duplicate")
        void validationComesBeforeTheDuplicate() throws Exception {
            assertRegisterRejected(List.of(SEX_REQUIRED),
                    patient("HC-0000001", "Lucía Ejemplo Prueba", BIRTH, null, "", ""));
        }
    }

    @Nested
    @DisplayName("Duplicate patient")
    class DuplicateTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @ParameterizedTest(name = "identifier = \"{0}\"")
        @ValueSource(strings = {"HC-0000001", "  hc-0000001 "})
        @DisplayName("TC12S-35/36: an existing identifier, also in other case and with spaces, gives the existing "
                + "patient")
        void duplicateCarriesTheExistingPatient(String identifier) throws Exception {
            // Arrange
            Patient lucia = service.getPatient(ADMISSIONS, "P-0001");
            audit.clear();

            // Act
            DuplicatePatientException exception = assertThrows(DuplicatePatientException.class,
                    () -> service.registerPatient(ADMISSIONS,
                            patient(identifier, "Otra Persona Inventada", BIRTH, Sex.MALE, "", "")));

            // Assert
            assertAll(
                    () -> assertEquals("A patient with the identifier HC-0000001 already exists",
                            exception.getMessage()),
                    () -> assertEquals(List.of(new AuditEntry(ADMISSIONS, ACCESSED, "PATIENT:P-0001")),
                            audit.entries()));
            assertAllFieldsEqual(lucia, exception.getExistingPatient());
        }

        @Test
        @DisplayName("TC12S-37: after a duplicate nothing is saved and the next id is still P-0004")
        void duplicateSavesNothing() throws Exception {
            // Act
            assertThrows(DuplicatePatientException.class,
                    () -> service.registerPatient(ADMISSIONS,
                            patient("HC-0000002", "Otra Persona Inventada", BIRTH, Sex.MALE, "", "")));

            // Assert
            assertAll(
                    () -> assertEquals(List.of(new AuditEntry(ADMISSIONS, ACCESSED, "PATIENT:P-0002")),
                            audit.entries()),
                    () -> assertEquals(3, allPatients().size()),
                    () -> assertEquals("Mario Demo Simulado",
                            service.getPatient(ADMISSIONS, "P-0002").getFullName()),
                    () -> assertEquals("P-0004", service.registerPatient(ADMISSIONS, ana()).getPatientId()));
        }

        @Test
        @DisplayName("TC12S-38: an identifier with one more character is not a duplicate")
        void longerIdentifierIsNotADuplicate() throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS,
                    patient("HC-00000011", "Otra Persona Inventada", BIRTH, Sex.MALE, "", ""));

            // Assert
            assertEquals("P-0004", saved.getPatientId());
        }

        @Test
        @DisplayName("TC12S-39: a registered patient is found as duplicate of a later registration")
        void registeredPatientIsADuplicateLater() throws Exception {
            // Arrange
            service.registerPatient(ADMISSIONS, ana());

            // Act
            DuplicatePatientException exception = assertThrows(DuplicatePatientException.class,
                    () -> service.registerPatient(ADMISSIONS, ana()));

            // Assert
            assertAll(
                    () -> assertEquals("P-0004", exception.getExistingPatient().getPatientId()),
                    () -> assertEquals(4, allPatients().size()));
        }
    }

    @Nested
    @DisplayName("Modifying a patient")
    class ModifyTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @Test
        @DisplayName("TC12S-40: a valid change is saved, keeps the id and the identifier, and is audited")
        void validChangeIsSaved() throws Exception {
            // Act
            Patient saved = service.modifyPatient(ADMISSIONS, "P-0001", luciaChanged("HC-0000001"));

            // Assert
            Patient expected = new Patient("P-0001", "HC-0000001", "11111111H", "Lucía Ejemplo Cambiada",
                    LocalDate.of(1981, 4, 15), Sex.UNSPECIFIED, "Calle Nueva 9, 13002 Ciudad Real",
                    "+34 600 999 888", "lucia.nueva@example.test", true);
            assertAllFieldsEqual(expected, saved);
            assertEquals(List.of(new AuditEntry(ADMISSIONS, MODIFIED, "PATIENT:P-0001")), audit.entries());
            assertAllFieldsEqual(expected, service.getPatient(ADMISSIONS, "P-0001"));
            assertEquals(List.of("P-0001", "P-0002", "P-0003"), idsOf(allPatients()));
        }

        @Test
        @DisplayName("TC12S-41: the same identifier in other case and with spaces is accepted and not changed")
        void sameIdentifierInOtherCaseIsAccepted() throws Exception {
            // Act
            Patient saved = service.modifyPatient(ADMISSIONS, "P-0001", luciaChanged(" hc-0000001 "));

            // Assert
            assertAll(
                    () -> assertEquals("HC-0000001", saved.getIdentifier()),
                    () -> assertEquals("HC-0000001", service.getPatient(ADMISSIONS, "P-0001").getIdentifier()));
        }

        @Test
        @DisplayName("TC12S-42: another identifier is rejected, and nothing changes or is audited")
        void identifierCannotBeChanged() throws Exception {
            // Act
            assertErrors(List.of(IDENTIFIER_FIXED),
                    () -> service.modifyPatient(ADMISSIONS, "P-0001", luciaChanged("HC-0000002")));

            // Assert
            assertTrue(audit.entries().isEmpty());
            assertEquals("Lucía Ejemplo Prueba", service.getPatient(ADMISSIONS, "P-0001").getFullName());
        }

        @Test
        @DisplayName("TC12S-43: the id and the active state in the data are ignored: only the patient of the id changes")
        void idAndActiveInTheDataAreIgnored() throws Exception {
            // Arrange
            Patient mario = service.getPatient(ADMISSIONS, "P-0002");
            Patient data = new Patient("P-0002", "HC-0000001", "", "Lucía Ejemplo Cambiada", BIRTH, Sex.FEMALE, "",
                    "", "", false);

            // Act
            Patient saved = service.modifyPatient(ADMISSIONS, "P-0001", data);

            // Assert
            assertAll(
                    () -> assertEquals("P-0001", saved.getPatientId()),
                    () -> assertTrue(saved.isActive()),
                    () -> assertTrue(service.getPatient(ADMISSIONS, "P-0001").isActive()));
            assertAllFieldsEqual(mario, service.getPatient(ADMISSIONS, "P-0002"));
        }

        @ParameterizedTest(name = "id = {0}")
        @ValueSource(strings = {"P-9999", "p-0001", ""})
        @DisplayName("TC12S-44: an unknown id is rejected and nothing is audited")
        void unknownIdIsRejected(String patientId) {
            // Act
            assertErrors(List.of("There is no patient with the id " + patientId),
                    () -> service.modifyPatient(ADMISSIONS, patientId, luciaChanged("HC-0000001")));

            // Assert
            assertTrue(audit.entries().isEmpty());
        }

        @Test
        @DisplayName("TC12S-44: a null id is rejected as an unknown id")
        void nullIdIsRejected() {
            // Act
            assertErrors(List.of("There is no patient with the id null"),
                    () -> service.modifyPatient(ADMISSIONS, null, luciaChanged("HC-0000001")));

            // Assert
            assertTrue(audit.entries().isEmpty());
        }

        @Test
        @DisplayName("TC12S-45: a null patient is rejected")
        void nullPatientIsRejected() throws Exception {
            // Act
            assertErrors(List.of(PATIENT_REQUIRED), () -> service.modifyPatient(ADMISSIONS, "P-0001", null));

            // Assert
            assertTrue(audit.entries().isEmpty());
            assertEquals("Lucía Ejemplo Prueba", service.getPatient(ADMISSIONS, "P-0001").getFullName());
        }

        @Test
        @DisplayName("TC12S-46: every error comes together, and the changed identifier comes last")
        void everyErrorComesTogether() throws Exception {
            // Act
            assertErrors(List.of(NAME_REQUIRED, DATE_FUTURE, SEX_REQUIRED, EMAIL_FORM, PHONE_DIGITS, IDENTIFIER_FIXED),
                    () -> service.modifyPatient(ADMISSIONS, "P-0001",
                            patient("HC-0000009", "  ", LocalDate.now().plusDays(1), null, "6001112223334445",
                                    "lucia@example")));

            // Assert
            assertTrue(audit.entries().isEmpty());
            assertAllFieldsEqual(new Patient("P-0001", "HC-0000001", "", "Lucía Ejemplo Prueba",
                    LocalDate.of(1980, 3, 14), Sex.FEMALE, "Calle Inventada 1, 13001 Ciudad Real", "600000001",
                    "lucia.ejemplo@example.test", true), service.getPatient(ADMISSIONS, "P-0001"));
        }

        @Test
        @DisplayName("TC12S-47: a blank identifier is required and also counts as a change")
        void blankIdentifierGivesBothMessages() {
            assertErrors(List.of(IDENTIFIER_REQUIRED, IDENTIFIER_FIXED),
                    () -> service.modifyPatient(ADMISSIONS, "P-0001", luciaChanged("   ")));
        }

        @Test
        @DisplayName("TC12S-48: the texts are stripped, the optional fields become empty and today is a valid date")
        void modificationIsCleaned() throws Exception {
            // Arrange
            LocalDate today = LocalDate.now();
            Patient data = new Patient(null, "HC-0000001", null, "  Lucía Ejemplo Prueba  ", today, Sex.FEMALE,
                    null, null, null, true);

            // Act
            Patient saved = service.modifyPatient(ADMISSIONS, "P-0001", data);

            // Assert
            assertAllFieldsEqual(new Patient("P-0001", "HC-0000001", "", "Lucía Ejemplo Prueba", today, Sex.FEMALE,
                    "", "", "", true), saved);
        }
    }

    @Nested
    @DisplayName("Reading a patient")
    class GetPatientTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @Test
        @DisplayName("TC12S-49: an existing patient is returned with every field, and the access is audited once")
        void existingPatientIsReturned() throws Exception {
            // Act
            Patient mario = service.getPatient(ADMISSIONS, "P-0002");

            // Assert
            assertAllFieldsEqual(new Patient("P-0002", "HC-0000002", "", "Mario Demo Simulado",
                    LocalDate.of(1975, 11, 2), Sex.MALE, "Avenida de Muestra 22, 45001 Toledo", "600000002",
                    "mario.demo@example.test", true), mario);
            assertEquals(List.of(new AuditEntry(ADMISSIONS, ACCESSED, "PATIENT:P-0002")), audit.entries());
        }

        @Test
        @DisplayName("TC12S-50: an unknown or null id is rejected and nothing is audited")
        void unknownIdIsRejected() {
            // Act
            assertErrors(List.of("There is no patient with the id P-9999"),
                    () -> service.getPatient(ADMISSIONS, "P-9999"));
            assertErrors(List.of("There is no patient with the id null"),
                    () -> service.getPatient(ADMISSIONS, null));

            // Assert
            assertTrue(audit.entries().isEmpty());
        }

        @Test
        @DisplayName("TC12S-51: a patient just registered can be read")
        void registeredPatientCanBeRead() throws Exception {
            // Arrange
            Patient registered = service.registerPatient(ADMISSIONS, ana());

            // Act
            Patient read = service.getPatient(ADMISSIONS, registered.getPatientId());

            // Assert
            assertAllFieldsEqual(registered, read);
        }
    }

    @Nested
    @DisplayName("Searching patients")
    class SearchTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @Test
        @DisplayName("TC12S-52: a part of the identifier finds the patient")
        void partOfTheIdentifier() throws Exception {
            assertEquals(List.of("P-0002"), idsOf(service.searchPatients(ADMISSIONS, "0002")));
        }

        @Test
        @DisplayName("TC12S-53: a part of the full name finds the patient, ignoring case")
        void partOfTheFullNameIgnoringCase() throws Exception {
            assertAll(
                    () -> assertEquals(List.of("P-0003"), idsOf(service.searchPatients(ADMISSIONS, "muestra"))),
                    () -> assertEquals(List.of("P-0001"), idsOf(service.searchPatients(ADMISSIONS, "EJEMPLO"))));
        }

        @Test
        @DisplayName("TC12S-54: the spaces at the ends of the text are ignored")
        void spacesAtTheEndsAreIgnored() throws Exception {
            assertEquals(List.of("P-0002"), idsOf(service.searchPatients(ADMISSIONS, "  mario  ")));
        }

        @ParameterizedTest(name = "filters = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("TC12S-55: an empty or null text returns every patient in the order of saving")
        void emptyTextReturnsEveryPatient(String filters) throws Exception {
            assertEquals(List.of("P-0001", "P-0002", "P-0003"), idsOf(service.searchPatients(ADMISSIONS, filters)));
        }

        @Test
        @DisplayName("TC12S-56: a text that matches nothing returns an empty list")
        void noMatchReturnsEmpty() throws Exception {
            assertTrue(service.searchPatients(ADMISSIONS, "zzz").isEmpty());
        }

        @Test
        @DisplayName("TC12S-57: the patients come in the order in which they were saved")
        void orderOfSaving() throws Exception {
            // Arrange
            service.registerPatient(ADMISSIONS, ana());

            // Act
            List<Patient> found = service.searchPatients(ADMISSIONS, "hc-");

            // Assert
            assertEquals(List.of("P-0001", "P-0002", "P-0003", "P-0004"), idsOf(found));
        }

        @Test
        @DisplayName("TC12S-58: every search is audited once, also when it finds nothing")
        void everySearchIsAuditedOnce() throws Exception {
            // Act
            service.searchPatients(ADMISSIONS, "zzz");
            service.searchPatients(ADMISSIONS, "");

            // Assert
            assertEquals(List.of(
                    new AuditEntry(ADMISSIONS, ACCESSED, PATIENTS),
                    new AuditEntry(ADMISSIONS, ACCESSED, PATIENTS)), audit.entries());
        }
    }

    @Nested
    @DisplayName("Construction")
    class ConstructionTests {

        @Test
        @DisplayName("TC12S-64: the service saves in the repository it is given, and it is an IPatientService")
        void serviceUsesTheGivenRepository() throws Exception {
            // Arrange
            InMemoryPatientRepository repository = new InMemoryPatientRepository();
            PatientService own = new PatientService(repository, new FakeRoleManagementService(), audit);

            // Act
            Patient saved = own.registerPatient(ADMISSIONS, ana());

            // Assert
            assertAll(
                    () -> assertInstanceOf(IPatientService.class, own),
                    () -> assertEquals("P-0001", saved.getPatientId()),
                    () -> assertSame(saved, repository.findById("P-0001")),
                    () -> assertNull(repository.findById("P-0002")),
                    () -> assertFalse(repository.search("").isEmpty()));
        }
    }

    @Nested
    @DisplayName("Identifier ignoring case, spaces and - (R-02)")
    class IdentifierKeyTests {

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @ParameterizedTest(name = "identifier = \"{0}\"")
        @ValueSource(strings = {"HC 0000001", "HC0000001", "hc0000001", "hc - 0000 001", " HC--0000001 "})
        @DisplayName("TC12S-69: an identifier that differs only in case, spaces or - is a duplicate of the existing one")
        void identifierWithOtherSpacesIsADuplicate(String identifier) throws Exception {
            // Act
            DuplicatePatientException exception = assertThrows(DuplicatePatientException.class,
                    () -> service.registerPatient(ADMISSIONS,
                            patient(identifier, "Otra Persona Inventada", BIRTH, Sex.MALE, "", "")));

            // Assert
            assertAll(
                    () -> assertEquals("P-0001", exception.getExistingPatient().getPatientId()),
                    () -> assertEquals("HC-0000001", exception.getExistingPatient().getIdentifier()),
                    () -> assertEquals(List.of(new AuditEntry(ADMISSIONS, ACCESSED, "PATIENT:P-0001")),
                            audit.entries()),
                    () -> assertEquals(3, allPatients().size()));
        }

        @Test
        @DisplayName("TC12S-69: a new identifier is saved as it was typed, only stripped")
        void newIdentifierIsSavedAsTyped() throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS,
                    patient(" hc 12-34 567 ", "Ana Prueba Inventada", BIRTH, Sex.FEMALE, "", ""));

            // Assert
            assertAll(
                    () -> assertEquals("P-0004", saved.getPatientId()),
                    () -> assertEquals("hc 12-34 567", saved.getIdentifier()),
                    () -> assertEquals("hc 12-34 567", service.getPatient(ADMISSIONS, "P-0004").getIdentifier()));
        }

        @ParameterizedTest(name = "identifier = \"{0}\"")
        @ValueSource(strings = {"HC 0000001", "HC0000001", "hc0000001", "hc - 0000 001"})
        @DisplayName("TC12S-70: in a modification, the identifier changed only in case, spaces or - is not a change")
        void identifierWithOtherSpacesIsNotAChange(String identifier) throws Exception {
            // Act
            Patient saved = service.modifyPatient(ADMISSIONS, "P-0001", luciaChanged(identifier));

            // Assert
            assertAll(
                    () -> assertEquals("HC-0000001", saved.getIdentifier()),
                    () -> assertEquals("Lucía Ejemplo Cambiada", saved.getFullName()),
                    () -> assertEquals("HC-0000001", service.getPatient(ADMISSIONS, "P-0001").getIdentifier()));
        }

        @ParameterizedTest(name = "identifier = \"{0}\"")
        @ValueSource(strings = {"HC 0000002", "HC0000011", "HC-000001"})
        @DisplayName("TC12S-70: in a modification, a really different identifier still cannot be changed")
        void reallyDifferentIdentifierIsRejected(String identifier) throws Exception {
            // Act
            assertErrors(List.of(IDENTIFIER_FIXED),
                    () -> service.modifyPatient(ADMISSIONS, "P-0001", luciaChanged(identifier)));

            // Assert
            assertTrue(audit.entries().isEmpty());
            assertEquals("Lucía Ejemplo Prueba", service.getPatient(ADMISSIONS, "P-0001").getFullName());
        }
    }

    @Nested
    @DisplayName("Searching ignoring accents (R-03)")
    class SearchAccentTests {

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"lucia", "LUCIA", "Lucía", "LUCÍA", "lucía ejemplo"})
        @DisplayName("TC12S-72: the search of the service ignores accents as well as case")
        void searchIgnoresAccents(String text) throws Exception {
            // Arrange
            audit.clear();

            // Act
            List<Patient> found = service.searchPatients(ADMISSIONS, text);

            // Assert
            assertAll(
                    () -> assertEquals(List.of("P-0001"), idsOf(found)),
                    () -> assertEquals(List.of(new AuditEntry(ADMISSIONS, ACCESSED, PATIENTS)), audit.entries()));
        }

        @Test
        @DisplayName("TC12S-72: a text with an accent finds a name written without it")
        void accentInTheTextFindsANameWithoutIt() throws Exception {
            // Arrange
            service.registerPatient(ADMISSIONS,
                    patient("HC-1234567", "Lucia Sin Tilde", BIRTH, Sex.FEMALE, "", ""));

            // Act
            List<Patient> found = service.searchPatients(ADMISSIONS, "Lucía");

            // Assert
            assertEquals(List.of("P-0001", "P-0004"), idsOf(found));
        }
    }

    @Nested
    @DisplayName("Rules of the data (R-04)")
    class DataRuleTests {
        private static final String DATE_TOO_OLD = "The date of birth cannot be before 01/01/1900";

        @BeforeEach
        void clearAudit() {
            audit.clear();
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"ana@example.test.", "ana@example..test", "@example.test", "ana@.test", "ana@",
            "ana@example", "ana@example.", ".@"})
        @DisplayName("TC12S-73: an e-mail with an empty part (name, domain or extension) is rejected")
        void emailWithAnEmptyPartIsRejected(String email) throws Exception {
            assertRegisterRejected(List.of(EMAIL_FORM), withEmail(email));
        }

        @Test
        @DisplayName("TC12S-73: an e-mail with an empty part is also rejected in a modification")
        void emailWithAnEmptyPartIsRejectedInAModification() throws Exception {
            // Arrange
            Patient changed = new Patient(null, "HC-0000001", "", "Lucía Ejemplo Prueba", LocalDate.of(1980, 3, 14),
                    Sex.FEMALE, "", "", "lucia@example..test", true);

            // Act
            assertErrors(List.of(EMAIL_FORM), () -> service.modifyPatient(ADMISSIONS, "P-0001", changed));

            // Assert
            assertTrue(audit.entries().isEmpty());
        }

        @Test
        @DisplayName("TC12S-74: the date of birth 01/01/1900 is accepted (lower limit)")
        void firstDayOf1900IsAccepted() throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS,
                    patient("HC-1234567", "Ana Prueba Inventada", LocalDate.of(1900, 1, 1), Sex.FEMALE, "", ""));

            // Assert
            assertEquals(LocalDate.of(1900, 1, 1), saved.getDateOfBirth());
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"1899-12-31", "1800-06-15"})
        @DisplayName("TC12S-74: a date of birth before 01/01/1900 is rejected with its message")
        void dateBefore1900IsRejected(String date) throws Exception {
            assertRegisterRejected(List.of(DATE_TOO_OLD),
                    patient("HC-1234567", "Ana Prueba Inventada", LocalDate.parse(date), Sex.FEMALE, "", ""));
        }

        @Test
        @DisplayName("TC12S-74: a date of birth before 01/01/1900 is also rejected in a modification")
        void dateBefore1900IsRejectedInAModification() throws Exception {
            // Arrange
            Patient changed = new Patient(null, "HC-0000001", "", "Lucía Ejemplo Prueba", LocalDate.of(1899, 12, 31),
                    Sex.FEMALE, "", "", "", true);

            // Act
            assertErrors(List.of(DATE_TOO_OLD), () -> service.modifyPatient(ADMISSIONS, "P-0001", changed));

            // Assert
            assertEquals(LocalDate.of(1980, 3, 14), service.getPatient(ADMISSIONS, "P-0001").getDateOfBirth());
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"600 111 222", "6 0 0 1 1 1 2 2 2", "346 001 112 223 334", "+34 600 111 222 3334"})
        @DisplayName("TC12S-75: a phone with inner spaces counts only its digits: 9 and 15 digits are accepted")
        void phoneWithSpacesAtTheLimitsIsAccepted(String phone) throws Exception {
            // Act
            Patient saved = service.registerPatient(ADMISSIONS, withPhone(phone));

            // Assert
            assertEquals(phone, saved.getPhone());
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"600 111 22", "6 0 0 1 1 1 2 2", "346 001 112 223 3345", "+34 600 111 222 33345"})
        @DisplayName("TC12S-75: a phone with inner spaces of 8 or 16 digits is rejected")
        void phoneWithSpacesOutOfTheLimitsIsRejected(String phone) throws Exception {
            assertRegisterRejected(List.of(PHONE_DIGITS), withPhone(phone));
        }
    }

    @Nested
    @DisplayName("Ids with a repository that already has patients (F-11)")
    class NextIdTests {

        private Patient stored(String patientId, String identifier) {
            return new Patient(patientId, identifier, "", "Persona Guardada Inventada", BIRTH, Sex.MALE, "", "", "",
                    true);
        }

        @Test
        @DisplayName("TC12S-76: the next id comes after the highest P-nnnn of the repository, and none is overwritten")
        void nextIdAfterTheHighest() throws Exception {
            // Arrange
            InMemoryPatientRepository repository = new InMemoryPatientRepository();
            Patient seventh = stored("P-0007", "HC-7000007");
            Patient third = stored("P-0003", "HC-3000003");
            repository.save(seventh);
            repository.save(third);
            PatientService own = new PatientService(repository, new FakeRoleManagementService(), audit);

            // Act
            Patient first = own.registerPatient(ADMISSIONS, ana());
            Patient second = own.registerPatient(ADMISSIONS,
                    patient("HC-7654321", "Otra Persona Inventada", BIRTH, Sex.MALE, "", ""));

            // Assert
            assertAll(
                    () -> assertEquals("P-0008", first.getPatientId()),
                    () -> assertEquals("P-0009", second.getPatientId()),
                    () -> assertSame(seventh, repository.findById("P-0007")),
                    () -> assertSame(third, repository.findById("P-0003")),
                    () -> assertEquals(4, repository.search("").size()));
        }

        @Test
        @DisplayName("TC12S-76: with an empty repository the first id is P-0001")
        void emptyRepositoryStartsAtOne() throws Exception {
            // Arrange
            PatientService own = new PatientService(new InMemoryPatientRepository(), new FakeRoleManagementService(),
                    audit);

            // Act
            Patient saved = own.registerPatient(ADMISSIONS, ana());

            // Assert
            assertEquals("P-0001", saved.getPatientId());
        }

        @Test
        @DisplayName("TC12S-76: the ids that are not of the form P-nnnn are ignored when counting")
        void otherIdsAreIgnored() throws Exception {
            // Arrange
            InMemoryPatientRepository repository = new InMemoryPatientRepository();
            repository.save(stored("P-0002", "HC-2000002"));
            repository.save(stored("Q-0050", "HC-5000050"));
            repository.save(stored("P-00a9", "HC-9000009"));
            repository.save(stored("P-", "HC-1000001"));
            repository.save(stored("P-123456789", "HC-1234560"));
            repository.save(stored(null, "HC-8000008"));
            PatientService own = new PatientService(repository, new FakeRoleManagementService(), audit);

            // Act
            Patient saved = own.registerPatient(ADMISSIONS, ana());

            // Assert
            assertAll(
                    () -> assertEquals("P-0003", saved.getPatientId()),
                    () -> assertEquals(7, repository.search("").size()));
        }

        @Test
        @DisplayName("TC12S-76: the seed data is not loaded into a repository that already has patients")
        void seedIsNotLoadedOverExistingPatients() throws Exception {
            // Arrange
            InMemoryPatientRepository repository = new InMemoryPatientRepository();
            repository.save(stored("P-0005", "HC-5000005"));
            PatientService own = new PatientService(repository, new FakeRoleManagementService(), audit);

            // Act
            own.loadSeedData();

            // Assert
            assertEquals(List.of("P-0005"), idsOf(repository.search("")));
        }
    }

    @Nested
    @DisplayName("Discharge patient (UC12, #282)")
    class DischargeTests {
        private static final String APPOINTMENT_CANCELLED = "APPOINTMENT_CANCELLED";
        private static final String WAITLIST_REMOVED = "WAITLIST_REMOVED";
        private static final String SCHEDULING_NEED_CANCELLED = "SCHEDULING_NEED_CANCELLED";
        private static final String PATIENT_DISCHARGED = "PATIENT_DISCHARGED";
        private static final String CANCEL_ERROR_PREFIX =
                "The patient P-0001 could not be discharged because their appointments could not be cancelled: ";

        private List<String> timeline;
        private FakeAppointmentService appointments;
        private FakeClinicalOrderService orders;
        private PatientService dischargeService;

        @BeforeEach
        void setUpDischarge() {
            timeline = new ArrayList<>();
            appointments = new FakeAppointmentService(timeline);
            orders = new FakeClinicalOrderService(timeline);
            dischargeService = new PatientService(repository, new FakeRoleManagementService(), audit, appointments,
                    orders);
            dischargeService.loadSeedData();
            audit.clear();
        }

        private Appointment appointment(String id) {
            return new Appointment(id, "NEED-0001", "P-0001", "TT-01", "Room 1", PHYSICIAN,
                    LocalDateTime.of(2026, 12, 10, 9, 0), LocalDateTime.of(2026, 12, 10, 9, 15),
                    AppointmentStatus.BOOKED);
        }

        private WaitlistEntry waitlistEntry(String id) {
            return new WaitlistEntry(id, "NEED-0002", "P-0001", "TT-01", "PR-01",
                    LocalDateTime.of(2026, 12, 1, 10, 0), WaitlistStatus.WAITING);
        }

        private SchedulingNeed need(String id) {
            return new SchedulingNeed(id, "ORD-0001", LocalDate.of(2026, 12, 10), SchedulingNeedStatus.CANCELLED);
        }

        private Patient inactiveCopyOf(Patient original) {
            return new Patient(original.getPatientId(), original.getIdentifier(), original.getNationalId(),
                    original.getFullName(), original.getDateOfBirth(), original.getSex(), original.getAddress(),
                    original.getPhone(), original.getEmail(), false);
        }

        private void assertAuditMatchesSet(Set<AuditEntry> expected) {
            assertAll(
                    () -> assertEquals(expected.size(), audit.entries().size()),
                    () -> assertEquals(expected, Set.copyOf(audit.entries())));
        }

        private void assertDeniedActivePatient(String requester) {
            assertThrows(AccessDeniedException.class, () -> dischargeService.dischargePatient(requester, "P-0001"));
            assertAll(
                    () -> assertEquals(1, audit.entries().size()),
                    () -> assertEquals(requester, audit.entries().get(0).author()),
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(repository.findById("P-0001").isActive()));
        }

        private void assertDeniedBeforeValidation(String patientId) {
            assertThrows(AccessDeniedException.class, () -> dischargeService.dischargePatient(ADMIN, patientId));
            assertAll(
                    () -> assertEquals(1, audit.entries().size()),
                    () -> assertEquals(ADMIN, audit.entries().get(0).author()),
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()));
        }

        private void assertBlankPatientIdRejected(String patientId) {
            assertErrors(List.of(PATIENT_REQUIRED), () -> dischargeService.dischargePatient(ADMISSIONS, patientId));
            assertAll(
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()),
                    () -> assertTrue(repository.findById("P-0001").isActive()),
                    () -> assertTrue(repository.findById("P-0002").isActive()),
                    () -> assertTrue(repository.findById("P-0003").isActive()));
        }

        @Test
        @DisplayName("TC12D-01: active admissions staff with MANAGE_PATIENTS can discharge an active patient")
        void admissionsStaffCanDischargePatient() throws Exception {
            // Act
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertEquals("P-0001", result.getPatient().getPatientId()),
                    () -> assertFalse(result.getPatient().isActive()),
                    () -> assertTrue(result.getCancelledAppointmentIds().isEmpty()),
                    () -> assertTrue(result.getRemovedWaitlistEntryIds().isEmpty()),
                    () -> assertTrue(result.getCancelledNeedIds().isEmpty()),
                    () -> assertFalse(repository.findById("P-0001").isActive()),
                    () -> assertEquals(List.of(new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001")),
                            audit.entries()));
        }

        @Test
        @DisplayName("TC12D-02: administrator without MANAGE_PATIENTS is denied")
        void administratorIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(ADMIN);
        }

        @Test
        @DisplayName("TC12D-03: user with only ORDER_PROCEDURES is denied")
        void physicianWithOrderProceduresOnlyIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(ORDER_PROCEDURES_USER);
        }

        @Test
        @DisplayName("TC12D-04: user with only MANAGE_APPOINTMENTS is denied")
        void userWithManageAppointmentsOnlyIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(APPOINTMENTS_USER);
        }

        @Test
        @DisplayName("TC12D-05: user with only RECORD_EXECUTIONS is denied")
        void userWithRecordExecutionsOnlyIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(EXECUTION_USER);
        }

        @Test
        @DisplayName("TC12D-06: user with only WRITE_REPORTS is denied")
        void userWithWriteReportsOnlyIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(REPORT_USER);
        }

        @Test
        @DisplayName("TC12D-07: patient user without MANAGE_PATIENTS is denied")
        void patientUserIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(PATIENT_USER);
        }

        @Test
        @DisplayName("TC12D-08: inactive user with MANAGE_PATIENTS is denied")
        void inactiveUserWithManagePatientsIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(INACTIVE);
        }

        @Test
        @DisplayName("TC12D-09: unknown user is denied")
        void unknownUserIsDenied() {
            // Act & Assert
            assertDeniedActivePatient(UNKNOWN);
        }

        @Test
        @DisplayName("TC12D-10: null requester is denied with AccessDeniedException")
        void nullRequesterIsDenied() {
            // Act & Assert
            assertThrows(AccessDeniedException.class, () -> dischargeService.dischargePatient(null, "P-0001"));
            assertAll(
                    () -> assertEquals(1, audit.entries().size()),
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(repository.findById("P-0001").isActive()));
        }

        @Test
        @DisplayName("TC12D-11: permission check runs before null patientId validation")
        void permissionComesBeforeNullPatientId() {
            // Act & Assert
            assertDeniedBeforeValidation(null);
            assertEquals(3, repository.search("").size());
        }

        @Test
        @DisplayName("TC12D-12: permission check runs before empty patientId validation")
        void permissionComesBeforeEmptyPatientId() {
            // Act & Assert
            assertDeniedBeforeValidation("");
            assertEquals(3, repository.search("").size());
        }

        @Test
        @DisplayName("TC12D-13: permission check runs before unknown patientId check")
        void permissionComesBeforeUnknownPatientId() {
            // Act & Assert
            assertDeniedBeforeValidation("P-9999");
            assertEquals(3, repository.search("").size());
        }

        @Test
        @DisplayName("TC12D-14: permission check runs before already-discharged check")
        void permissionComesBeforeAlreadyDischargedCheck() {
            // Arrange
            repository.save(inactiveCopyOf(repository.findById("P-0001")));

            // Act & Assert
            assertDeniedBeforeValidation("P-0001");
            assertFalse(repository.findById("P-0001").isActive());
        }

        @Test
        @DisplayName("TC12D-15: a denied attempt does not block a subsequent authorized discharge")
        void denialDoesNotBlockSubsequentAuthorizedDischarge() throws Exception {
            // Act
            assertThrows(AccessDeniedException.class, () -> dischargeService.dischargePatient(ADMIN, "P-0001"));
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertFalse(result.getPatient().isActive()),
                    () -> assertFalse(repository.findById("P-0001").isActive()),
                    () -> assertEquals(2, audit.entries().size()),
                    () -> assertEquals(ADMIN, audit.entries().get(0).author()),
                    () -> assertEquals(new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001"),
                            audit.entries().get(1)));
        }

        @Test
        @DisplayName("TC12D-16: null patientId is rejected with required message")
        void nullPatientIdIsRejected() {
            // Act & Assert
            assertBlankPatientIdRejected(null);
        }

        @Test
        @DisplayName("TC12D-17: empty patientId is rejected with required message")
        void emptyPatientIdIsRejected() {
            // Act & Assert
            assertBlankPatientIdRejected("");
        }

        @Test
        @DisplayName("TC12D-18: spaces-only patientId is rejected with required message")
        void spacesOnlyPatientIdIsRejected() {
            // Act & Assert
            assertBlankPatientIdRejected("   ");
        }

        @Test
        @DisplayName("TC12D-19: tab-only patientId is rejected with required message")
        void tabOnlyPatientIdIsRejected() {
            // Act & Assert
            assertBlankPatientIdRejected("\t");
        }

        @Test
        @DisplayName("TC12D-20: unknown patientId is rejected")
        void unknownPatientIdIsRejected() {
            // Act & Assert
            assertErrors(List.of("There is no patient with the id P-9999"),
                    () -> dischargeService.dischargePatient(ADMISSIONS, "P-9999"));
            assertAll(
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()),
                    () -> assertTrue(repository.findById("P-0001").isActive()));
        }

        @Test
        @DisplayName("TC12D-21: lowercase patientId is rejected as unknown")
        void lowercasePatientIdIsRejectedAsUnknown() {
            // Act & Assert
            assertErrors(List.of("There is no patient with the id p-0001"),
                    () -> dischargeService.dischargePatient(ADMISSIONS, "p-0001"));
            assertAll(
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()),
                    () -> assertTrue(repository.findById("P-0001").isActive()));
        }

        @Test
        @DisplayName("TC12D-22: already inactive patient is rejected")
        void alreadyInactivePatientIsRejected() {
            // Arrange
            repository.save(inactiveCopyOf(repository.findById("P-0001")));

            // Act & Assert
            assertErrors(List.of("The patient P-0001 is already discharged"),
                    () -> dischargeService.dischargePatient(ADMISSIONS, "P-0001"));
            assertAll(
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()),
                    () -> assertFalse(repository.findById("P-0001").isActive()));
        }

        @Test
        @DisplayName("TC12D-23: discharging the same patient twice in a row rejects the second call")
        void secondDischargeOfSamePatientIsRejected() throws Exception {
            // Arrange
            dischargeService.dischargePatient(ADMISSIONS, "P-0001");
            audit.clear();
            appointments.clearCalls();
            orders.clearCalls();

            // Act & Assert
            assertErrors(List.of("The patient P-0001 is already discharged"),
                    () -> dischargeService.dischargePatient(ADMISSIONS, "P-0001"));
            assertAll(
                    () -> assertTrue(appointments.cancelCalls().isEmpty()),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()),
                    () -> assertFalse(repository.findById("P-0001").isActive()));
        }

        @Test
        @DisplayName("TC12D-24: full discharge returns all cancelled ids, deactivates and audits all four events")
        void fullDischargeCallsC5ThenC4DeactivatesAndAuditsAllEvents() throws Exception {
            // Arrange
            appointments.returnCancellation(new PatientCancellation("P-0001",
                    List.of(appointment("APT-0001"), appointment("APT-0002")),
                    List.of(waitlistEntry("WL-0001"), waitlistEntry("WL-0002"))));
            orders.returnNeeds(List.of(need("NEED-0001"), need("NEED-0002")));

            // Act
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertEquals("P-0001", result.getPatient().getPatientId()),
                    () -> assertFalse(result.getPatient().isActive()),
                    () -> assertEquals(List.of("APT-0001", "APT-0002"), result.getCancelledAppointmentIds()),
                    () -> assertEquals(List.of("WL-0001", "WL-0002"), result.getRemovedWaitlistEntryIds()),
                    () -> assertEquals(List.of("NEED-0001", "NEED-0002"), result.getCancelledNeedIds()),
                    () -> assertFalse(repository.findById("P-0001").isActive()),
                    () -> assertTrue(appointments.restoreCalls().isEmpty()));
            assertAuditMatchesSet(Set.of(
                    new AuditEntry(ADMISSIONS, APPOINTMENT_CANCELLED, "APPOINTMENTS:APT-0001,APT-0002"),
                    new AuditEntry(ADMISSIONS, WAITLIST_REMOVED, "WAITLIST:WL-0001,WL-0002"),
                    new AuditEntry(ADMISSIONS, SCHEDULING_NEED_CANCELLED, "NEEDS:NEED-0001,NEED-0002"),
                    new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001")));
        }

        @Test
        @DisplayName("TC12D-25: discharge runs strictly C5 cancel, then C4 cancel, then save inactive, then audit")
        void dischargeExecutesInStrictOrderC5ThenC4ThenDeactivateThenAudit() throws Exception {
            // Arrange
            List<String> sharedLog = new ArrayList<>();
            RecordingAuditRecorder localAudit = new RecordingAuditRecorder();
            IAuditRecorder trackedAudit = (author, action, resource) -> {
                localAudit.register(author, action, resource);
                sharedLog.add("audit:" + action);
            };
            InMemoryPatientRepository trackedRepo = new InMemoryPatientRepository() {
                @Override
                public void save(Patient patient) {
                    if ("P-0001".equals(patient.getPatientId()) && !patient.isActive()) {
                        sharedLog.add("repo.save:P-0001:active=false:auditEmpty=" + localAudit.entries().isEmpty());
                    }
                    super.save(patient);
                }
            };
            FakeAppointmentService trackedC5 = new FakeAppointmentService(sharedLog);
            trackedC5.returnCancellation(new PatientCancellation("P-0001", List.of(appointment("APT-0001")),
                    List.of(waitlistEntry("WL-0001"))));
            FakeClinicalOrderService trackedC4 = new FakeClinicalOrderService(sharedLog);
            trackedC4.returnNeeds(List.of(need("NEED-0001")));
            AtomicBoolean activeDuringC4 = new AtomicBoolean(false);
            AtomicBoolean auditEmptyDuringC4 = new AtomicBoolean(false);
            trackedC4.onCancel(() -> {
                activeDuringC4.set(trackedRepo.findById("P-0001").isActive());
                auditEmptyDuringC4.set(localAudit.entries().isEmpty());
            });
            PatientService trackedService = new PatientService(trackedRepo, new FakeRoleManagementService(),
                    trackedAudit, trackedC5, trackedC4);
            trackedService.loadSeedData();
            sharedLog.clear();
            localAudit.clear();

            // Act
            trackedService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertTrue(activeDuringC4.get(), "patient must still be active when C4 is called"),
                    () -> assertTrue(auditEmptyDuringC4.get(), "audit must still be empty when C4 is called"),
                    () -> assertFalse(trackedRepo.findById("P-0001").isActive()),
                    () -> assertEquals(7, sharedLog.size()),
                    () -> assertEquals("C5.cancelAppointmentsOfPatient(lmartin,P-0001)", sharedLog.get(0)),
                    () -> assertEquals("C4.cancelPendingNeedsOfPatient(lmartin,P-0001)", sharedLog.get(1)),
                    () -> assertEquals("repo.save:P-0001:active=false:auditEmpty=true", sharedLog.get(2)),
                    () -> assertTrue(sharedLog.subList(3, 7).stream().allMatch(entry -> entry.startsWith("audit:"))),
                    () -> assertEquals(4, localAudit.entries().size()));
        }

        @Test
        @DisplayName("TC12D-26: single item in each cancellation list is formatted without commas in audit")
        void singleItemIdsAreFormattedWithoutCommasInAudit() throws Exception {
            // Arrange
            appointments.returnCancellation(new PatientCancellation("P-0001", List.of(appointment("APT-0001")),
                    List.of(waitlistEntry("WL-0001"))));
            orders.returnNeeds(List.of(need("NEED-0001")));

            // Act
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertEquals(List.of("APT-0001"), result.getCancelledAppointmentIds()),
                    () -> assertEquals(List.of("WL-0001"), result.getRemovedWaitlistEntryIds()),
                    () -> assertEquals(List.of("NEED-0001"), result.getCancelledNeedIds()));
            assertAuditMatchesSet(Set.of(
                    new AuditEntry(ADMISSIONS, APPOINTMENT_CANCELLED, "APPOINTMENTS:APT-0001"),
                    new AuditEntry(ADMISSIONS, WAITLIST_REMOVED, "WAITLIST:WL-0001"),
                    new AuditEntry(ADMISSIONS, SCHEDULING_NEED_CANCELLED, "NEEDS:NEED-0001"),
                    new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001")));
        }

        @Test
        @DisplayName("TC12D-27: discharge with nothing to cancel calls C5 then C4 and audits only PATIENT_DISCHARGED")
        void dischargeWithNothingToCancelAuditsOnlyPatientDischarged() throws Exception {
            // Act
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertFalse(result.getPatient().isActive()),
                    () -> assertTrue(result.getCancelledAppointmentIds().isEmpty()),
                    () -> assertTrue(result.getRemovedWaitlistEntryIds().isEmpty()),
                    () -> assertTrue(result.getCancelledNeedIds().isEmpty()),
                    () -> assertEquals(List.of("C5.cancelAppointmentsOfPatient(lmartin,P-0001)",
                            "C4.cancelPendingNeedsOfPatient(lmartin,P-0001)"), timeline),
                    () -> assertEquals(List.of(new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001")),
                            audit.entries()));
        }

        @Test
        @DisplayName("TC12D-28: discharge without waitlist entries omits WAITLIST_REMOVED audit")
        void dischargeWithoutWaitlistEntriesOmitsWaitlistAudit() throws Exception {
            // Arrange
            appointments.returnCancellation(
                    new PatientCancellation("P-0001", List.of(appointment("APT-0001")), List.of()));
            orders.returnNeeds(List.of(need("NEED-0001")));

            // Act
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertEquals(List.of("APT-0001"), result.getCancelledAppointmentIds()),
                    () -> assertTrue(result.getRemovedWaitlistEntryIds().isEmpty()),
                    () -> assertEquals(List.of("NEED-0001"), result.getCancelledNeedIds()));
            assertAuditMatchesSet(Set.of(
                    new AuditEntry(ADMISSIONS, APPOINTMENT_CANCELLED, "APPOINTMENTS:APT-0001"),
                    new AuditEntry(ADMISSIONS, SCHEDULING_NEED_CANCELLED, "NEEDS:NEED-0001"),
                    new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001")));
        }

        @Test
        @DisplayName("TC12D-29: discharge with only waitlist entries audits WAITLIST_REMOVED and PATIENT_DISCHARGED")
        void dischargeWithOnlyWaitlistEntriesAuditsWaitlistAndDischarge() throws Exception {
            // Arrange
            appointments.returnCancellation(
                    new PatientCancellation("P-0001", List.of(), List.of(waitlistEntry("WL-0001"))));

            // Act
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertTrue(result.getCancelledAppointmentIds().isEmpty()),
                    () -> assertEquals(List.of("WL-0001"), result.getRemovedWaitlistEntryIds()),
                    () -> assertTrue(result.getCancelledNeedIds().isEmpty()));
            assertAuditMatchesSet(Set.of(
                    new AuditEntry(ADMISSIONS, WAITLIST_REMOVED, "WAITLIST:WL-0001"),
                    new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001")));
        }

        @Test
        @DisplayName("TC12D-30: discharge with only pending needs audits SCHEDULING_NEED_CANCELLED and PATIENT_DISCHARGED")
        void dischargeWithOnlyPendingNeedsAuditsNeedsAndDischarge() throws Exception {
            // Arrange
            orders.returnNeeds(List.of(need("NEED-0001")));

            // Act
            DischargeResult result = dischargeService.dischargePatient(ADMISSIONS, "P-0001");

            // Assert
            assertAll(
                    () -> assertTrue(result.getCancelledAppointmentIds().isEmpty()),
                    () -> assertTrue(result.getRemovedWaitlistEntryIds().isEmpty()),
                    () -> assertEquals(List.of("NEED-0001"), result.getCancelledNeedIds()));
            assertAuditMatchesSet(Set.of(
                    new AuditEntry(ADMISSIONS, SCHEDULING_NEED_CANCELLED, "NEEDS:NEED-0001"),
                    new AuditEntry(ADMISSIONS, PATIENT_DISCHARGED, "PATIENT:P-0001")));
        }

        @Test
        @DisplayName("TC12D-31: discharge preserves record fields, other patients, portal account and id counter")
        void dischargePreservesRecordFieldsOtherPatientsPortalAccountAndIdCounter() throws Exception {
            // Arrange
            Patient beforeP1 = repository.findById("P-0001");
            Patient beforeP2 = repository.findById("P-0002");
            Patient beforeP3 = repository.findById("P-0003");
            Patient expectedP1 = inactiveCopyOf(beforeP1);

            // Act
            dischargeService.dischargePatient(ADMISSIONS, "P-0001");
            Patient readP1 = dischargeService.getPatient(ADMISSIONS, "P-0001");
            List<Patient> all = dischargeService.searchPatients(ADMISSIONS, "");
            Patient registered = dischargeService.registerPatient(ADMISSIONS, ana());

            // Assert
            assertAllFieldsEqual(expectedP1, readP1);
            assertAllFieldsEqual(beforeP2, repository.findById("P-0002"));
            assertAllFieldsEqual(beforeP3, repository.findById("P-0003"));
            assertAll(
                    () -> assertEquals(List.of("P-0001", "P-0002", "P-0003"), idsOf(all)),
                    () -> assertEquals("P-0004", registered.getPatientId()));
        }

        @Test
        @DisplayName("TC12D-32: C5 ValidationException aborts discharge without calling C4 or restore")
        void c5ValidationFailureAbortsWithoutCallingC4OrRestore() {
            // Arrange
            appointments.failCancelWith(new ValidationException(List.of("C5 failure reason")));

            // Act & Assert
            assertErrors(List.of(CANCEL_ERROR_PREFIX + "C5 failure reason"),
                    () -> dischargeService.dischargePatient(ADMISSIONS, "P-0001"));
            assertAll(
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(appointments.restoreCalls().isEmpty()),
                    () -> assertTrue(repository.findById("P-0001").isActive()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC12D-33: C5 AccessDeniedException is wrapped into ValidationException without calling C4 or restore")
        void c5AccessDeniedFailureAbortsWithoutCallingC4OrRestore() {
            // Arrange
            appointments.failCancelWith(new AccessDeniedException(ADMISSIONS));

            // Act
            ValidationException exception = assertThrows(ValidationException.class,
                    () -> dischargeService.dischargePatient(ADMISSIONS, "P-0001"));

            // Assert
            assertAll(
                    () -> assertEquals(1, exception.getErrors().size()),
                    () -> assertTrue(exception.getErrors().get(0).startsWith(CANCEL_ERROR_PREFIX)),
                    () -> assertTrue(exception.getErrors().get(0).contains(ADMISSIONS)),
                    () -> assertTrue(orders.cancelCalls().isEmpty()),
                    () -> assertTrue(appointments.restoreCalls().isEmpty()),
                    () -> assertTrue(repository.findById("P-0001").isActive()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC12D-34: C4 ValidationException restores C5 cancellation and leaves patient active")
        void c4ValidationFailureRestoresC5CancellationAndLeavesPatientActive() {
            // Arrange
            PatientCancellation cancellation = new PatientCancellation("P-0001", List.of(appointment("APT-0001")),
                    List.of(waitlistEntry("WL-0001")));
            appointments.returnCancellation(cancellation);
            orders.failCancelWith(new ValidationException(List.of("C4 failure reason")));

            // Act & Assert
            assertErrors(List.of(CANCEL_ERROR_PREFIX + "C4 failure reason"),
                    () -> dischargeService.dischargePatient(ADMISSIONS, "P-0001"));
            assertAll(
                    () -> assertEquals(1, appointments.restoreCalls().size()),
                    () -> assertEquals(ADMISSIONS, appointments.restoreCalls().get(0).requester()),
                    () -> assertSame(cancellation, appointments.restoreCalls().get(0).cancellation()),
                    () -> assertTrue(repository.findById("P-0001").isActive()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC12D-35: C4 AccessDeniedException restores C5 cancellation and leaves patient active")
        void c4AccessDeniedFailureRestoresC5CancellationAndLeavesPatientActive() {
            // Arrange
            PatientCancellation cancellation = new PatientCancellation("P-0001", List.of(appointment("APT-0001")),
                    List.of(waitlistEntry("WL-0001")));
            appointments.returnCancellation(cancellation);
            orders.failCancelWith(new AccessDeniedException(ADMISSIONS));

            // Act
            ValidationException exception = assertThrows(ValidationException.class,
                    () -> dischargeService.dischargePatient(ADMISSIONS, "P-0001"));

            // Assert
            assertAll(
                    () -> assertEquals(1, exception.getErrors().size()),
                    () -> assertTrue(exception.getErrors().get(0).startsWith(CANCEL_ERROR_PREFIX)),
                    () -> assertTrue(exception.getErrors().get(0).contains(ADMISSIONS)),
                    () -> assertEquals(1, appointments.restoreCalls().size()),
                    () -> assertEquals(ADMISSIONS, appointments.restoreCalls().get(0).requester()),
                    () -> assertSame(cancellation, appointments.restoreCalls().get(0).cancellation()),
                    () -> assertTrue(repository.findById("P-0001").isActive()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }
    }
}
