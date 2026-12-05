package es.uclm.esi.iso2.common.access.domain;

import java.time.LocalDateTime;
import java.util.List;

/**
 * One entry of the audit log as the statistics of UC21 need it: when it happened, what was done and the roles of who
 * did it. It does not carry the username or the target resource, so that a statistic never shows who did what. It is
 * built when it is read and it is never stored.
 */
public class AuditActivitySummary {
    private final LocalDateTime timestamp;
    private final String action;
    private final List<String> authorRoles;

    /**
     * Creates the summary of an entry.
     *
     * @param timestamp when the action happened
     * @param action the code of the action, as in the audit log
     * @param authorRoles the ids of the roles of the author; {@code ["SYSTEM"]} for the system, and empty if the
     *                    author is not a known user
     */
    public AuditActivitySummary(LocalDateTime timestamp, String action, List<String> authorRoles) {
        this.timestamp = timestamp;
        this.action = action;
        this.authorRoles = List.copyOf(authorRoles);
    }

    /**
     * Returns when the action happened.
     *
     * @return the date and time of the action
     */
    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    /**
     * Returns the code of the action.
     *
     * @return the action, as in the audit log
     */
    public String getAction() {
        return action;
    }

    /**
     * Returns the roles of the author.
     *
     * @return the ids of the roles of the author, never null
     */
    public List<String> getAuthorRoles() {
        return authorRoles;
    }
}
