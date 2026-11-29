package es.uclm.esi.iso2.common.reports.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the UC09 addendum entity. */
class AddendumTest {
    @Test
    @DisplayName("TC09C-05 exposes addendum fields and has no mutators")
    void exposesAddendumFieldsAndHasNoMutators() {
        LocalDateTime addedAt = LocalDateTime.of(2026, 11, 29, 10, 15, 30);

        Addendum addendum = new Addendum("ADD-0001", "REP-0001", "p1", addedAt, "Follow-up CT recommended");

        assertAll(
                () -> assertEquals("ADD-0001", addendum.getAddendumId()),
                () -> assertEquals("REP-0001", addendum.getReportId()),
                () -> assertEquals("p1", addendum.getAuthor()),
                () -> assertEquals(addedAt, addendum.getAddedAt()),
                () -> assertEquals("Follow-up CT recommended", addendum.getText()));
        assertFalse(Arrays.stream(Addendum.class.getMethods())
                .anyMatch(method -> method.getName().startsWith("set")));
        assertFalse(Arrays.stream(Addendum.class.getFields())
                .anyMatch(field -> !Modifier.isFinal(field.getModifiers())));
    }

    @Test
    @DisplayName("TC09C-11 accepts unvalidated values in addendum constructor")
    void acceptsUnvalidatedValuesInAddendumConstructor() {
        Addendum addendum = new Addendum(null, null, null, null, null);

        assertAll(
                () -> assertNull(addendum.getAddendumId()),
                () -> assertNull(addendum.getReportId()),
                () -> assertNull(addendum.getAuthor()),
                () -> assertNull(addendum.getAddedAt()),
                () -> assertNull(addendum.getText()));
    }
}
