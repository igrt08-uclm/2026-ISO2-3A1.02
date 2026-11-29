package es.uclm.esi.iso2.common.portal.domain;

/** The state of a reschedule request of a patient (UC01, D52): waiting for the admissions staff or already handled. */
public enum RescheduleRequestStatus {
    /** The request was made by the patient and nobody has handled it yet. */
    PENDING,
    /** The admissions staff handled the request. */
    HANDLED
}
