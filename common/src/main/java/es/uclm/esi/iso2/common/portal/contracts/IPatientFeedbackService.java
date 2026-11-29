package es.uclm.esi.iso2.common.portal.contracts;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.portal.domain.IncidentReport;
import es.uclm.esi.iso2.common.portal.domain.PatientAppointmentView;
import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import es.uclm.esi.iso2.common.portal.domain.SurveyAspect;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.List;
import java.util.Map;

/**
 * Lets a patient list their own appointments, report an incident about one of them and answer a satisfaction survey
 * about a past one (UC04, C6). Every operation needs {@code USE_PATIENT_PORTAL} and the patient is always the one
 * linked to the requester (D48). Every denied attempt and every report or survey is registered in the audit log
 * (UC19). Reports and surveys are never edited or deleted (D55, D-022).
 */
public interface IPatientFeedbackService {
    /**
     * Returns all the appointments of the patient linked to the requester, whatever their status, with the name and
     * the preparation of their test type (UC04).
     *
     * @param requester the username of the patient
     * @return the appointments sorted by start time, latest first
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if no patient is linked to the requester or the data cannot be read
     */
    List<PatientAppointmentView> getMyAppointments(String requester)
            throws AccessDeniedException, ValidationException;

    /**
     * Saves an incident report of the patient about one of their appointments (UC04).
     *
     * @param requester the username of the patient
     * @param appointmentId the id of the appointment
     * @param description what happened, at most 1000 characters
     * @return the saved report
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException if no patient is linked, the appointment is not given or is not of the patient, or
     *         the description is not valid; nothing is saved
     */
    IncidentReport submitIncidentReport(String requester, String appointmentId, String description)
            throws AccessDeniedException, ValidationException;

    /**
     * Saves the satisfaction survey of the patient about one of their past appointments (UC04).
     *
     * @param requester the username of the patient
     * @param appointmentId the id of the appointment
     * @param ratings a rating from 1 to 5 for every aspect of the survey
     * @param comments free comments, at most 1000 characters; may be null
     * @return the saved survey
     * @throws AccessDeniedException if the requester does not have {@code USE_PATIENT_PORTAL}
     * @throws ValidationException with every reason if no patient is linked, the appointment is not given, is not of
     *         the patient, is cancelled or has not taken place yet, it already has a survey, or the ratings or the
     *         comments are not valid; nothing is saved
     */
    SatisfactionSurvey submitSatisfactionSurvey(
            String requester, String appointmentId, Map<SurveyAspect, Integer> ratings, String comments)
            throws AccessDeniedException, ValidationException;
}
