package es.uclm.esi.iso2.server.portal.service;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;

/** Builds the view of an appointment of the patient, shared by the services of the portal. */
final class PatientAppointmentViews {
    private PatientAppointmentViews() {
    }

    /** The appointment is listed anyway, with an empty name and preparation, if the test type cannot be read. */
    static PatientAppointmentView of(ISystemParameterService parameters, String requester, Appointment appointment,
            boolean pendingRescheduleRequest) {
        try {
            TestType testType = parameters.getTestType(requester, appointment.getTestTypeId());
            return new PatientAppointmentView(appointment, testType.getName(), testType.getPreparation(),
                    pendingRescheduleRequest);
        } catch (AccessDeniedException | ValidationException e) {
            return new PatientAppointmentView(appointment, "", "", pendingRescheduleRequest);
        }
    }
}
