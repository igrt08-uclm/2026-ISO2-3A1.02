package es.uclm.esi.iso2.common.reports.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the UC09 diagnostic report entity and its validated copy transition. */
class DiagnosticReportTest {
    @Test
    @DisplayName("TC09C-02 exposes diagnostic report fields and has no mutators")
    void exposesDiagnosticReportFieldsAndHasNoMutators() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 11, 29, 9, 0, 0);
        List<String> images = List.of("A1-IMG-1");

        DiagnosticReport report = new DiagnosticReport("REP-0001", "EXE-0001", "P1", "p1", createdAt,
                "Normal chest", "No acute findings", images, ReportStatus.DRAFT, null, null);

        assertAll(
                () -> assertEquals("REP-0001", report.getReportId()),
                () -> assertEquals("EXE-0001", report.getExecutionId()),
                () -> assertEquals("P1", report.getPatientId()),
                () -> assertEquals("p1", report.getAuthor()),
                () -> assertEquals(createdAt, report.getCreatedAt()),
                () -> assertEquals("Normal chest", report.getFindings()),
                () -> assertEquals("No acute findings", report.getImpression()),
                () -> assertEquals(List.of("A1-IMG-1"), report.getImageReferences()),
                () -> assertEquals(ReportStatus.DRAFT, report.getStatus()),
                () -> assertNull(report.getValidator()),
                () -> assertNull(report.getValidatedAt()));
        assertFalse(Arrays.stream(DiagnosticReport.class.getMethods())
                .anyMatch(method -> method.getName().startsWith("set")));
        assertFalse(Arrays.stream(DiagnosticReport.class.getFields())
                .anyMatch(field -> !Modifier.isFinal(field.getModifiers())));
    }

    @Test
    @DisplayName("TC09C-03 keeps null image references in diagnostic report")
    void keepsNullImageReferencesInDiagnosticReport() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 11, 29, 9, 0, 0);

        DiagnosticReport report = new DiagnosticReport("REP-0001", "EXE-0001", "P1", "p1", createdAt,
                "Normal chest", "No acute findings", null, ReportStatus.DRAFT, null, null);

        assertAll(
                () -> assertEquals("REP-0001", report.getReportId()),
                () -> assertNull(report.getImageReferences()),
                () -> assertEquals(ReportStatus.DRAFT, report.getStatus()));
    }

    @Test
    @DisplayName("TC09C-04 returns validated copy without changing original")
    void returnsValidatedCopyWithoutChangingOriginal() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 11, 29, 9, 0, 0);
        LocalDateTime validatedAt = LocalDateTime.of(2026, 11, 29, 10, 15, 30);
        DiagnosticReport draft = new DiagnosticReport("REP-0001", "EXE-0001", "P1", "p1", createdAt,
                "Normal chest", "No acute findings", List.of("A1-IMG-1"), ReportStatus.DRAFT, null, null);

        DiagnosticReport validated = draft.validated("p2", validatedAt);

        assertAll(
                () -> assertEquals("REP-0001", validated.getReportId()),
                () -> assertEquals("EXE-0001", validated.getExecutionId()),
                () -> assertEquals("P1", validated.getPatientId()),
                () -> assertEquals("p1", validated.getAuthor()),
                () -> assertEquals(createdAt, validated.getCreatedAt()),
                () -> assertEquals("Normal chest", validated.getFindings()),
                () -> assertEquals("No acute findings", validated.getImpression()),
                () -> assertEquals(List.of("A1-IMG-1"), validated.getImageReferences()),
                () -> assertEquals(ReportStatus.VALIDATED, validated.getStatus()),
                () -> assertEquals("p2", validated.getValidator()),
                () -> assertEquals(validatedAt, validated.getValidatedAt()),
                () -> assertEquals(ReportStatus.DRAFT, draft.getStatus()),
                () -> assertNull(draft.getValidator()),
                () -> assertNull(draft.getValidatedAt()));
    }

    @Test
    @DisplayName("TC09C-80 copies image references defensively in diagnostic report")
    void copiesImageReferencesDefensivelyInDiagnosticReport() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 11, 29, 9, 0, 0);
        List<String> mutableImages = new ArrayList<>(List.of("A1-IMG-1"));

        DiagnosticReport report = new DiagnosticReport("REP-0001", "EXE-0001", "P1", "p1", createdAt,
                "Normal chest", "No acute findings", mutableImages, ReportStatus.DRAFT, null, null);
        mutableImages.add("A1-IMG-2");

        assertAll(
                () -> assertEquals(List.of("A1-IMG-1"), report.getImageReferences()),
                () -> assertThrows(UnsupportedOperationException.class, () -> report.getImageReferences().add("X")));
    }

    @Test
    @DisplayName("TC09C-81 accepts unvalidated values in diagnostic report constructor")
    void acceptsUnvalidatedValuesInDiagnosticReportConstructor() {
        DiagnosticReport report = new DiagnosticReport(null, null, null, null, null, null, null, null, null, null,
                null);

        assertAll(
                () -> assertNull(report.getReportId()),
                () -> assertNull(report.getExecutionId()),
                () -> assertNull(report.getPatientId()),
                () -> assertNull(report.getAuthor()),
                () -> assertNull(report.getCreatedAt()),
                () -> assertNull(report.getFindings()),
                () -> assertNull(report.getImpression()),
                () -> assertNull(report.getImageReferences()),
                () -> assertNull(report.getStatus()),
                () -> assertNull(report.getValidator()),
                () -> assertNull(report.getValidatedAt()));
    }
}
