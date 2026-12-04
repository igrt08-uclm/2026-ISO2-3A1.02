package es.uclm.esi.iso2.server.access.persistence;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.Role;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of the permissions and roles added by the patch 1.2.6 of C1 (#346), cases from its test design. */
@DisplayName("C1 patch 1.2.6: statistics and reports permissions and roles")
class C1PatchOneTwoSixPermissionsTest {

    private final InMemoryPermissionRepository permissionRepository = new InMemoryPermissionRepository();
    private final InMemoryRoleRepository roleRepository = new InMemoryRoleRepository();

    @Test
    @DisplayName("TC-C1P6-01: CONSULT_OWN_METRICS is found with its description")
    void tcC1P601FindsConsultOwnMetricsPermission() {
        // Act
        Permission permission = permissionRepository.findByCode("CONSULT_OWN_METRICS");

        // Assert
        assertAll(
                () -> assertNotNull(permission),
                () -> assertSame(InMemoryPermissionRepository.CONSULT_OWN_METRICS, permission),
                () -> assertEquals("Consult operational metrics about own orders", permission.getDescription()));
    }

    @Test
    @DisplayName("TC-C1P6-02: GENERATE_REPORTS is found with its description")
    void tcC1P602FindsGenerateReportsPermission() {
        // Act
        Permission permission = permissionRepository.findByCode("GENERATE_REPORTS");

        // Assert
        assertAll(
                () -> assertNotNull(permission),
                () -> assertSame(InMemoryPermissionRepository.GENERATE_REPORTS, permission),
                () -> assertEquals("Generate operational reports on schedule occupancy rates",
                        permission.getDescription()));
    }

    @Test
    @DisplayName("TC-C1P6-03: GENERATE_STATISTICS is found with its description")
    void tcC1P603FindsGenerateStatisticsPermission() {
        // Act
        Permission permission = permissionRepository.findByCode("GENERATE_STATISTICS");

        // Assert
        assertAll(
                () -> assertNotNull(permission),
                () -> assertSame(InMemoryPermissionRepository.GENERATE_STATISTICS, permission),
                () -> assertEquals("Generate global statistics and usage reports", permission.getDescription()));
    }

    @Test
    @DisplayName("TC-C1P6-04: there are 13 permissions and the three new ones are appended at the end")
    void tcC1P604ThirteenPermissionsWithNewOnesAppended() {
        // Act
        List<Permission> permissions = permissionRepository.findAll();

        // Assert
        assertAll(
                () -> assertEquals(13, permissions.size()),
                () -> assertEquals("WRITE_REPORTS", permissions.get(9).getCode()),
                () -> assertEquals("CONSULT_OWN_METRICS", permissions.get(10).getCode()),
                () -> assertEquals("GENERATE_REPORTS", permissions.get(11).getCode()),
                () -> assertEquals("GENERATE_STATISTICS", permissions.get(12).getCode()));
    }

    @Test
    @DisplayName("TC-C1P6-05: the Physician gets CONSULT_OWN_METRICS as its last permission")
    void tcC1P605PhysicianGetsConsultOwnMetricsLast() {
        // Act
        List<String> codes = codesOf(roleRepository.findById("PHYSICIAN"));

        // Assert
        assertEquals(List.of("ORDER_PROCEDURES", "RECORD_EXECUTIONS", "WRITE_REPORTS", "CONSULT_OWN_METRICS"), codes);
    }

    @Test
    @DisplayName("TC-C1P6-06: the Admissions staff gets GENERATE_REPORTS as its last permission")
    void tcC1P606AdmissionsStaffGetsGenerateReportsLast() {
        // Act
        List<String> codes = codesOf(roleRepository.findById("ADMISSIONS_STAFF"));

        // Assert
        assertEquals(List.of("MANAGE_PATIENTS", "MANAGE_APPOINTMENTS", "GENERATE_REPORTS"), codes);
    }

    @Test
    @DisplayName("TC-C1P6-07: the System administrator gets GENERATE_STATISTICS after CONSULT_AUDIT")
    void tcC1P607AdministratorGetsGenerateStatisticsLast() {
        // Act
        List<String> codes = codesOf(roleRepository.findById("SYSTEM_ADMINISTRATOR"));

        // Assert
        assertEquals(List.of("MANAGE_ROLES", "CONFIGURE_SYSTEM", "CONFIGURE_INTEGRATIONS", "CONSULT_AUDIT",
                "GENERATE_STATISTICS"), codes);
    }

    @Test
    @DisplayName("TC-C1P6-08: the Patient gets no new permission and each new one belongs to one role only")
    void tcC1P608NewPermissionsBelongToOneRoleOnly() {
        // Act
        List<String> patient = codesOf(roleRepository.findById("PATIENT"));

        // Assert
        assertAll(
                () -> assertEquals(List.of("USE_PATIENT_PORTAL"), patient),
                () -> assertEquals(List.of("PHYSICIAN"), rolesWith("CONSULT_OWN_METRICS")),
                () -> assertEquals(List.of("ADMISSIONS_STAFF"), rolesWith("GENERATE_REPORTS")),
                () -> assertEquals(List.of("SYSTEM_ADMINISTRATOR"), rolesWith("GENERATE_STATISTICS")));
    }

    /** The permission codes of a role, in order. */
    private static List<String> codesOf(Role role) {
        assertNotNull(role);
        return role.getPermissions().stream().map(Permission::getCode).toList();
    }

    /** The ids of the roles that hold a permission. */
    private List<String> rolesWith(String permissionCode) {
        return roleRepository.findAll().stream()
                .filter(role -> codesOf(role).contains(permissionCode))
                .map(Role::getId)
                .toList();
    }
}
