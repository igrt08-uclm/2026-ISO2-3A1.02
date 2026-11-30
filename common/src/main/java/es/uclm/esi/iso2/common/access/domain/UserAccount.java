package es.uclm.esi.iso2.common.access.domain;

import java.util.List;

/**
 * Represents a user account in the system.
 */
public class UserAccount {
    private final String username;
    private final String fullName;
    private final String email;
    private final boolean active;
    private final List<Role> roles;
    private final String patientId;

    /**
     * Creates a user account that is not linked to a patient.
     *
     * @param username the username
     * @param fullName the full name
     * @param email the email address
     * @param active whether the account is active
     * @param roles the roles assigned to the user
     */
    public UserAccount(String username, String fullName, String email, boolean active, List<Role> roles) {
        this(username, fullName, email, active, roles, null);
    }

    /**
     * Creates a user account that may be linked to a patient (D48), for the users of the patient portal.
     *
     * @param username the username
     * @param fullName the full name
     * @param email the email address
     * @param active whether the account is active
     * @param roles the roles assigned to the user
     * @param patientId the internal id of the patient linked to the account; {@code null} if there is none
     */
    public UserAccount(String username, String fullName, String email, boolean active, List<Role> roles,
            String patientId) {
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.active = active;
        this.roles = List.copyOf(roles);
        this.patientId = patientId;
    }

    /**
     * Returns the username of the account.
     *
     * @return the username
     */
    public String getUsername() {
        return username;
    }

    /**
     * Returns the full name of the user.
     *
     * @return the full name
     */
    public String getFullName() {
        return fullName;
    }

    /**
     * Returns the email address of the user.
     *
     * @return the email
     */
    public String getEmail() {
        return email;
    }

    /**
     * Tells whether the user account is active.
     *
     * @return {@code true} if the account is active, {@code false} otherwise
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns the roles assigned to the user.
     *
     * @return an unmodifiable list of roles
     */
    public List<Role> getRoles() {
        return roles;
    }

    /**
     * Returns the patient linked to the account (D48).
     *
     * @return the internal id of the patient, or {@code null} if the account is not linked to a patient
     */
    public String getPatientId() {
        return patientId;
    }
}
