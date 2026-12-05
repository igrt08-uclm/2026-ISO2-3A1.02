package es.uclm.esi.iso2.server.portal.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.contracts.IRoleManagementService;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;

/** Shares patient account checks and test type names between portal services. */
final class PatientPortalSupport {
    private static final String PATIENT_ROLE = "PATIENT";
    private static final String NO_LINKED_PATIENT = "No patient record is linked to this user account";

    private final IRoleManagementService roleManagementService;
    private final ISystemParameterService systemParameterService;

    PatientPortalSupport(IRoleManagementService roleManagementService, ISystemParameterService systemParameterService) {
        this.roleManagementService = roleManagementService;
        this.systemParameterService = systemParameterService;
    }

    /** Tells whether the requester has the {@code PATIENT} role in C1. */
    boolean hasPatientRole(String requester) {
        return roleManagementService.getRoles(requester).stream()
                .anyMatch(role -> PATIENT_ROLE.equals(role.getId()));
    }

    /** Returns the id of the patient linked to the requester, or fails if none is linked. */
    String linkedPatientId(String requester) throws ValidationException {
        String patientId = roleManagementService.getLinkedPatientId(requester);
        if (patientId == null || patientId.isBlank()) {
            throw new ValidationException(List.of(NO_LINKED_PATIENT));
        }
        return patientId;
    }

    /** Resolves the name of the test type from C2, returning an empty string if the catalogue rejects the id. */
    String testTypeName(String requester, String testTypeId) throws AccessDeniedException {
        try {
            return systemParameterService.getTestType(requester, testTypeId).getName();
        } catch (ValidationException e) {
            // The follow-up is kept with an empty name when the catalogue cannot resolve the type (Design, #279).
            return "";
        }
    }
}
