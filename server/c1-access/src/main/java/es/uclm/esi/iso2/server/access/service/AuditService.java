package es.uclm.esi.iso2.server.access.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IAuditRecorder;
import es.uclm.esi.iso2.common.access.contracts.IAuditService;
import es.uclm.esi.iso2.common.access.contracts.IAuditStatisticsReadService;
import es.uclm.esi.iso2.common.access.domain.AuditActivitySummary;
import es.uclm.esi.iso2.common.access.domain.AuditLog;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.access.persistence.IAuditLogRepository;
import es.uclm.esi.iso2.server.access.persistence.IRoleRepository;
import es.uclm.esi.iso2.server.access.persistence.IUserAccountRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * Records and consults audit log entries (UC19). Only an active user with the permission
 * {@code CONSULT_AUDIT} in one of their roles can consult them; the permissions are read from the repository of
 * roles, so a change made with UC18 applies at once. It also gives the entries of a period, with the roles of their
 * authors and without their usernames, to the statistics of UC21; that read needs {@code GENERATE_STATISTICS}.
 */
public class AuditService implements IAuditService, IAuditRecorder, IAuditStatisticsReadService {
    private static final String AUDIT_CONSULTED = "AUDIT_CONSULTED";
    private static final String AUDIT_ACCESS_DENIED = "AUDIT_ACCESS_DENIED";
    private static final String AUDIT_RESOURCE = "audit";
    private static final String CONSULT_AUDIT = "CONSULT_AUDIT";
    private static final String GENERATE_STATISTICS = "GENERATE_STATISTICS";
    private static final String SYSTEM_AUTHOR = "system";

    private final IAuditLogRepository auditLogRepository;
    private final IUserAccountRepository userAccountRepository;
    private final IRoleRepository roleRepository;

    /**
     * Creates the audit service with the given repositories.
     *
     * @param auditLogRepository the repository for audit log entries
     * @param userAccountRepository the repository for user accounts
     * @param roleRepository the repository for roles, which holds the current permissions of each role
     */
    public AuditService(IAuditLogRepository auditLogRepository, IUserAccountRepository userAccountRepository,
            IRoleRepository roleRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userAccountRepository = userAccountRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public void register(String author, String action, String targetResource) {
        auditLogRepository.save(new AuditLog(nextId(), new Date(), author, action, targetResource));
    }

    @Override
    public List<AuditLog> getActivityLog(String requester, String filters) throws AccessDeniedException {
        if (!hasPermission(requester, CONSULT_AUDIT)) {
            register(requester, AUDIT_ACCESS_DENIED, AUDIT_RESOURCE);
            throw new AccessDeniedException(requester);
        }
        List<AuditLog> entries = auditLogRepository.find(filters);
        register(requester, AUDIT_CONSULTED, AUDIT_RESOURCE);
        return entries;
    }

    @Override
    public List<AuditActivitySummary> getAuditEntriesForStatistics(String requester, LocalDate fromDate,
            LocalDate toDate) throws AccessDeniedException, ValidationException {
        if (!hasPermission(requester, GENERATE_STATISTICS)) {
            register(requester, AUDIT_ACCESS_DENIED, GENERATE_STATISTICS);
            throw new AccessDeniedException(requester);
        }
        if (fromDate == null || toDate == null) {
            throw new ValidationException(List.of("The period is required"));
        }
        if (toDate.isBefore(fromDate)) {
            throw new ValidationException(List.of("The end of the period cannot be before its start"));
        }
        List<AuditActivitySummary> summaries = new ArrayList<>();
        for (AuditLog entry : auditLogRepository.find(null)) {
            var timestamp = entry.getTimestamp().toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
            LocalDate day = timestamp.toLocalDate();
            if (!day.isBefore(fromDate) && !day.isAfter(toDate)) {
                summaries.add(new AuditActivitySummary(timestamp, entry.getAction(), rolesOf(entry.getAuthor())));
            }
        }
        return summaries;
    }

    /** The ids of the roles of an author: SYSTEM for the system, and none if the author is not a known user. */
    private List<String> rolesOf(String author) {
        if (SYSTEM_AUTHOR.equals(author)) {
            return List.of("SYSTEM");
        }
        UserAccount user = userAccountRepository.findByUsername(author);
        if (user == null) {
            return List.of();
        }
        return user.getRoles().stream().map(Role::getId).toList();
    }

    private boolean hasPermission(String username, String permissionCode) {
        UserAccount user = userAccountRepository.findByUsername(username);
        return user != null && user.isActive() && user.getRoles().stream()
                .map(role -> roleRepository.findById(role.getId()))
                .filter(Objects::nonNull)
                .flatMap(role -> role.getPermissions().stream())
                .anyMatch(permission -> permissionCode.equals(permission.getCode()));
    }

    private Long nextId() {
        return auditLogRepository.find(null).stream().mapToLong(AuditLog::getId).max().orElse(0) + 1;
    }
}
