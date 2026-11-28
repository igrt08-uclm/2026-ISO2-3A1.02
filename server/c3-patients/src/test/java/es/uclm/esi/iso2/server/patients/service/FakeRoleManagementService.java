package es.uclm.esi.iso2.server.patients.service;

import static java.util.Map.entry;

import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import java.util.List;
import java.util.Map;

/**
 * Test double of {@link IRoleManagementService} with the users of the test design: {@code lmartin} (active, Admissions
 * staff, with MANAGE_PATIENTS), {@code admin} (active, without MANAGE_PATIENTS), {@code mgarcia} (active physician,
 * no permission), {@code jfernandez} (active patient, no permission), {@code pnavarro} (inactive, with MANAGE_PATIENTS)
 * and no {@code nobody}. For the patch C3 1.0.1 (#175): {@code rlopez} (active, only ORDER_PROCEDURES), {@code cruiz}
 * (active, only MANAGE_APPOINTMENTS), {@code tgil} (inactive, only ORDER_PROCEDURES) and {@code evega} (inactive, only
 * MANAGE_APPOINTMENTS). C3 1.0.2 (#247) adds active and inactive users assigned only RECORD_EXECUTIONS or only
 * WRITE_REPORTS. Only the two reads that {@code hasPermission} uses are implemented.
 */
class FakeRoleManagementService implements IRoleManagementService {
    static final String EXECUTION_USER = "execution-user";
    static final String REPORT_USER = "report-user";
    static final String INACTIVE_EXECUTION_USER = "inactive-execution-user";
    static final String INACTIVE_REPORT_USER = "inactive-report-user";

    private static final Permission MANAGE_ROLES = new Permission("MANAGE_ROLES", "Manage roles");
    private static final Permission CONFIGURE_SYSTEM = new Permission("CONFIGURE_SYSTEM", "Configure the system");
    private static final Permission CONFIGURE_INTEGRATIONS =
            new Permission("CONFIGURE_INTEGRATIONS", "Configure the integrations");
    private static final Permission MANAGE_PATIENTS =
            new Permission("MANAGE_PATIENTS", "Search, register and modify patients");
    private static final Permission ORDER_PROCEDURES =
            new Permission("ORDER_PROCEDURES", "Order diagnostic and periodic follow-up procedures");
    private static final Permission MANAGE_APPOINTMENTS =
            new Permission("MANAGE_APPOINTMENTS", "Manage appointments, waitlists and daily schedules");
    private static final Permission RECORD_EXECUTIONS = new Permission("RECORD_EXECUTIONS", "Record executions");
    private static final Permission WRITE_REPORTS = new Permission("WRITE_REPORTS", "Write reports");

    private static final List<UserAccount> USERS = List.of(
            new UserAccount("admin", "Laura Sánchez Ruiz", "laura.sanchez@sescam.test", true, List.of()),
            new UserAccount("mgarcia", "Miguel García López", "miguel.garcia@sescam.test", true, List.of()),
            new UserAccount("lmartin", "Lucía Martín Pérez", "lucia.martin@sescam.test", true, List.of()),
            new UserAccount("jfernandez", "Juan Fernández Gómez", "juan.fernandez@sescam.test", true, List.of()),
            new UserAccount("pnavarro", "Pedro Navarro Díaz", "pedro.navarro@sescam.test", false, List.of()),
            new UserAccount("rlopez", "Rosa López Vidal", "rosa.lopez@sescam.test", true, List.of()),
            new UserAccount("cruiz", "Carmen Ruiz Moreno", "carmen.ruiz@sescam.test", true, List.of()),
            new UserAccount("tgil", "Tomás Gil Romero", "tomas.gil@sescam.test", false, List.of()),
            new UserAccount("evega", "Elena Vega Ortiz", "elena.vega@sescam.test", false, List.of()),
            new UserAccount(EXECUTION_USER, "Execution User", "execution@example.test", true, List.of()),
            new UserAccount(REPORT_USER, "Report User", "report@example.test", true, List.of()),
            new UserAccount(INACTIVE_EXECUTION_USER, "Inactive Execution User", "inactive-execution@example.test",
                    false, List.of()),
            new UserAccount(INACTIVE_REPORT_USER, "Inactive Report User", "inactive-report@example.test",
                    false, List.of()));

    private static final Map<String, List<Permission>> PERMISSIONS = Map.ofEntries(
            entry("admin", List.of(MANAGE_ROLES, CONFIGURE_SYSTEM, CONFIGURE_INTEGRATIONS)),
            entry("mgarcia", List.of()),
            entry("lmartin", List.of(MANAGE_PATIENTS)),
            entry("jfernandez", List.of()),
            entry("pnavarro", List.of(MANAGE_PATIENTS)),
            entry("rlopez", List.of(ORDER_PROCEDURES)),
            entry("cruiz", List.of(MANAGE_APPOINTMENTS)),
            entry("tgil", List.of(ORDER_PROCEDURES)),
            entry("evega", List.of(MANAGE_APPOINTMENTS)),
            entry(EXECUTION_USER, List.of(RECORD_EXECUTIONS)),
            entry(REPORT_USER, List.of(WRITE_REPORTS)),
            entry(INACTIVE_EXECUTION_USER, List.of(RECORD_EXECUTIONS)),
            entry(INACTIVE_REPORT_USER, List.of(WRITE_REPORTS)));

    @Override
    public List<UserAccount> getUsers() {
        return USERS;
    }

    @Override
    public List<Permission> getPermissions(String username) {
        return PERMISSIONS.getOrDefault(username, List.of());
    }

    @Override
    public List<Role> getRoles(String username) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public List<Permission> getAvailablePermissions() {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public List<Role> getAvailableRoles() {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public void assignRole(String requester, Role role, UserAccount user) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public void revokeRole(String requester, Role role, UserAccount user) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public void assignPermission(String requester, Role role, Permission permission) {
        throw new UnsupportedOperationException("Not used by C3");
    }

    @Override
    public void revokePermission(String requester, Role role, Permission permission) {
        throw new UnsupportedOperationException("Not used by C3");
    }
}
