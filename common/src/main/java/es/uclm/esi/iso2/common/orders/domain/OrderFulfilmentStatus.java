package es.uclm.esi.iso2.common.orders.domain;

/** The state of an order for the physician who asked for it (UC08, C4 1.2.0). It is computed, never saved. */
public enum OrderFulfilmentStatus {
    /** The need has no appointment booked yet. */
    PENDING_SCHEDULING,
    /** The need has an appointment booked. */
    BOOKED,
    /** The appointment was executed and the report is not validated yet. */
    EXECUTED,
    /** The appointment was executed and the report is validated. */
    REPORT_VALIDATED,
    /** The need was cancelled (for example, the patient was discharged, D-024). */
    CANCELLED
}
