package es.uclm.esi.iso2.common.configuration.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.Optional;

/**
 * Reads the clinical guideline of a test type for the patient portal (UC05, AN-C6 D74). The guideline is a general,
 * optional text, separate from the preparation instructions. The requester must be an active user with the role
 * {@code PATIENT} and the permission {@code USE_PATIENT_PORTAL}; no linked patient or follow-up order is needed.
 * Every consultation of a known test type and every denied attempt are registered in the audit log (UC19).
 */
public interface IClinicalGuidelineReadService {
    /**
     * Returns the clinical guideline of a test type and registers the consultation ({@code GUIDELINES_ACCESSED}).
     *
     * @param requester the username of the patient who asks
     * @param testTypeId the id of the test type
     * @return the guideline, or an empty optional if the test type has none
     * @throws AccessDeniedException if the requester is not an active patient with {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if the id is blank or there is no test type with that id
     */
    Optional<String> getClinicalGuidelines(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException;
}
