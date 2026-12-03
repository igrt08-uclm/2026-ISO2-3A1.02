package es.uclm.esi.iso2.common.portal.domain;

import java.util.List;

/**
 * A follow-up order of the patient linked to the requester, as the patient portal shows it (UC05, C6 1.3.0): the test
 * type, the recurrence interval and the scheduling needs still open (D73). An order with no open needs has an empty
 * list. It is computed when it is asked for and never saved. The test type name is empty when the catalogue cannot
 * resolve the type.
 */
public class PatientFollowUpView {
    private final String orderId;
    private final String testTypeId;
    private final String testTypeName;
    private final int recurrenceIntervalMonths;
    private final List<PatientFollowUpNeedView> openNeeds;

    /**
     * Creates the view of a follow-up order (UC05).
     *
     * @param orderId identifier of the follow-up order
     * @param testTypeId identifier of the test type
     * @param testTypeName name of the test type, or empty when the catalogue cannot resolve it
     * @param recurrenceIntervalMonths recurrence interval in months
     * @param openNeeds open scheduling needs; may be empty; it is copied defensively
     * @throws NullPointerException if {@code openNeeds} or one of its elements is {@code null}
     */
    public PatientFollowUpView(String orderId, String testTypeId, String testTypeName, int recurrenceIntervalMonths,
            List<PatientFollowUpNeedView> openNeeds) {
        this.orderId = orderId;
        this.testTypeId = testTypeId;
        this.testTypeName = testTypeName;
        this.recurrenceIntervalMonths = recurrenceIntervalMonths;
        this.openNeeds = List.copyOf(openNeeds);
    }

    /**
     * Returns the identifier of the follow-up order (UC05).
     *
     * @return order identifier
     */
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the identifier of the test type (UC05).
     *
     * @return test type identifier
     */
    public String getTestTypeId() {
        return testTypeId;
    }

    /**
     * Returns the name of the test type (UC05).
     *
     * @return test type name, or empty when the catalogue cannot resolve it
     */
    public String getTestTypeName() {
        return testTypeName;
    }

    /**
     * Returns the recurrence interval in months (UC05).
     *
     * @return recurrence interval in months
     */
    public int getRecurrenceIntervalMonths() {
        return recurrenceIntervalMonths;
    }

    /**
     * Returns the unmodifiable list of open scheduling needs, in the order given (UC05).
     *
     * @return unmodifiable list of open scheduling needs
     */
    public List<PatientFollowUpNeedView> getOpenNeeds() {
        return openNeeds;
    }
}
