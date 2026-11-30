package es.uclm.esi.iso2.common.portal.domain;

import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.CARE_QUALITY;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.COMMUNICATION;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.FACILITIES;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.WAITING_TIME;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the UC04 feedback domain types in common. */
class PatientFeedbackDomainTest {
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 11, 29, 10, 0);

    @Test
    @DisplayName("TC04C-01 exposes the four survey aspects")
    void exposesTheFourSurveyAspects() {
        SurveyAspect[] aspects = SurveyAspect.values();

        assertEquals(Set.of(CARE_QUALITY, WAITING_TIME, COMMUNICATION, FACILITIES), Set.of(aspects));
        assertEquals(4, aspects.length);
    }

    @Test
    @DisplayName("TC04C-02 incident report exposes all five fields")
    void incidentReportExposesItsFields() {
        IncidentReport report = new IncidentReport("INC-0001", "A1", "P1", TIME, "Long delay");

        assertAll(
                () -> assertEquals("INC-0001", report.getReportId()),
                () -> assertEquals("A1", report.getAppointmentId()),
                () -> assertEquals("P1", report.getPatientId()),
                () -> assertEquals(TIME, report.getSubmittedAt()),
                () -> assertEquals("Long delay", report.getDescription()));
    }

    @Test
    @DisplayName("TC04C-03 satisfaction survey exposes fields and protects ratings map")
    void satisfactionSurveyExposesFieldsAndProtectsRatings() {
        Map<SurveyAspect, Integer> inputRatings = new EnumMap<>(SurveyAspect.class);
        inputRatings.put(CARE_QUALITY, 5);
        inputRatings.put(WAITING_TIME, 4);
        inputRatings.put(COMMUNICATION, 5);
        inputRatings.put(FACILITIES, 3);

        SatisfactionSurvey survey = new SatisfactionSurvey(
                "SRV-0001", "A1", "P1", TIME, inputRatings, "Attentive staff");
        inputRatings.put(CARE_QUALITY, 1);

        assertAll(
                () -> assertEquals("SRV-0001", survey.getSurveyId()),
                () -> assertEquals("A1", survey.getAppointmentId()),
                () -> assertEquals("P1", survey.getPatientId()),
                () -> assertEquals(TIME, survey.getSubmittedAt()),
                () -> assertEquals(5, survey.getRatings().get(CARE_QUALITY)),
                () -> assertEquals(4, survey.getRatings().size()),
                () -> assertEquals("Attentive staff", survey.getComments()));
        assertThrows(UnsupportedOperationException.class, () -> survey.getRatings().put(FACILITIES, 1));
    }

    @Test
    @DisplayName("TC04C-04 satisfaction survey normalizes null ratings and comments")
    void satisfactionSurveyNormalizesNullRatingsAndComments() {
        SatisfactionSurvey survey = new SatisfactionSurvey("SRV-0001", "A1", "P1", TIME, null, null);

        assertTrue(survey.getRatings().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> survey.getRatings().put(CARE_QUALITY, 5));
        assertEquals("", survey.getComments());
    }
}
