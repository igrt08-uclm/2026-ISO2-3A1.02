package es.uclm.esi.iso2.common.reports.domain;

/** Status of a diagnostic report (D64). */
public enum ReportStatus {
    /** The author can still edit the report. */
    DRAFT,
    /** Another physician validated the report, so it never changes again. */
    VALIDATED
}
