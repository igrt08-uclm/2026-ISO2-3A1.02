package es.uclm.esi.iso2.common.portal.domain;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The satisfaction survey of a patient about one of their appointments (UC04, D54). It is immutable: the ratings are
 * an unmodifiable copy and the comments are never null (D55).
 */
public class SatisfactionSurvey {
    private final String surveyId;
    private final String appointmentId;
    private final String patientId;
    private final LocalDateTime submittedAt;
    private final Map<SurveyAspect, Integer> ratings;
    private final String comments;

    /**
     * Creates the survey.
     *
     * @param surveyId the id given by the server ({@code SRV-0001})
     * @param appointmentId the id of the appointment the survey is about (C5)
     * @param patientId the internal id of the patient (C3)
     * @param submittedAt the moment when the patient sent the survey
     * @param ratings the rating from 1 to 5 of each aspect; it is copied
     * @param comments the free comments of the patient; {@code null} is kept as an empty text
     */
    public SatisfactionSurvey(String surveyId, String appointmentId, String patientId, LocalDateTime submittedAt,
            Map<SurveyAspect, Integer> ratings, String comments) {
        this.surveyId = surveyId;
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.submittedAt = submittedAt;
        this.ratings = ratings == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(ratings));
        this.comments = comments == null ? "" : comments;
    }

    /** Returns the id given by the server. */
    public String getSurveyId() {
        return surveyId;
    }

    /** Returns the id of the appointment the survey is about. */
    public String getAppointmentId() {
        return appointmentId;
    }

    /** Returns the internal id of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the moment when the patient sent the survey. */
    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    /** Returns the rating of each aspect; the map cannot be modified. */
    public Map<SurveyAspect, Integer> getRatings() {
        return ratings;
    }

    /** Returns the comments of the patient; never null. */
    public String getComments() {
        return comments;
    }
}
