package es.uclm.esi.iso2.common.reports.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the UC09 report workspace view. */
class ReportWorkspaceViewTest {
    @Test
    @DisplayName("TC09C-07 exposes report workspace view fields")
    void exposesReportWorkspaceViewFields() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 10, 15, 30);
        ProcedureExecution execution = new ProcedureExecution("EXE-0001", "A1", "P1", "T1", "p1", now,
                true, true, true, "", "", false, "");
        ImagingStudy study = new ImagingStudy("A1", "SIMULATED", LocalDate.of(2026, 11, 29), List.of("A1-IMG-1"));
        DiagnosticReport report = new DiagnosticReport("REP-0001", "EXE-0001", "P1", "p1", now,
                "Findings", "Impression", List.of("A1-IMG-1"), ReportStatus.VALIDATED, "p2", now);
        Addendum addendum = new Addendum("ADD-0001", "REP-0001", "p1", now, "Follow-up CT recommended");

        ReportWorkspaceView view = new ReportWorkspaceView(execution, study, report, List.of(addendum));

        assertAll(
                () -> assertSame(execution, view.getExecution()),
                () -> assertSame(study, view.getStudy()),
                () -> assertSame(report, view.getReport()),
                () -> assertEquals(List.of(addendum), view.getAddenda()));
    }

    @Test
    @DisplayName("TC09C-08 allows null study, report and addenda in workspace view")
    void allowsNullStudyReportAndAddendaInWorkspaceView() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 10, 15, 30);
        ProcedureExecution execution = new ProcedureExecution("EXE-0001", "A1", "P1", "T1", "p1", now,
                true, true, true, "", "", false, "");

        ReportWorkspaceView view = new ReportWorkspaceView(execution, null, null, null);

        assertAll(
                () -> assertSame(execution, view.getExecution()),
                () -> assertNull(view.getStudy()),
                () -> assertNull(view.getReport()),
                () -> assertNull(view.getAddenda()));
    }

    @Test
    @DisplayName("TC09C-13 copies addenda defensively and allows unvalidated values in workspace view")
    void copiesAddendaDefensivelyAndAllowsUnvalidatedValuesInWorkspaceView() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 10, 15, 30);
        Addendum first = new Addendum("ADD-0001", "REP-0001", "p1", now, "First");
        Addendum second = new Addendum("ADD-0002", "REP-0001", "p1", now, "Second");
        List<Addendum> mutableAddenda = new ArrayList<>(List.of(first));

        ReportWorkspaceView copied = new ReportWorkspaceView(null, null, null, mutableAddenda);
        mutableAddenda.add(second);
        ReportWorkspaceView allNull = new ReportWorkspaceView(null, null, null, null);

        assertAll(
                () -> assertEquals(List.of(first), copied.getAddenda()),
                () -> assertThrows(UnsupportedOperationException.class, () -> copied.getAddenda().add(second)),
                () -> assertNull(allNull.getExecution()),
                () -> assertNull(allNull.getStudy()),
                () -> assertNull(allNull.getReport()),
                () -> assertNull(allNull.getAddenda()));
    }
}
