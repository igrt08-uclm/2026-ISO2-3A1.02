package es.uclm.esi.iso2.common.patients.domain;

import java.util.List;

/**
 * The result of discharging a patient (UC12): the deactivated patient record together with the identifiers of the
 * scheduled appointments, waitlist entries and pending scheduling needs cancelled during the discharge.
 */
public class DischargeResult {
    private final Patient patient;
    private final List<String> cancelledAppointmentIds;
    private final List<String> removedWaitlistEntryIds;
    private final List<String> cancelledNeedIds;

    /**
     * Creates the discharge result (UC12).
     *
     * @param patient the deactivated patient record
     * @param cancelledAppointmentIds the identifiers of the cancelled appointments; {@code null} is stored as an empty
     *        list
     * @param removedWaitlistEntryIds the identifiers of the removed waitlist entries; {@code null} is stored as an
     *        empty list
     * @param cancelledNeedIds the identifiers of the cancelled scheduling needs; {@code null} is stored as an empty
     *        list
     */
    public DischargeResult(Patient patient, List<String> cancelledAppointmentIds, List<String> removedWaitlistEntryIds,
            List<String> cancelledNeedIds) {
        this.patient = patient;
        this.cancelledAppointmentIds = cancelledAppointmentIds == null ? List.of()
                : List.copyOf(cancelledAppointmentIds);
        this.removedWaitlistEntryIds = removedWaitlistEntryIds == null ? List.of()
                : List.copyOf(removedWaitlistEntryIds);
        this.cancelledNeedIds = cancelledNeedIds == null ? List.of() : List.copyOf(cancelledNeedIds);
    }

    /** Returns the deactivated patient record (UC12). */
    public Patient getPatient() {
        return patient;
    }

    /** Returns the identifiers of the cancelled appointments as an unmodifiable list (UC12). */
    public List<String> getCancelledAppointmentIds() {
        return cancelledAppointmentIds;
    }

    /** Returns the identifiers of the removed waitlist entries as an unmodifiable list (UC12). */
    public List<String> getRemovedWaitlistEntryIds() {
        return removedWaitlistEntryIds;
    }

    /** Returns the identifiers of the cancelled scheduling needs as an unmodifiable list (UC12). */
    public List<String> getCancelledNeedIds() {
        return cancelledNeedIds;
    }
}
