package es.uclm.esi.iso2.server.portal.persistence;

import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.CARE_QUALITY;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.COMMUNICATION;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.FACILITIES;
import static es.uclm.esi.iso2.common.portal.domain.SurveyAspect.WAITING_TIME;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.portal.domain.SatisfactionSurvey;
import es.uclm.esi.iso2.common.portal.domain.SurveyAspect;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies storage and query operations of {@link InMemorySatisfactionSurveyRepository}. */
class InMemorySatisfactionSurveyRepositoryTest {
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 11, 29, 10, 0);
    private static final Map<SurveyAspect, Integer> RATINGS = Map.of(
            CARE_QUALITY, 5, WAITING_TIME, 4, COMMUNICATION, 5, FACILITIES, 4);

    @Test
    @DisplayName("TC04S-45 stores and queries satisfaction surveys by id, appointment, patient and all")
    void storesAndQueriesSatisfactionSurveys() {
        InMemorySatisfactionSurveyRepository repository = new InMemorySatisfactionSurveyRepository();
        SatisfactionSurvey first = new SatisfactionSurvey("SRV-0001", "A1", "P1", TIME, RATINGS, "Good");
        SatisfactionSurvey second = new SatisfactionSurvey("SRV-0002", "A3", "P1", TIME.plusMinutes(5), RATINGS, "");
        SatisfactionSurvey other = new SatisfactionSurvey("SRV-0003", "A2", "P2", TIME.plusMinutes(10), RATINGS, "Fine");

        assertTrue(repository.findAll().isEmpty());
        assertNull(repository.findById("SRV-0001"));
        assertNull(repository.findByAppointment("A1"));

        repository.save(first);
        repository.save(second);
        repository.save(other);

        assertAll(
                () -> assertSame(first, repository.findById("SRV-0001")),
                () -> assertNull(repository.findById("SRV-9999")),
                () -> assertSame(second, repository.findByAppointment("A3")),
                () -> assertNull(repository.findByAppointment("AX")),
                () -> assertEquals(List.of(first, second), repository.findByPatient("P1")),
                () -> assertEquals(List.of(first, second, other), repository.findAll()));
    }
}
