package es.uclm.esi.iso2.common.orders.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One scheduling need of an order of the physician, with its state, for the screen "My Orders & Schedules" (UC08,
 * C4 1.2.0). It is a view: it is computed when it is asked for and it is never saved.
 */
public class OrderTrackingEntry {
    private final String orderId;
    private final String needId;
    private final String patientId;
    private final String patientName;
    private final String testTypeId;
    private final String testTypeName;
    private final LocalDate creationDate;
    private final LocalDate dueDate;
    private final OrderFulfilmentStatus status;
    private final LocalDateTime appointmentStart;

    /**
     * Creates the view.
     *
     * @param orderId the id of the order
     * @param needId the id of the scheduling need
     * @param patientId the internal id of the patient
     * @param patientName the full name of the patient
     * @param testTypeId the id of the test type
     * @param testTypeName the name of the test type
     * @param creationDate the date on which the order was created
     * @param dueDate the due date of the need
     * @param status the state of the need
     * @param appointmentStart the start of the appointment, or {@code null} when there is none
     */
    public OrderTrackingEntry(String orderId, String needId, String patientId, String patientName, String testTypeId,
            String testTypeName, LocalDate creationDate, LocalDate dueDate, OrderFulfilmentStatus status,
            LocalDateTime appointmentStart) {
        this.orderId = orderId;
        this.needId = needId;
        this.patientId = patientId;
        this.patientName = patientName;
        this.testTypeId = testTypeId;
        this.testTypeName = testTypeName;
        this.creationDate = creationDate;
        this.dueDate = dueDate;
        this.status = status;
        this.appointmentStart = appointmentStart;
    }

    /** Returns the id of the order. */
    public String getOrderId() {
        return orderId;
    }

    /** Returns the id of the scheduling need. */
    public String getNeedId() {
        return needId;
    }

    /** Returns the internal id of the patient. */
    public String getPatientId() {
        return patientId;
    }

    /** Returns the full name of the patient. */
    public String getPatientName() {
        return patientName;
    }

    /** Returns the id of the test type. */
    public String getTestTypeId() {
        return testTypeId;
    }

    /** Returns the name of the test type. */
    public String getTestTypeName() {
        return testTypeName;
    }

    /** Returns the date on which the order was created. */
    public LocalDate getCreationDate() {
        return creationDate;
    }

    /** Returns the due date of the need. */
    public LocalDate getDueDate() {
        return dueDate;
    }

    /** Returns the state of the need. */
    public OrderFulfilmentStatus getStatus() {
        return status;
    }

    /** Returns the start of the appointment, or {@code null} when there is none. */
    public LocalDateTime getAppointmentStart() {
        return appointmentStart;
    }
}
