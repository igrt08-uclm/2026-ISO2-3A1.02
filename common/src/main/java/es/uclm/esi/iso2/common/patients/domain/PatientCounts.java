package es.uclm.esi.iso2.common.patients.domain;

/**
 * The number of active and inactive patients, for the global statistics of UC21. It has totals only, never personal
 * data. It is built when it is read and it is not stored.
 */
public class PatientCounts {
    private final int active;
    private final int inactive;

    /**
     * Creates the counts.
     *
     * @param active the number of active patients
     * @param inactive the number of inactive patients
     */
    public PatientCounts(int active, int inactive) {
        this.active = active;
        this.inactive = inactive;
    }

    /**
     * Returns the number of active patients.
     *
     * @return the number of active patients
     */
    public int getActive() {
        return active;
    }

    /**
     * Returns the number of inactive patients.
     *
     * @return the number of inactive patients
     */
    public int getInactive() {
        return inactive;
    }
}
