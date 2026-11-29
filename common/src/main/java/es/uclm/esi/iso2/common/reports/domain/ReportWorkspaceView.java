package es.uclm.esi.iso2.common.reports.domain;

import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import java.util.List;

/**
 * What the screen shows to work on the report of an execution (UC09): the execution, the images of its study, the
 * report and its addenda. It is built when it is opened and it is not stored.
 */
public class ReportWorkspaceView {
    private final ProcedureExecution execution;
    private final ImagingStudy study;
    private final DiagnosticReport report;
    private final List<Addendum> addenda;

    /**
     * Creates the view.
     *
     * @param execution the performed execution
     * @param study the study of RIS/PACS, {@code null} if it could not be loaded
     * @param report the report of the execution, {@code null} if it has none yet
     * @param addenda the addenda of the report; copied, and a {@code null} list is kept as {@code null}
     */
    public ReportWorkspaceView(ProcedureExecution execution, ImagingStudy study, DiagnosticReport report,
            List<Addendum> addenda) {
        this.execution = execution;
        this.study = study;
        this.report = report;
        this.addenda = addenda == null ? null : List.copyOf(addenda);
    }

    /** Returns the execution. */
    public ProcedureExecution getExecution() {
        return execution;
    }

    /** Returns the study, {@code null} if it could not be loaded. */
    public ImagingStudy getStudy() {
        return study;
    }

    /** Returns the report, {@code null} if there is none. */
    public DiagnosticReport getReport() {
        return report;
    }

    /** Returns the addenda of the report; the list cannot be modified. */
    public List<Addendum> getAddenda() {
        return addenda;
    }
}
