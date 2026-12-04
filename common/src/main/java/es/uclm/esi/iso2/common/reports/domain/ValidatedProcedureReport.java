package es.uclm.esi.iso2.common.reports.domain;

import java.util.List;

/**
 * The validated report of a performed procedure with its addenda, as the patient portal shows it (UC03). It is built
 * when the report is read and it is not stored.
 */
public class ValidatedProcedureReport {
    private final DiagnosticReport report;
    private final List<Addendum> addenda;

    /**
     * Creates the view.
     *
     * @param report the validated report
     * @param addenda the addenda of the report, oldest first
     */
    public ValidatedProcedureReport(DiagnosticReport report, List<Addendum> addenda) {
        this.report = report;
        this.addenda = List.copyOf(addenda);
    }

    /**
     * Returns the validated report.
     *
     * @return the report
     */
    public DiagnosticReport getReport() {
        return report;
    }

    /**
     * Returns the addenda of the report, oldest first; the list cannot be changed.
     *
     * @return the addenda
     */
    public List<Addendum> getAddenda() {
        return addenda;
    }
}
