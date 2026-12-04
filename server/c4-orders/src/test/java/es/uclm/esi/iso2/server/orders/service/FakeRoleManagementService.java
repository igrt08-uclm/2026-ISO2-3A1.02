package es.uclm.esi.iso2.server.orders.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import java.util.List;
import java.util.Map;

/**
 * Test double of {@link IRoleManagementService} with the users of the test design of UC06: {@code mgarcia} (active
 * physician, with ORDER_PROCEDURES), {@code lmartin} (active Admissions staff, with MANAGE_APPOINTMENTS),
 * {@code pnavarro} (inactive physician, with ORDER_PROCEDURES), {@code admin} (active, with the permissions of C2 and
 * C1 but not of C4) and {@code jfernandez} (active patient, no permission). The C4 1.1.1 test design adds
 * {@code portalActive} and {@code portalInactive}, both assigned only USE_PATIENT_PORTAL.
 * {@code nobody} does not exist. Only the two reads that {@code hasPermission} uses are implemented.
 */
class FakeRoleManagementService implements IRoleManagementService {
    private static final Permission MANAGE_ROLES = new Permission("MANAGE_ROLES", "Manage roles");
    private static final Permission CONFIGURE_SYSTEM = new Permission("CONFIGURE_SYSTEM", "Configure the system");
    private static final Permission CONFIGURE_INTEGRATIONS =
            new Permission("CONFIGURE_INTEGRATIONS", "Configure the integrations");
    private static final Permission ORDER_PROCEDURES =
            new Permission("ORDER_PROCEDURES", "Order diagnostic and periodic follow-up procedures");
    private static final Permission MANAGE_APPOINTMENTS =
            new Permission("MANAGE_APPOINTMENTS", "Manage appointments, waitlists and daily schedules");
    private static final Permission MANAGE_PATIENTS =
            new Permission("MANAGE_PATIENTS", "Manage patients and discharges");
    private static final Permission USE_PATIENT_PORTAL =
            new Permission("USE_PATIENT_PORTAL", "Use the patient portal");
    private static final Permission CONSULT_OWN_METRICS =
            new Permission("CONSULT_OWN_METRICS", "Consult own metrics");
    private static final Permission GENERATE_REPORTS =
            new Permission("GENERATE_REPORTS", "Generate operational reports");
    private static final Permission GENERATE_STATISTICS =
            new Permission("GENERATE_STATISTICS", "Generate global statistics");

    private static final List<UserAccount> USERS = List.of(
            new UserAccount("admin", "Laura Sánchez Ruiz", "laura.sanchez@sescam.test", true, List.of()),
            new UserAccount("mgarcia", "Miguel García López", "miguel.garcia@sescam.test", true, List.of()),
            new UserAccount("lmartin", "Lucía Martín Pérez", "lucia.martin@sescam.test", true, List.of()),
            new UserAccount("jfernandez", "Juan Fernández Gómez", "juan.fernandez@sescam.test", true, List.of()),
            new UserAccount("pnavarro", "Pedro Navarro Díaz", "pedro.navarro@sescam.test", false, List.of()),
            new UserAccount("portalActive", "Active Portal User", "portal.active@sescam.test", true, List.of()),
            new UserAccount("portalInactive", "Inactive Portal User", "portal.inactive@sescam.test", false, List.of()),
            new UserAccount("admissionsActive", "Active Admissions User", "admissions.active@sescam.test", true,
                    List.of()),
            new UserAccount("admissionsInactive", "Inactive Admissions User", "admissions.inactive@sescam.test", false,
                    List.of()),
            new UserAccount("metrics", "Active Metrics User", "metrics.active@sescam.test", true, List.of()),
            new UserAccount("metricsInactive", "Inactive Metrics User", "metrics.inactive@sescam.test", false,
                    List.of()),
            new UserAccount("reports", "Active Reports User", "reports.active@sescam.test", true, List.of()),
            new UserAccount("statistics", "Active Statistics User", "statistics.active@sescam.test", true,
                    List.of()));

    private static final Map<String, List<Permission>> PERMISSIONS = Map.ofEntries(
            Map.entry("admin", List.of(MANAGE_ROLES, CONFIGURE_SYSTEM, CONFIGURE_INTEGRATIONS)),
            Map.entry("mgarcia", List.of(ORDER_PROCEDURES)),
            Map.entry("lmartin", List.of(MANAGE_APPOINTMENTS)),
            Map.entry("jfernandez", List.of()),
            Map.entry("pnavarro", List.of(ORDER_PROCEDURES)),
            Map.entry("portalActive", List.of(USE_PATIENT_PORTAL)),
            Map.entry("portalInactive", List.of(USE_PATIENT_PORTAL)),
            Map.entry("admissionsActive", List.of(MANAGE_PATIENTS)),
            Map.entry("admissionsInactive", List.of(MANAGE_PATIENTS)),
            Map.entry("metrics", List.of(CONSULT_OWN_METRICS)),
            Map.entry("metricsInactive", List.of(CONSULT_OWN_METRICS)),
            Map.entry("reports", List.of(GENERATE_REPORTS)),
            Map.entry("statistics", List.of(GENERATE_STATISTICS)));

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
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public List<Permission> getAvailablePermissions() {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public List<Role> getAvailableRoles() {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public void assignRole(String requester, Role role, UserAccount user) throws AccessDeniedException {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public void revokeRole(String requester, Role role, UserAccount user) throws AccessDeniedException {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public void assignPermission(String requester, Role role, Permission permission) throws AccessDeniedException {
        throw new UnsupportedOperationException("Not used by C4");
    }

    @Override
    public void revokePermission(String requester, Role role, Permission permission) throws AccessDeniedException {
        throw new UnsupportedOperationException("Not used by C4");
    }
}
