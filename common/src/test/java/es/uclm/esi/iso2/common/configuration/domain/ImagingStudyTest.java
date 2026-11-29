package es.uclm.esi.iso2.common.configuration.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests the study payload contract of the C2 1.1.3 patch. */
class ImagingStudyTest {

    @Test
    @DisplayName("TC20S-68: an imaging study copies its references and exposes a read-only list")
    void studyCopiesReferencesAndExposesReadOnlyList() {
        // Arrange
        LocalDate date = LocalDate.of(2026, 11, 29);
        List<String> source = new ArrayList<>(List.of("A", "B"));
        ImagingStudy study = new ImagingStudy("S", "CT", date, source);

        // Act
        source.set(0, "X");
        List<String> references = study.getImageReferences();

        // Assert
        assertAll(
                () -> assertEquals("S", study.getStudyId()),
                () -> assertEquals("CT", study.getModality()),
                () -> assertEquals(date, study.getStudyDate()),
                () -> assertEquals(List.of("A", "B"), references),
                () -> assertThrows(UnsupportedOperationException.class, () -> references.add("C")),
                () -> assertEquals(List.of("A", "B"), study.getImageReferences()));
    }
}
