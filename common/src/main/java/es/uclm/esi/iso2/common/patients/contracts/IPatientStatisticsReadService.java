package es.uclm.esi.iso2.common.patients.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.patients.domain.PatientCounts;

/**
 * Reads of C3 for the global statistics of UC21: the number of patients, as totals and never as personal data. A denied
 * attempt is registered as {@code PATIENT_ACCESS_DENIED}; a successful read registers nothing, because the caller
 * registers its own event.
 */
public interface IPatientStatisticsReadService {
    /**
     * Counts the active and the inactive patients today.
     *
     * @param requester the username of who asks; it must be an active user with {@code GENERATE_STATISTICS}
     * @return the number of active and inactive patients
     * @throws AccessDeniedException if the requester is not an active user with {@code GENERATE_STATISTICS}
     */
    PatientCounts countPatients(String requester) throws AccessDeniedException;
}
