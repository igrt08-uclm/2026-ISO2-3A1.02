package es.uclm.esi.iso2.common.configuration.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.Optional;

/**
 * Reads and changes the clinical guideline of a test type from the examination catalogue (UC17). The requester must be
 * an active user with the permission {@code CONFIGURE_SYSTEM}; the denied attempts and every change are registered in
 * the audit log.
 */
public interface IClinicalGuidelineAdminService {
    /**
     * Returns the clinical guideline of a test type, active or deactivated. The read is not registered.
     *
     * @param requester the username of the administrator who asks
     * @param testTypeId the id of the test type
     * @return the guideline, or an empty optional if the test type has none
     * @throws AccessDeniedException if the requester does not have {@code CONFIGURE_SYSTEM}
     * @throws ValidationException if the id is blank or there is no test type with that id
     */
    Optional<String> getClinicalGuidelineForAdmin(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException;

    /**
     * Stores the clinical guideline of a test type without leading or trailing spaces; a {@code null} or blank text
     * removes it. The change is registered as {@code PARAMETER_UPDATED} on {@code TEST_TYPE:<testTypeId>}.
     *
     * @param requester the username of the administrator who changes it
     * @param testTypeId the id of the test type
     * @param guideline the new text; {@code null} or blank removes the guideline
     * @return the stored guideline, or an empty optional if it was removed
     * @throws AccessDeniedException if the requester does not have {@code CONFIGURE_SYSTEM}
     * @throws ValidationException if the id is blank or there is no test type with that id
     */
    Optional<String> saveClinicalGuideline(String requester, String testTypeId, String guideline)
            throws AccessDeniedException, ValidationException;
}
