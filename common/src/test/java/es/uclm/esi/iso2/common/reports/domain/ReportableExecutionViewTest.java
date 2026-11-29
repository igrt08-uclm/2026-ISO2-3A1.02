package es.uclm.esi.iso2.common.reports.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the UC09 reportable execution list row view. */
class ReportableExecutionViewTest {
    @Test
    @DisplayName("TC09C-06 exposes reportable execution view with and without report")
    void exposesReportableExecutionViewWithAndWithoutReport() {
        LocalDateTime executedAt = LocalDateTime.of(2026, 11, 29, 8, 0, 0);
        ProcedureExecution execution = new ProcedureExecution("EXE-0001", "A1", "P1", "T1", "p1", executedAt,
                true, true, true, "", "", false, "");
        DiagnosticReport report = new DiagnosticReport("REP-0001", "EXE-0001", "P1", "p1", executedAt,
                "Findings", "Impression", List.of(), ReportStatus.DRAFT, null, null);

        ReportableExecutionView withReport = new ReportableExecutionView(execution, "Patient One", "CT Chest", report);
        ReportableExecutionView withoutReport = new ReportableExecutionView(execution, "Patient One", "CT Chest", null);

        assertAll(
                () -> assertSame(execution, withReport.getExecution()),
                () -> assertEquals("Patient One", withReport.getPatientName()),
                () -> assertEquals("CT Chest", withReport.getTestTypeName()),
                () -> assertSame(report, withReport.getReport()),
                () -> assertSame(execution, withoutReport.getExecution()),
                () -> assertEquals("Patient One", withoutReport.getPatientName()),
                () -> assertEquals("CT Chest", withoutReport.getTestTypeName()),
                () -> assertNull(withoutReport.getReport()));
    }

    @Test
    @DisplayName("TC09C-83 accepts unvalidated values in reportable execution view constructor")
    void acceptsUnvalidatedValuesInReportableExecutionViewConstructor() {
        ReportableExecutionView view = new ReportableExecutionView(null, null, null, null);

        assertAll(
                () -> assertNull(view.getExecution()),
                () -> assertNull(view.getPatientName()),
                () -> assertNull(view.getTestTypeName()),
                () -> assertNull(view.getReport()));
    }
}
