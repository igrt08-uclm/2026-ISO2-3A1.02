package es.uclm.esi.iso2.server.portal.persistence;

import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import java.util.List;

/** Stores the satisfaction surveys of the patient portal (UC04). */
public interface ISatisfactionSurveyRepository {

    /** Returns the survey with that id, or {@code null} if there is none (UC04). */
    SatisfactionSurvey findById(String surveyId);

    /** Returns the survey of an appointment, or {@code null} if there is none (UC04). */
    SatisfactionSurvey findByAppointment(String appointmentId);

    /** Returns the surveys of a patient, in order of insertion (UC04). */
    List<SatisfactionSurvey> findByPatient(String patientId);

    /** Returns all the surveys, in order of insertion (UC04). */
    List<SatisfactionSurvey> findAll();

    /** Saves a survey, replacing any other with the same id (UC04). */
    void save(SatisfactionSurvey survey);
}
