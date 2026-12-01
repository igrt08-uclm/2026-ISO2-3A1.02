package es.uclm.esi.iso2.client.orders.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService;
import es.uclm.esi.iso2.common.configuration.domain.Priority;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.orders.contracts.IClinicalOrderService;
import es.uclm.esi.iso2.common.orders.domain.ClinicalOrder;
import es.uclm.esi.iso2.common.orders.domain.DiagnosticOrder;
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
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.Border;

/**
 * Screen of UC06 (C4, {@code IU_OrderProcedure}): the physician chooses a patient, fills in the form of a diagnostic
 * order and sees the orders that the patient already has. It only talks to the contracts of {@code common}
 * ({@link IClinicalOrderService}, {@link IPatientService} and {@link ISystemParameterService}), never to the server
 * classes. The screen is a {@link JPanel} so that the tests can create it without a display.
 */
public final class IU_OrderProcedure extends JPanel {
    private final transient IClinicalOrderService orderService;
    private final transient ISystemParameterService parameterService;
    private final String requester;
    private final transient OrderScreenSupport support;

    private final JComboBox<OrderScreenSupport.Option> cmbTestType = new JComboBox<>();
    private final JComboBox<OrderScreenSupport.Option> cmbPriority = new JComboBox<>();
    private final JTextField txtIndication = new JTextField(20);
    private final JTextField txtJustification = new JTextField(20);

    private final Map<String, String> testTypeNames = new LinkedHashMap<>();
    private final Map<String, String> priorityNames = new LinkedHashMap<>();
    private final transient Map<JComponent, Border> defaultBorders = new LinkedHashMap<>();

    /**
     * Creates the screen.
     *
     * @param orderService the contract of C4, to place the orders and to read them
     * @param patientService the contract of C3, to search and read the patients
     * @param parameterService the contract of C2, to read the test types and the priorities
     * @param requester the username of the physician who uses the screen
     * @param confirm asks the user a question and returns whether they accept (the tests pass a fake)
     * @param onBack what to do when the user presses <em>Back</em>
     */
    public IU_OrderProcedure(IClinicalOrderService orderService, IPatientService patientService,
            ISystemParameterService parameterService, String requester, Predicate<String> confirm, Runnable onBack) {
        this.orderService = orderService;
        this.parameterService = parameterService;
        this.requester = requester;
        this.support = new OrderScreenSupport(patientService, requester, confirm, onBack,
                "Order a diagnostic procedure", new ScreenCallbacks(), "Date", "Test type", "Priority", "Indication");
        support.installOn(this);
        rememberBorders();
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
     * Shows the form for the patient that is selected: only the active test types and priorities are offered, and
     * the orders that the patient already has are listed.
     *
     * @param testTypes the test types of the catalogue
     * @param priorities the priorities configured in C2
     * @param orders the orders of the patient
     */
    public void displayOrderForm(List<TestType> testTypes, List<Priority> priorities, List<ClinicalOrder> orders) {
        clearErrorBorders();
        cmbTestType.removeAllItems();
        testTypeNames.clear();
        int activeTestTypes = 0;
        for (TestType testType : testTypes) {
            testTypeNames.put(testType.getId(), testType.getName());
            if (testType.isActive()) {
                cmbTestType.addItem(
                        new OrderScreenSupport.Option(testType.getId(), testType.getId() + " · " + testType.getName()));
                activeTestTypes++;
            }
        }
        cmbPriority.removeAllItems();
        priorityNames.clear();
        int activePriorities = 0;
        for (Priority priority : priorities) {
            String display = priority.getId() + " · " + priority.getName();
            priorityNames.put(priority.getId(), display);
            if (priority.isActive()) {
                cmbPriority.addItem(new OrderScreenSupport.Option(priority.getId(), display));
                activePriorities++;
            }
        }
        displayOrders(orders);
        txtIndication.setText("");
        txtJustification.setText("");
        support.setFormEnabled(activeTestTypes > 0 && activePriorities > 0);
        if (activeTestTypes == 0 || activePriorities == 0) {
            showOperationResultError("There are no active test types or priorities to order with.");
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
                    order instanceof DiagnosticOrder diagnostic
                            ? priorityNames.getOrDefault(diagnostic.getPriorityId(), diagnostic.getPriorityId())
                            : "",
                    order.getIndication());
        }
    }

    /** Validates the form, places the order and, when the server accepts it, shows it in the table. */
    public void onSubmitOrder() {
        if (support.isDenied()) {
            return;
        }
        clearErrorBorders();
        List<FormError> errors = validateForm();
        if (!errors.isEmpty()) {
            markErrorFields(errors);
            showValidationErrors(errors.stream().map(FormError::message).toList());
            return;
        }
        Patient patient = support.getSelectedPatient();
        DiagnosticOrder sent = new DiagnosticOrder(null, patient.getPatientId(),
                ((OrderScreenSupport.Option) cmbTestType.getSelectedItem()).id(), requester,
                txtIndication.getText().trim(), txtJustification.getText().trim(), null,
                ((OrderScreenSupport.Option) cmbPriority.getSelectedItem()).id());
        try {
            DiagnosticOrder created = orderService.orderDiagnosticProcedure(requester, sent);
            clearErrorBorders();
            showOperationResultSuccess("Order " + created.getOrderId() + " created.");
            txtIndication.setText("");
            txtJustification.setText("");
            try {
                displayOrders(orderService.getOrdersOfPatient(requester, patient.getPatientId()));
            } catch (RuntimeException exception) {
                showOperationResultError("The orders could not be read: " + exception.getMessage());
            }
        } catch (ValidationException validationException) {
            showValidationErrors(validationException.getErrors());
        } catch (AccessDeniedException deniedException) {
            support.handleDenied();
        } catch (RuntimeException exception) {
            showOperationResultError("The order could not be created: " + exception.getMessage());
        }
    }

    /** The errors of the form, each one with the field that has to be marked (or {@code null}). */
    private List<FormError> validateForm() {
        List<FormError> errors = new ArrayList<>();
        if (support.getSelectedPatient() == null) {
            errors.add(new FormError("Select a patient before placing an order.", null));
        }
        if (cmbTestType.getSelectedItem() == null) {
            errors.add(new FormError("The test type is required", cmbTestType));
        }
        if (cmbPriority.getSelectedItem() == null) {
            errors.add(new FormError("The priority is required", cmbPriority));
        }
        if (txtIndication.getText().isBlank()) {
            errors.add(new FormError("The clinical indication is required", txtIndication));
        }
        if (txtJustification.getText().isBlank()) {
            errors.add(new FormError("The justification is required", txtJustification));
        }
        return errors;
    }

    /**
     * Remembers the border of each field of the form, so that the red border of an error can be removed later.
     */
    private void rememberBorders() {
        for (JComponent field : List.of(cmbTestType, cmbPriority, txtIndication, txtJustification)) {
            defaultBorders.put(field, field.getBorder());
        }
    }

    /**
     * Marks with a red border the fields of the errors of the client (Q6, answer of Testing).
     *
     * @param errors the errors of the form
     */
    private void markErrorFields(List<FormError> errors) {
        for (FormError error : errors) {
            if (error.field() != null) {
                error.field().setBorder(BorderFactory.createLineBorder(OrderScreenSupport.ERROR_COLOR));
            }
        }
    }

    /** Removes the red border of the fields, when the form is reloaded, after a success or before validating again. */
    private void clearErrorBorders() {
        for (Map.Entry<JComponent, Border> entry : defaultBorders.entrySet()) {
            entry.getKey().setBorder(entry.getValue());
        }
    }

    /** One error of the form: the message for the user and the field to mark, if any. */
    private record FormError(String message, JComponent field) {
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
     * Adds a label and its field to the form, with the Alt key of the label (Q10).
     *
     * @param form the panel of the form
     * @param constraints the position of the label and the field
     * @param text the text of the label
     * @param field the field that the label describes
     * @param mnemonic the letter of the key that focuses the field, with Alt
     */
    private void addField(JPanel form, GridBagConstraints constraints, String text, Component field, char mnemonic) {
        constraints.gridx = 0;
        JLabel label = new JLabel(text);
        label.setLabelFor(field);
        label.setDisplayedMnemonic(mnemonic);
        form.add(label, constraints);
        constraints.gridx = 1;
        form.add(field, constraints);
    }

    /** Connects the shared order screen support with the diagnostic procedure form. */
    private final class ScreenCallbacks implements OrderScreenSupport.Callbacks {
        @Override
        public void addFormFields(JPanel form, GridBagConstraints constraints) {
            constraints.gridx = 0;
            constraints.gridy = 0;
            addField(form, constraints, "Test type", cmbTestType, 'T');
            constraints.gridy++;
            addField(form, constraints, "Priority", cmbPriority, 'R');
            constraints.gridy++;
            addField(form, constraints, "Clinical indication", txtIndication, 'C');
            constraints.gridy++;
            addField(form, constraints, "Justification", txtJustification, 'J');
        }

        @Override
        public void setFormFieldsEnabled(boolean enabled) {
            cmbTestType.setEnabled(enabled);
            cmbPriority.setEnabled(enabled);
            txtIndication.setEnabled(enabled);
            txtJustification.setEnabled(enabled);
        }

        @Override
        public void clearForm() {
            txtIndication.setText("");
            txtJustification.setText("");
            clearErrorBorders();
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
            List<Priority> priorities = support.readParameters(
                    () -> parameterService.getPriorities(requester), "The priorities could not be read: ");
            if (priorities == null) {
                return;
            }
            List<ClinicalOrder> orders = orderService.getOrdersOfPatient(requester, patient.getPatientId());
            support.setSelectedPatient(patient);
            displayOrderForm(testTypes, priorities, orders);
        }

        @Override
        public void onSubmitOrder() {
            IU_OrderProcedure.this.onSubmitOrder();
        }
    }
}
