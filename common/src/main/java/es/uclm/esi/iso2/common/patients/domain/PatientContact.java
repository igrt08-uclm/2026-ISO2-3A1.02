package es.uclm.esi.iso2.common.patients.domain;

/**
 * The contact data of a patient, for the notifications of UC02: who the patient is, how to reach them and whether they
 * are still active. It has no clinical data. It is built when it is read and it is not stored.
 */
public class PatientContact {
    private final String patientId;
    private final String fullName;
    private final String email;
    private final String phone;
    private final boolean active;

    /**
     * Creates the contact data.
     *
     * @param patientId the id of the patient
     * @param fullName the full name of the patient
     * @param email the e-mail address, empty if the patient has none
     * @param phone the phone number, empty if the patient has none
     * @param active {@code true} if the patient is active, {@code false} if they were discharged
     */
    public PatientContact(String patientId, String fullName, String email, String phone, boolean active) {
        this.patientId = patientId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.active = active;
    }

    /**
     * Returns the id of the patient.
     *
     * @return the patient id
     */
    public String getPatientId() {
        return patientId;
    }

    /**
     * Returns the full name of the patient.
     *
     * @return the full name
     */
    public String getFullName() {
        return fullName;
    }

    /**
     * Returns the e-mail address.
     *
     * @return the e-mail address
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns the phone number.
     *
     * @return the phone number
     */
    public String getPhone() {
        return phone;
    }

    /**
     * Tells whether the patient is active.
     *
     * @return {@code true} if the patient is active
     */
    public boolean isActive() {
        return active;
    }
}
