package es.uclm.esi.iso2.common.portal.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Verifies {@link PatientFollowUpView} against the UC05 server T.04 test design.
 */
class PatientFollowUpViewTest {
    private static final LocalDate DUE_DATE = LocalDate.of(2026, 12, 10);

    @Test
    @DisplayName("TC05S-24 exposes supplied follow-up view fields")
    void exposesSuppliedFollowUpViewFields() {
        PatientFollowUpNeedView need = new PatientFollowUpNeedView(DUE_DATE, true);

        PatientFollowUpView view = new PatientFollowUpView("ORD-0001", "TT-01", "Chest X-Ray", 6, List.of(need));

        assertAll(
                () -> assertEquals("ORD-0001", view.getOrderId()),
                () -> assertEquals("TT-01", view.getTestTypeId()),
                () -> assertEquals("Chest X-Ray", view.getTestTypeName()),
                () -> assertEquals(6, view.getRecurrenceIntervalMonths()),
                () -> assertEquals(1, view.getOpenNeeds().size()),
                () -> assertSame(need, view.getOpenNeeds().get(0)));
    }

    @Test
    @DisplayName("TC05S-25 exposes empty open needs list")
    void exposesEmptyOpenNeedsList() {
        PatientFollowUpView view = new PatientFollowUpView("ORD-0002", "TT-02", "MRI Brain", 12, List.of());

        assertAll(
                () -> assertEquals("ORD-0002", view.getOrderId()),
                () -> assertEquals("TT-02", view.getTestTypeId()),
                () -> assertEquals("MRI Brain", view.getTestTypeName()),
                () -> assertEquals(12, view.getRecurrenceIntervalMonths()),
                () -> assertTrue(view.getOpenNeeds().isEmpty()));
    }

    @Test
    @DisplayName("TC05S-30 defensively copies open needs list")
    void defensivelyCopiesOpenNeedsList() {
        PatientFollowUpNeedView initialNeed = new PatientFollowUpNeedView(DUE_DATE, true);
        PatientFollowUpNeedView extraNeed = new PatientFollowUpNeedView(LocalDate.of(2026, 12, 20), false);
        List<PatientFollowUpNeedView> mutableNeeds = new ArrayList<>();
        mutableNeeds.add(initialNeed);

        PatientFollowUpView view = new PatientFollowUpView("ORD-0001", "TT-01", "Chest X-Ray", 6, mutableNeeds);
        mutableNeeds.add(extraNeed);

        assertEquals(1, view.getOpenNeeds().size());
        assertSame(initialNeed, view.getOpenNeeds().get(0));
        assertThrows(UnsupportedOperationException.class, () -> view.getOpenNeeds().add(extraNeed));
    }

    @Test
    @DisplayName("TC05S-31 rejects null open needs list")
    void rejectsNullOpenNeedsList() {
        assertThrows(NullPointerException.class,
                () -> new PatientFollowUpView("ORD-0001", "TT-01", "Chest X-Ray", 6, null));
    }

    @Test
    @DisplayName("TC05S-32 rejects open needs list containing a null element")
    void rejectsOpenNeedsListWithNullElement() {
        List<PatientFollowUpNeedView> needsWithNull = new ArrayList<>();
        needsWithNull.add(null);

        assertThrows(NullPointerException.class,
                () -> new PatientFollowUpView("ORD-0001", "TT-01", "Chest X-Ray", 6, needsWithNull));
    }
}
