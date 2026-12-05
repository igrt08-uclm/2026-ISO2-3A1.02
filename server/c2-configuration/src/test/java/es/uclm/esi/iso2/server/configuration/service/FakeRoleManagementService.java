package es.uclm.esi.iso2.server.configuration.service;

import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.access.domain.Permission;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import java.util.List;
import java.util.Map;

/**
 * Test double of {@link IRoleManagementService} with the users of the test design: {@code admin} (active, with
 * CONFIGURE_SYSTEM and CONFIGURE_INTEGRATIONS), {@code mgarcia} (active, no permission), {@code lmartin} (active, with
 * CONFIGURE_SYSTEM only), {@code pnavarro} (inactive, with CONFIGURE_SYSTEM and CONFIGURE_INTEGRATIONS), the users of
 * the patch C2 1.1.2 (#174) {@code druiz} (active, with ORDER_PROCEDURES only), {@code aortega} (active, with
 * MANAGE_APPOINTMENTS only), {@code rmoreno} (inactive, with ORDER_PROCEDURES) and {@code cvega} (inactive, with
 * MANAGE_APPOINTMENTS), and no {@code nobody}. Only the two reads that C2 uses are implemented; {@code hasPermission}
 * is the default method. The C2 1.1.3 patch adds one active and one inactive account per new read permission. The C2 1.1.6 patch adds
 * {@code metrics} and {@code metricsOff} (CONSULT_OWN_METRICS) and {@code reports} and {@code reportsOff}
 * (GENERATE_REPORTS).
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
    private static final Permission USE_PATIENT_PORTAL = new Permission("USE_PATIENT_PORTAL", "Use the patient portal");
    private static final Permission RECORD_EXECUTIONS = new Permission("RECORD_EXECUTIONS", "Record executions");
    private static final Permission WRITE_REPORTS = new Permission("WRITE_REPORTS", "Write reports");
    private static final Permission CONSULT_OWN_METRICS = new Permission("CONSULT_OWN_METRICS", "Consult own metrics");
    private static final Permission GENERATE_REPORTS = new Permission("GENERATE_REPORTS", "Generate reports");
    private static final Role PATIENT_ROLE = new Role("PATIENT", "Patient", "Patient role");

    private static final List<UserAccount> USERS = List.of(
            new UserAccount("admin", "Laura Sánchez Ruiz", "laura.sanchez@sescam.test", true, List.of()),
            new UserAccount("lmartin", "Lucía Martín Gómez", "lucia.martin@sescam.test", true, List.of()),
            new UserAccount("mgarcia", "Miguel García López", "miguel.garcia@sescam.test", true, List.of()),
            new UserAccount("pnavarro", "Pedro Navarro Díaz", "pedro.navarro@sescam.test", false, List.of()),
            new UserAccount("druiz", "Daniel Ruiz Torres", "daniel.ruiz@sescam.test", true, List.of()),
            new UserAccount("aortega", "Ana Ortega Vidal", "ana.ortega@sescam.test", true, List.of()),
            new UserAccount("rmoreno", "Raúl Moreno Gil", "raul.moreno@sescam.test", false, List.of()),
            new UserAccount("cvega", "Carmen Vega Ramos", "carmen.vega@sescam.test", false, List.of()),
            new UserAccount("portal", "Portal User", "portal@sescam.test", true, List.of()),
            new UserAccount("portalOff", "Inactive Portal User", "portal.off@sescam.test", false, List.of()),
            new UserAccount("patient", "Patient User", "patient@sescam.test", true, List.of()),
            new UserAccount("patientNoPortal", "Patient Without Portal", "patient.noportal@sescam.test", true,
                    List.of()),
            new UserAccount("patientOff", "Inactive Patient User", "patient.off@sescam.test", false, List.of()),
            new UserAccount("executor", "Execution User", "executor@sescam.test", true, List.of()),
            new UserAccount("executorOff", "Inactive Execution User", "executor.off@sescam.test", false, List.of()),
            new UserAccount("writer", "Report Writer", "writer@sescam.test", true, List.of()),
            new UserAccount("writerOff", "Inactive Report Writer", "writer.off@sescam.test", false, List.of()),
            new UserAccount("metrics", "Metrics User", "metrics@sescam.test", true, List.of()),
            new UserAccount("metricsOff", "Inactive Metrics User", "metrics.off@sescam.test", false, List.of()),
            new UserAccount("reports", "Reports User", "reports@sescam.test", true, List.of()),
            new UserAccount("reportsOff", "Inactive Reports User", "reports.off@sescam.test", false, List.of()));

    private static final Map<String, List<Permission>> PERMISSIONS = Map.ofEntries(
            Map.entry("admin", List.of(MANAGE_ROLES, CONFIGURE_SYSTEM, CONFIGURE_INTEGRATIONS)),
            Map.entry("lmartin", List.of(CONFIGURE_SYSTEM)),
            Map.entry("mgarcia", List.of()),
            Map.entry("pnavarro", List.of(CONFIGURE_SYSTEM, CONFIGURE_INTEGRATIONS)),
            Map.entry("druiz", List.of(ORDER_PROCEDURES)),
            Map.entry("aortega", List.of(MANAGE_APPOINTMENTS)),
            Map.entry("rmoreno", List.of(ORDER_PROCEDURES)),
            Map.entry("cvega", List.of(MANAGE_APPOINTMENTS)),
            Map.entry("portal", List.of(USE_PATIENT_PORTAL)),
            Map.entry("portalOff", List.of(USE_PATIENT_PORTAL)),
            Map.entry("patient", List.of(USE_PATIENT_PORTAL)),
            Map.entry("patientNoPortal", List.of()),
            Map.entry("patientOff", List.of(USE_PATIENT_PORTAL)),
            Map.entry("executor", List.of(RECORD_EXECUTIONS)),
            Map.entry("executorOff", List.of(RECORD_EXECUTIONS)),
            Map.entry("writer", List.of(WRITE_REPORTS)),
            Map.entry("writerOff", List.of(WRITE_REPORTS)),
            Map.entry("metrics", List.of(CONSULT_OWN_METRICS)),
            Map.entry("metricsOff", List.of(CONSULT_OWN_METRICS)),
            Map.entry("reports", List.of(GENERATE_REPORTS)),
            Map.entry("reportsOff", List.of(GENERATE_REPORTS)));

    private static final Map<String, List<Role>> ROLES = Map.ofEntries(
            Map.entry("patient", List.of(PATIENT_ROLE)),
            Map.entry("patientNoPortal", List.of(PATIENT_ROLE)),
            Map.entry("patientOff", List.of(PATIENT_ROLE)));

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
        return username == null ? List.of() : ROLES.getOrDefault(username, List.of());
    }

    @Override
    public List<Permission> getAvailablePermissions() {
        throw new UnsupportedOperationException("Not used by C2");
    }

    @Override
    public List<Role> getAvailableRoles() {
        throw new UnsupportedOperationException("Not used by C2");
    }

    @Override
    public void assignRole(String requester, Role role, UserAccount user) {
        throw new UnsupportedOperationException("Not used by C2");
    }

    @Override
    public void revokeRole(String requester, Role role, UserAccount user) {
        throw new UnsupportedOperationException("Not used by C2");
    }

    @Override
    public void assignPermission(String requester, Role role, Permission permission) {
        throw new UnsupportedOperationException("Not used by C2");
    }

    @Override
    public void revokePermission(String requester, Role role, Permission permission) {
        throw new UnsupportedOperationException("Not used by C2");
    }
}
