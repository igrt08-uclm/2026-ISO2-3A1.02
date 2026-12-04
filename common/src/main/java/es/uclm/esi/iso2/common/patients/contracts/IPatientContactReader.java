package es.uclm.esi.iso2.common.patients.contracts;

import es.uclm.esi.iso2.common.patients.domain.PatientContact;

/**
 * Reads the contact data of a patient, for the notifications of UC02 (D93). It is a server-side contract for the Timer of
 * C8, which acts without a user: it has no requester, checks no permission and registers nothing in the audit log. It is
 * wired only into C8 and it never changes anything.
 */
public interface IPatientContactReader {
    /**
     * Gives the contact data of a patient.
     *
     * @param patientId the id of the patient
     * @return the contact data, with {@code active = false} for an inactive patient; {@code null} if the id is blank or
     *     there is no patient with it
     */
    PatientContact getPatientContact(String patientId);
}
