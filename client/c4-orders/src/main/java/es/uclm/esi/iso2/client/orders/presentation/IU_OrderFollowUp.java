package es.uclm.esi.iso2.client.orders.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.contracts.IClinicalOrderService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.FollowUpOrder;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/**
 * Screen of UC07 (C4, {@code IU_OrderFollowUp}): the physician chooses a patient, fills in the form of a periodic
 * follow-up order —test type eligible for follow-up, clinical indication, justification and recurrence
 * interval— and sees the orders that the patient already has. It only talks to the contracts of {@code common}
 * ({@link IClinicalOrderService}, {@link IPatientService} and {@link ISystemParameterService}), never to the server
 * classes. The screen is a {@link JPanel} so that the tests can create it without a display.
 */
public final class IU_OrderFollowUp extends JPanel {
    private final transient IClinicalOrderService orderService;
    private final transient ISystemParameterService parameterService;
    private final String requester;
    private final transient OrderScreenSupport support;

    private final JComboBox<OrderScreenSupport.Option> cmbTestType = new JComboBox<>();
    /** From 0 to 12 months, so that a 0 can be chosen and the screen shows the reason why it is not valid. */
    private final JSpinner spnInterval = new JSpinner(new SpinnerNumberModel(6, 0, 12, 1));
    private final JTextField txtIndication = new JTextField(20);
    private final JTextField txtJustification = new JTextField(20);

    private final Map<String, String> testTypeNames = new LinkedHashMap<>();

    /**
     * Creates the screen.
     *
     * @param orderService the contract of C4, to place the follow-up orders and to read them
     * @param patientService the contract of C3, to search and read the patients
     * @param parameterService the contract of C2, to read the test types
     * @param requester the username of the physician who uses the screen
     * @param confirm asks the user a question and returns whether they accept (the tests pass a fake)
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_OrderFollowUp(IClinicalOrderService orderService, IPatientService patientService,
            ISystemParameterService parameterService, String requester, Predicate<String> confirm, Runnable onBack) {
        this.orderService = orderService;
        this.parameterService = parameterService;
        this.requester = requester;
        this.support = new OrderScreenSupport(patientService, requester, confirm, onBack,
                "Order a periodic follow-up procedure", new ScreenCallbacks(),
                "Date", "Test type", "Interval (months)", "Indication");
        support.installOn(this);
        onSearch();
    }

    /** Searches the patients with the text of the box; an empty text lists all of them. */
    public void onSearch() {
        support.onSearch();
    }

    /**
     * Shows the patients in the table.
     *
     * @param patients the patients to show
     */
    public void displayPatients(List<Patient> patients) {
        support.displayPatients(patients);
    }

    /**
     * Reads the patient and, when it is active, loads the form and its orders.
     *
     * @param identifier the health card number of the patient that the table shows
     */
    public void onSelectPatient(String identifier) {
        support.onSelectPatient(identifier);
    }

    /**
     * Shows the form for the patient that is selected: only the active test types eligible for follow-up are
     * offered, and the orders that the patient already has are listed.
     *
     * @param testTypes the test types of the catalogue
     * @param orders the orders of the patient
     */
    public void displayOrderForm(List<TestType> testTypes, List<ClinicalOrder> orders) {
        cmbTestType.removeAllItems();
        testTypeNames.clear();
        int eligible = 0;
        for (TestType testType : testTypes) {
            testTypeNames.put(testType.getId(), testType.getName());
            if (testType.isActive() && testType.isFollowUpEligible()) {
                cmbTestType.addItem(
                        new OrderScreenSupport.Option(testType.getId(), testType.getId() + " · " + testType.getName()));
                eligible++;
            }
        }
        displayOrders(orders);
        txtIndication.setText("");
        txtJustification.setText("");
        spnInterval.setValue(6);
        support.setFormEnabled(eligible > 0);
        if (eligible == 0) {
            showOperationResultError("There is no active test type eligible for follow-up.");
        } else {
            support.clearStatus();
            txtIndication.requestFocusInWindow();
        }
    }

    /**
     * Fills the table of orders of the selected patient.
     *
     * @param orders the orders to show
     */
    public void displayOrders(List<ClinicalOrder> orders) {
        support.clearOrderRows();
        for (ClinicalOrder order : orders) {
            support.addOrderRow(
                    OrderScreenSupport.formatDate(order.getCreationDate()),
                    testTypeNames.getOrDefault(order.getTestTypeId(), order.getTestTypeId()),
                    order instanceof FollowUpOrder followUp ? followUp.getRecurrenceIntervalMonths() : "",
                    order.getIndication());
        }
    }

    /** Validates the form, places the follow-up order and, when the server accepts it, shows it in the table. */
    public void onSubmitOrder() {
        if (support.isDenied()) {
            return;
        }
        List<String> errors = validateForm();
        if (!errors.isEmpty()) {
            showValidationErrors(errors);
            return;
        }
        Patient patient = support.getSelectedPatient();
        FollowUpOrder sent = new FollowUpOrder(null, patient.getPatientId(),
                ((OrderScreenSupport.Option) cmbTestType.getSelectedItem()).id(), requester,
                txtIndication.getText().trim(), txtJustification.getText().trim(), null,
                (Integer) spnInterval.getValue());
        try {
            FollowUpOrder created = orderService.orderFollowUp(requester, sent);
            showOperationResultSuccess("Order " + created.getOrderId() + " created.");
            txtIndication.setText("");
            txtJustification.setText("");
            spnInterval.setValue(6);
            displayOrders(orderService.getOrdersOfPatient(requester, patient.getPatientId()));
        } catch (ValidationException validationException) {
            showValidationErrors(validationException.getErrors());
        } catch (AccessDeniedException deniedException) {
            support.handleDenied();
        } catch (RuntimeException exception) {
            showOperationResultError("The order could not be created: " + exception.getMessage());
        }
    }

    private List<String> validateForm() {
        List<String> errors = new ArrayList<>();
        if (support.getSelectedPatient() == null) {
            errors.add("Select a patient before placing an order.");
        }
        if (cmbTestType.getSelectedItem() == null) {
            errors.add("The test type is required");
        }
        if ((Integer) spnInterval.getValue() <= 0) {
            errors.add("The recurrence interval must be a positive number of months");
        }
        if (txtIndication.getText().isBlank()) {
            errors.add("The clinical indication is required");
        }
        if (txtJustification.getText().isBlank()) {
            errors.add("The justification is required");
        }
        return errors;
    }

    /** The patients table (for the tests). */
    public JTable getPatientsTable() {
        return support.patientTable;
    }

    /** The orders table (for the tests). */
    public JTable getOrdersTable() {
        return support.orderTable;
    }

    /** The search box (for the tests). */
    public JTextField getSearchField() {
        return support.txtSearch;
    }

    /** The box of the recurrence interval (for the tests). */
    public JSpinner getIntervalSpinner() {
        return spnInterval;
    }

    /** The button <em>Place order</em> (for the tests). */
    public JButton getPlaceOrderButton() {
        return support.btnPlaceOrder;
    }

    /** The text of the message area (for the tests). */
    public String getStatusMessage() {
        return support.getStatusMessage();
    }

    /** The patient that is selected, or {@code null} (for the tests). */
    public Patient getSelectedPatient() {
        return support.getSelectedPatient();
    }

    /**
     * Explains that the patient is not active and does not allow ordering.
     *
     * @param patient the patient that is not active
     */
    public void showPatientInactive(Patient patient) {
        support.showPatientInactive(patient);
    }

    /**
     * Shows every error, together and in red.
     *
     * @param errors the messages to show
     */
    public void showValidationErrors(List<String> errors) {
        support.showValidationErrors(errors);
    }

    /**
     * Shows a message of success in green.
     *
     * @param message the message
     */
    public void showOperationResultSuccess(String message) {
        support.showOperationResultSuccess(message);
    }

    /**
     * Shows a message of error in red.
     *
     * @param message the message
     */
    public void showOperationResultError(String message) {
        support.showOperationResultError(message);
    }

    private void addField(JPanel form, GridBagConstraints constraints, int row, String label, Component field) {
        constraints.gridx = 0;
        constraints.gridy = row;
        form.add(new JLabel(label), constraints);
        constraints.gridx = 1;
        form.add(field, constraints);
    }

    /** Connects the shared order screen support with the follow-up order form. */
    private final class ScreenCallbacks implements OrderScreenSupport.Callbacks {
        @Override
        public void addFormFields(JPanel form, GridBagConstraints constraints) {
            addField(form, constraints, 0, "Test type", cmbTestType);
            addField(form, constraints, 1, "Interval (months)", spnInterval);
            addField(form, constraints, 2, "Clinical indication", txtIndication);
            addField(form, constraints, 3, "Justification", txtJustification);
        }

        @Override
        public void setFormFieldsEnabled(boolean enabled) {
            cmbTestType.setEnabled(enabled);
            spnInterval.setEnabled(enabled);
            txtIndication.setEnabled(enabled);
            txtJustification.setEnabled(enabled);
        }

        @Override
        public void clearForm() {
            txtIndication.setText("");
            txtJustification.setText("");
        }

        @Override
        public boolean hasUnsavedInput() {
            return !txtIndication.getText().isBlank() || !txtJustification.getText().isBlank();
        }

        @Override
        public void loadPatientData(Patient patient) throws AccessDeniedException, ValidationException {
            List<TestType> testTypes = support.readParameters(
                    () -> parameterService.getTestTypes(requester), "The test types could not be read: ");
            if (testTypes == null) {
                return;
            }
            List<ClinicalOrder> orders = orderService.getOrdersOfPatient(requester, patient.getPatientId());
            support.setSelectedPatient(patient);
            displayOrderForm(testTypes, orders);
        }

        @Override
        public void onSubmitOrder() {
            IU_OrderFollowUp.this.onSubmitOrder();
        }
    }
}
