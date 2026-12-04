package es.uclm.esi.iso2.server.access.persistence;

import es.uclm.esi.iso2.common.access.domain.Permission;
import java.util.List;

/**
 * Keeps the permissions in memory: each use case adds its own (MANAGE_ROLES of UC18, CONFIGURE_SYSTEM of UC17,
 * CONFIGURE_INTEGRATIONS of UC20, MANAGE_PATIENTS of UC12, CONSULT_AUDIT of UC19, ORDER_PROCEDURES of UC06 and
 * UC07, MANAGE_APPOINTMENTS of UC13, UC15 and UC14, USE_PATIENT_PORTAL of UC01 and UC04, RECORD_EXECUTIONS of UC10
 * and WRITE_REPORTS of UC09).
 */
public class InMemoryPermissionRepository implements IPermissionRepository {
    /** Permission of UC18 to assign roles to users and permissions to roles. */
    public static final Permission MANAGE_ROLES =
            new Permission("MANAGE_ROLES", "Assign roles to users and permissions to roles");

    /** Permission of UC17 to configure the examination catalogue and the other parameters of the system. */
    public static final Permission CONFIGURE_SYSTEM =
            new Permission("CONFIGURE_SYSTEM", "Configure the examination catalogue and the system parameters");

    /** Permission of UC20 to configure the integrations with the other hospital systems. */
    public static final Permission CONFIGURE_INTEGRATIONS = new Permission("CONFIGURE_INTEGRATIONS",
            "Configure the integrations with the other hospital systems");

    /** Permission of UC12 to search, register and modify patients. */
    public static final Permission MANAGE_PATIENTS =
            new Permission("MANAGE_PATIENTS", "Search, register and modify patients");

    /** Permission of UC19 to consult the audit log of the system activity. */
    public static final Permission CONSULT_AUDIT =
            new Permission("CONSULT_AUDIT", "Consult the audit log of the system activity");

    /** Permission of UC06 and UC07 to order diagnostic and periodic follow-up procedures. */
    public static final Permission ORDER_PROCEDURES =
            new Permission("ORDER_PROCEDURES", "Order diagnostic and periodic follow-up procedures");

    /** Permission of UC13, UC15 and UC14 to manage appointments, waitlists and daily schedules. */
    public static final Permission MANAGE_APPOINTMENTS =
            new Permission("MANAGE_APPOINTMENTS", "Manage appointments, waitlists and daily schedules");

    /** Permission of UC01 and UC04 to use the patient portal on the records of the linked patient. */
    public static final Permission USE_PATIENT_PORTAL = new Permission("USE_PATIENT_PORTAL",
            "Use the patient portal: own appointments, incident reports and surveys");

    /** Permission of UC10 to record procedure executions and document incidents. */
    public static final Permission RECORD_EXECUTIONS =
            new Permission("RECORD_EXECUTIONS", "Record procedure executions and document incidents");

    /** Permission of UC09 to write, edit and review diagnostic reports. */
    public static final Permission WRITE_REPORTS =
            new Permission("WRITE_REPORTS", "Write, edit and review diagnostic reports");

    /** Permission of UC11 to consult the operational metrics of the own orders. */
    public static final Permission CONSULT_OWN_METRICS =
            new Permission("CONSULT_OWN_METRICS", "Consult the operational metrics of the own orders");

    /** Permission of UC16 to generate operational reports on the occupancy of the schedules. */
    public static final Permission GENERATE_REPORTS = new Permission("GENERATE_REPORTS",
            "Generate operational reports on the occupancy of the schedules");

    /** Permission of UC21 to generate global statistics and usage reports of the system. */
    public static final Permission GENERATE_STATISTICS = new Permission("GENERATE_STATISTICS",
            "Generate global statistics and usage reports of the system");

    private final List<Permission> permissions = List.of(MANAGE_ROLES, CONFIGURE_SYSTEM, CONFIGURE_INTEGRATIONS,
            MANAGE_PATIENTS, CONSULT_AUDIT, ORDER_PROCEDURES, MANAGE_APPOINTMENTS, USE_PATIENT_PORTAL, RECORD_EXECUTIONS,
            WRITE_REPORTS, CONSULT_OWN_METRICS, GENERATE_REPORTS, GENERATE_STATISTICS);

    @Override
    public Permission findByCode(String code) {
        for (Permission permission : permissions) {
            if (permission.getCode().equals(code)) {
                return permission;
            }
        }
        return null;
    }

    @Override
    public List<Permission> findAll() {
        return permissions;
    }
}
