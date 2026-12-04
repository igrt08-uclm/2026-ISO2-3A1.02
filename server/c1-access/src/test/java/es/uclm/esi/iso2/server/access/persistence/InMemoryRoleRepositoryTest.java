package es.uclm.esi.iso2.server.access.persistence;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.Role;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests of {@link InMemoryRoleRepository}: the four preloaded roles and the {@code save} method. */
@DisplayName("InMemoryRoleRepository")
class InMemoryRoleRepositoryTest {
    private InMemoryRoleRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryRoleRepository();
    }

    @Test
    @DisplayName("findAll returns the four roles of the system")
    void findAllReturnsTheFourRoles() {
        // Act
        List<String> ids = repository.findAll().stream().map(Role::getId).toList();

        // Assert
        assertEquals(List.of("SYSTEM_ADMINISTRATOR", "PHYSICIAN", "ADMISSIONS_STAFF", "PATIENT"), ids);
    }

    @ParameterizedTest(name = "{0} has the permissions [{1}]")
    @CsvSource({
        "SYSTEM_ADMINISTRATOR, MANAGE_ROLES;CONFIGURE_SYSTEM;CONFIGURE_INTEGRATIONS;CONSULT_AUDIT;GENERATE_STATISTICS",
        "PHYSICIAN,            ORDER_PROCEDURES;RECORD_EXECUTIONS;WRITE_REPORTS;CONSULT_OWN_METRICS",
        "ADMISSIONS_STAFF,     MANAGE_PATIENTS;MANAGE_APPOINTMENTS;GENERATE_REPORTS",
        "PATIENT,              USE_PATIENT_PORTAL"
    })
    @DisplayName("TC18S-03: each role has its permissions")
    void eachRoleHasItsPermissions(String id, String expectedPermissions) {
        // Act
        Role role = repository.findById(id);

        // Assert
        assertNotNull(role);
        List<String> codes = role.getPermissions().stream().map(Permission::getCode).toList();
        assertEquals(expectedPermissions.isEmpty() ? List.of() : List.of(expectedPermissions.split(";")), codes);
    }

    @Test
    @DisplayName("TC19S-10: only the System administrator has CONSULT_AUDIT, just before GENERATE_STATISTICS")
    void tc19s10OnlyTheAdministratorHasConsultAuditBeforeGenerateStatistics() {
        // Act
        List<String> rolesWithConsultAudit = repository.findAll().stream()
                .filter(role -> role.getPermissions().stream().anyMatch(p -> p.getCode().equals("CONSULT_AUDIT")))
                .map(Role::getId).toList();

        // Assert
        List<Permission> administrator = repository.findById("SYSTEM_ADMINISTRATOR").getPermissions();
        assertAll(
                () -> assertEquals(List.of("SYSTEM_ADMINISTRATOR"), rolesWithConsultAudit),
                () -> assertEquals("GENERATE_STATISTICS", administrator.get(administrator.size() - 1).getCode()),
                () -> assertEquals("CONSULT_AUDIT", administrator.get(administrator.size() - 2).getCode()));
    }

    @Test
    @DisplayName("TC18S-04: ORDER_PROCEDURES only for the Physician, MANAGE_APPOINTMENTS only for Admissions")
    void tc18s04EachNewPermissionBelongsToOneRole() {
        // Act
        List<String> withOrderProcedures = rolesWith("ORDER_PROCEDURES");
        List<String> withManageAppointments = rolesWith("MANAGE_APPOINTMENTS");

        // Assert
        assertAll(
                () -> assertEquals(List.of("PHYSICIAN"), withOrderProcedures),
                () -> assertEquals(List.of("ADMISSIONS_STAFF"), withManageAppointments));
    }

    private List<String> rolesWith(String code) {
        return repository.findAll().stream()
                .filter(role -> role.getPermissions().stream().anyMatch(p -> p.getCode().equals(code)))
                .map(Role::getId).toList();
    }

    // "physician" shows that the lookup is case sensitive.
    @ParameterizedTest(name = "\"{0}\" is not found")
    @NullAndEmptySource
    @ValueSource(strings = {"GHOST", "physician"})
    @DisplayName("findById returns null for an unknown, null or empty id")
    void findByIdReturnsNullForUnknownId(String id) {
        // Act
        Role role = repository.findById(id);

        // Assert
        assertNull(role);
    }

    @Test
    @DisplayName("Saving a role with an existing id replaces it")
    void saveExistingIdReplacesTheRole() {
        // Arrange
        Role physician = new Role("PHYSICIAN", "Physician", "Test physician role",
                List.of(InMemoryPermissionRepository.MANAGE_ROLES));

        // Act
        repository.save(physician);

        // Assert
        assertAll(
                () -> assertSame(physician, repository.findById("PHYSICIAN")),
                () -> assertEquals(4, repository.findAll().size()));
    }

    @Test
    @DisplayName("Saving a role with a new id adds it and keeps the others")
    void saveNewIdAddsTheRole() {
        // Arrange
        Role technician = new Role("TECHNICIAN", "Technician", "Test technician role");

        // Act
        repository.save(technician);

        // Assert
        assertAll(
                () -> assertSame(technician, repository.findById("TECHNICIAN")),
                () -> assertEquals(5, repository.findAll().size()),
                () -> assertNotNull(repository.findById("SYSTEM_ADMINISTRATOR")));
    }

    @Test
    @DisplayName("The list returned by findAll cannot change the repository")
    void findAllListCannotChangeTheRepository() {
        // Arrange
        List<Role> roles = repository.findAll();

        // Act and Assert
        assertThrows(UnsupportedOperationException.class, roles::clear);
        assertEquals(4, repository.findAll().size());
    }
}
