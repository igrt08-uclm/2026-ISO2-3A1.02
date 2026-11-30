package es.uclm.esi.iso2.server.portal.persistence;

import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Keeps the satisfaction surveys in memory (D-030), so they are lost when the program closes (UC04). */
public class InMemorySatisfactionSurveyRepository implements ISatisfactionSurveyRepository {
    private final Map<String, SatisfactionSurvey> surveys = new LinkedHashMap<>();

    @Override
    public SatisfactionSurvey findById(String surveyId) {
        return surveys.get(surveyId);
    }

    @Override
    public SatisfactionSurvey findByAppointment(String appointmentId) {
        return surveys.values().stream()
                .filter(survey -> Objects.equals(survey.getAppointmentId(), appointmentId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<SatisfactionSurvey> findByPatient(String patientId) {
        return surveys.values().stream()
                .filter(survey -> Objects.equals(survey.getPatientId(), patientId))
                .toList();
    }

    @Override
    public List<SatisfactionSurvey> findAll() {
        return List.copyOf(surveys.values());
    }

    @Override
    public void save(SatisfactionSurvey survey) {
        surveys.put(survey.getSurveyId(), survey);
    }
}
