package es.uclm.esi.iso2.common.portal.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of the plain views of the history of procedures (UC03): they keep what they receive. */
class PatientProcedureViewsTest {
    private static final LocalDateTime MOMENT = LocalDateTime.of(2026, 11, 20, 10, 0);

    private static PatientReportAddendum addendum() {
        return new PatientReportAddendum(MOMENT, "mgarcia", "Control in 6 months");
    }

    @Test
    @DisplayName("TC03V-01 a summary returns the values it was created with")
    void summaryKeepsValues() {
        PatientProcedureSummary summary = new PatientProcedureSummary("EX-1", MOMENT, "Chest X-ray", "mgarcia", true);

        assertAll(
                () -> assertEquals("EX-1", summary.getExecutionId()),
                () -> assertEquals(MOMENT, summary.getExecutedAt()),
                () -> assertEquals("Chest X-ray", summary.getTestTypeName()),
                () -> assertEquals("mgarcia", summary.getPhysician()),
                () -> assertTrue(summary.isReportAvailable()));
    }

    @Test
    @DisplayName("TC03V-02 an addendum returns the values it was created with")
    void addendumKeepsValues() {
        PatientReportAddendum addendum = addendum();

        assertAll(
                () -> assertEquals(MOMENT, addendum.getCreatedAt()),
                () -> assertEquals("mgarcia", addendum.getAuthor()),
                () -> assertEquals("Control in 6 months", addendum.getText()));
    }

    @Test
    @DisplayName("TC03V-03 a detail returns the values it was created with")
    void detailKeepsValues() {
        PatientProcedureDetail detail = new PatientProcedureDetail("EX-1", "Findings", "Impression",
                List.of(addendum()), List.of("IMG-1", "IMG-2"), false);

        assertAll(
                () -> assertEquals("EX-1", detail.getExecutionId()),
                () -> assertEquals("Findings", detail.getFindings()),
                () -> assertEquals("Impression", detail.getImpression()),
                () -> assertEquals(1, detail.getAddenda().size()),
                () -> assertEquals(List.of("IMG-1", "IMG-2"), detail.getImageReferences()),
                () -> assertFalse(detail.isImagesUnavailable()));
    }

    @Test
    @DisplayName("TC03V-04 a detail keeps its own copy of the lists")
    void detailCopiesTheLists() {
        List<PatientReportAddendum> addenda = new ArrayList<>(List.of(addendum()));
        List<String> images = new ArrayList<>(List.of("IMG-1"));
        PatientProcedureDetail detail = new PatientProcedureDetail("EX-1", "Findings", "Impression", addenda, images,
                true);

        addenda.clear();
        images.add("IMG-2");

        assertAll(
                () -> assertEquals(1, detail.getAddenda().size()),
                () -> assertEquals(List.of("IMG-1"), detail.getImageReferences()),
                () -> assertTrue(detail.isImagesUnavailable()));
    }

    @Test
    @DisplayName("TC03V-05 the lists of a detail cannot be changed")
    void detailListsAreUnmodifiable() {
        PatientProcedureDetail detail = new PatientProcedureDetail("EX-1", "Findings", "Impression",
                List.of(addendum()), List.of("IMG-1"), false);
        List<PatientReportAddendum> addenda = detail.getAddenda();
        List<String> images = detail.getImageReferences();

        assertAll(
                () -> assertThrows(UnsupportedOperationException.class, () -> addenda.add(addendum())),
                () -> assertThrows(UnsupportedOperationException.class, () -> images.add("IMG-2")));
    }

    @Test
    @DisplayName("TC03V-06 a detail without a list of addenda is rejected")
    void detailRejectsNullLists() {
        List<String> images = List.of();

        assertThrows(NullPointerException.class,
                () -> new PatientProcedureDetail("EX-1", "Findings", "Impression", null, images, false));
    }
}
