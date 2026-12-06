package es.uclm.esi.iso2.client.orders.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.patients.contracts.IPatientService;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/**
 * Shared presentation support for the order screens ({@link IU_OrderProcedure} and {@link IU_OrderFollowUp}): manages
 * the patient search and selection panel, the orders table, the status messages, the permission-denied state and the
 * unsaved-changes confirmation.
 */
final class OrderScreenSupport {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color OK_COLOR = new Color(0, 128, 0);
    static final Color ERROR_COLOR = new Color(180, 0, 0);
    private static final String DENIED_MESSAGE = "You do not have permission to order procedures.";

    private final IPatientService patientService;
    private final String requester;
    private final Predicate<String> confirm;
    private final Runnable onBack;
    private final String title;
    private final Callbacks callbacks;

    final JTextField txtSearch = new JTextField(18);
    private final DefaultTableModel patientModel = readOnlyModel("Identifier", "Full name", "Date of birth");
    final JTable patientTable = new JTable(patientModel);
    private final JLabel lblPatientsFound = new JLabel(" ");
    private final JButton btnSearch = new JButton("Search");
    final JButton btnPlaceOrder = new JButton("Place order");

    private final DefaultTableModel orderModel;
    final JTable orderTable;
    private final JLabel lblStatus = new JLabel(" ");

    private Patient selectedPatient;
    private boolean denied;
    private int lastPatientRow = -1;

    /**
     * Hooks that each order screen provides for its own form fields and patient loading.
     */
    interface Callbacks {
        /** Adds the screen-specific form fields to the form panel. */
        void addFormFields(JPanel form, GridBagConstraints constraints);

        /** Enables or disables the screen-specific form fields. */
        void setFormFieldsEnabled(boolean enabled);

        /** Clears the screen-specific form inputs and any error markers. */
        void clearForm();

        /** Returns {@code true} when the form has unsaved text entered by the user. */
        boolean hasUnsavedInput();

        /** Reads the data needed for an active patient and fills the order form. */
        void loadPatientData(Patient patient) throws AccessDeniedException, ValidationException;

        /** Validates and submits the order from the screen-specific form. */
        void onSubmitOrder();
    }

    /**
     * Operation that reads a parameter list from the server.
     *
     * @param <T> the parameter type
     */
    @FunctionalInterface
    interface ParameterReader<T> {
        /** Reads the parameter list from the server. */
        List<T> read() throws AccessDeniedException;
    }

    /**
     * Creates the shared support for an order screen.
     *
     * @param patientService the contract of C3, to search and read the patients
     * @param requester the username of the physician who uses the screen
     * @param confirm asks the user a question and returns whether they accept
     * @param onBack what to do when the user presses <em>Back</em>
     * @param title the title shown in the header of the screen
     * @param callbacks the screen-specific callbacks for the form and patient loading
     * @param orderColumns the column names of the orders table
     */
    OrderScreenSupport(IPatientService patientService, String requester, Predicate<String> confirm, Runnable onBack,
            String title, Callbacks callbacks, String... orderColumns) {
        this.patientService = patientService;
        this.requester = requester;
        this.confirm = confirm;
        this.onBack = onBack;
        this.title = title;
        this.callbacks = callbacks;
        this.orderModel = readOnlyModel(orderColumns);
        this.orderTable = new JTable(orderModel);
    }

    /**
     * Builds the header, body and footer inside the given screen panel.
     *
     * @param screen the panel of the order screen
     */
    void installOn(JPanel screen) {
        screen.setLayout(new BorderLayout(8, 8));
        screen.add(buildHeader(), BorderLayout.NORTH);
        screen.add(buildBody(), BorderLayout.CENTER);
        screen.add(buildFooter(), BorderLayout.SOUTH);
    }

    /** A table model whose cells cannot be edited; shared by the order screens of C4. */
    static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        header.add(new JLabel(title));
        return header;
    }

    private JSplitPane buildBody() {
        JPanel left = new JPanel(new BorderLayout(4, 4));
        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        btnSearch.setMnemonic('H');
        searchRow.add(new JLabel("Search"));
        searchRow.add(txtSearch);
        searchRow.add(btnSearch);
        txtSearch.addActionListener(event -> onSearch());
        btnSearch.addActionListener(event -> onSearch());
        left.add(searchRow, BorderLayout.NORTH);
        patientTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        patientTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                selectedRowChanged();
            }
        });
        left.add(new JScrollPane(patientTable), BorderLayout.CENTER);
        JPanel leftFooter = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        leftFooter.add(lblPatientsFound);
        left.add(leftFooter, BorderLayout.SOUTH);

        JPanel right = new JPanel(new BorderLayout(4, 4));
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(3, 4, 3, 4);
        constraints.anchor = GridBagConstraints.WEST;
        callbacks.addFormFields(form, constraints);
        constraints.gridx = 1;
        constraints.gridy = 4;
        btnPlaceOrder.setMnemonic('P');
        btnPlaceOrder.addActionListener(event -> callbacks.onSubmitOrder());
        form.add(btnPlaceOrder, constraints);
        right.add(form, BorderLayout.NORTH);

        JPanel orders = new JPanel(new BorderLayout(4, 4));
        orders.add(new JLabel("Orders of the selected patient"), BorderLayout.NORTH);
        orders.add(new JScrollPane(orderTable), BorderLayout.CENTER);
        right.add(orders, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.45);
        setFormEnabled(false);
        return split;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(4, 4));
        footer.add(lblStatus, BorderLayout.CENTER);
        JPanel back = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        JButton btnBack = new JButton("Back");
        btnBack.setMnemonic('B');
        btnBack.addActionListener(event -> onBackRequested());
        back.add(btnBack);
        footer.add(back, BorderLayout.EAST);
        return footer;
    }

    /** Searches the patients with the text of the box; an empty text lists all of them. */
    void onSearch() {
        if (denied) {
            return;
        }
        try {
            List<Patient> found = patientService.searchPatients(requester, txtSearch.getText().trim());
            displayPatients(found);
            lblStatus.setText(" ");
        } catch (AccessDeniedException deniedException) {
            handleDenied();
        } catch (RuntimeException exception) {
            showOperationResultError("The patients could not be read: " + exception.getMessage());
        }
    }

    /**
     * Shows the patients in the table.
     *
     * @param patients the patients to show
     */
    void displayPatients(List<Patient> patients) {
        clearSelection();
        patientModel.setRowCount(0);
        for (Patient patient : patients) {
            patientModel.addRow(new Object[] { patient.getIdentifier(), patient.getFullName(),
                    formatDate(patient.getDateOfBirth()) });
        }
        lblPatientsFound.setText(patients.size() == 1 ? "1 patient found." : patients.size() + " patients found.");
        patientTable.clearSelection();
        lastPatientRow = -1;
    }

    private void selectedRowChanged() {
        int row = patientTable.getSelectedRow();
        if (row < 0 || row == lastPatientRow) {
            return;
        }
        if (hasUnsavedChanges() && !confirm.test("Discard the unsaved changes?")) {
            patientTable.getSelectionModel().setSelectionInterval(lastPatientRow, lastPatientRow);
            return;
        }
        lastPatientRow = row;
        onSelectPatient((String) patientModel.getValueAt(row, 0));
    }

    /**
     * Reads the patient and, when it is active, loads the form and its orders.
     *
     * @param identifier the health card number of the patient that the table shows
     */
    void onSelectPatient(String identifier) {
        if (denied) {
            return;
        }
        Patient patient;
        try {
            patient = findPatient(identifier);
        } catch (AccessDeniedException deniedException) {
            clearSelection();
            handleDenied();
            return;
        } catch (RuntimeException exception) {
            clearFailedSelection();
            showOperationResultError("The patient could not be read: " + exception.getMessage());
            return;
        }
        if (patient == null) {
            clearSelection();
            showOperationResultError("There is no patient with the identifier " + identifier);
            return;
        }
        if (!patient.isActive()) {
            clearSelection();
            selectedPatient = patient;
            showPatientInactive(patient);
            return;
        }
        try {
            callbacks.loadPatientData(patient);
        } catch (AccessDeniedException deniedException) {
            clearSelection();
            handleDenied();
        } catch (ValidationException validationException) {
            clearFailedSelection();
            showValidationErrors(validationException.getErrors());
        } catch (RuntimeException exception) {
            clearFailedSelection();
            showOperationResultError("The orders could not be read: " + exception.getMessage());
        }
    }

    /**
     * Reads a parameter list from C2; if reading fails, it clears the selection, shows the message and returns
     * {@code null} so the caller stops.
     *
     * @param <T> the parameter type
     * @param reader the call that reads the parameters
     * @param failurePrefix the start of the error message if the read fails
     * @return the parameter list, or {@code null} when reading fails
     * @throws AccessDeniedException when the user does not have permission
     */
    <T> List<T> readParameters(ParameterReader<T> reader, String failurePrefix) throws AccessDeniedException {
        try {
            return reader.read();
        } catch (RuntimeException exception) {
            clearFailedSelection();
            showOperationResultError(failurePrefix + exception.getMessage());
            return null;
        }
    }

    /**
     * Clears the selection and also deselects the row so a click on the same patient reads it again after a failed
     * read.
     */
    private void clearFailedSelection() {
        clearSelection();
        patientTable.clearSelection();
        lastPatientRow = -1;
    }

    /**
     * Clears the selected patient, orders and form so nothing of a previous patient stays on the screen or can be
     * sent with the next order.
     */
    private void clearSelection() {
        selectedPatient = null;
        orderModel.setRowCount(0);
        callbacks.clearForm();
        setFormEnabled(false);
    }

    /**
     * Finds a patient by health card number. {@link AccessDeniedException} of C3 is not caught here so the denial is
     * handled in one place and its message is not overwritten by {@code "There is no patient with the identifier ..."}.
     *
     * @param identifier the health card number to look up
     * @return the matching patient, or {@code null} if none matches
     * @throws AccessDeniedException when C3 denies access
     */
    private Patient findPatient(String identifier) throws AccessDeniedException {
        for (Patient patient : patientService.searchPatients(requester, identifier)) {
            if (identifier.equals(patient.getIdentifier())) {
                return patient;
            }
        }
        return null;
    }

    void clearOrderRows() {
        orderModel.setRowCount(0);
    }

    void addOrderRow(Object... row) {
        orderModel.addRow(row);
    }

    static String formatDate(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    /**
     * Explains that the patient is not active and does not allow ordering.
     *
     * @param patient the patient that is not active
     */
    void showPatientInactive(Patient patient) {
        orderModel.setRowCount(0);
        setFormEnabled(false);
        showOperationResultError(
                "The patient " + patient.getPatientId() + " is not active, so no order can be placed.");
    }

    /**
     * Shows every error, together and in red.
     *
     * @param errors the messages to show
     */
    void showValidationErrors(List<String> errors) {
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText(errors.size() == 1 ? "⚠ " + errors.get(0) : "⚠ " + String.join(" ", errors));
    }

    /**
     * Shows a message of success in green.
     *
     * @param message the message
     */
    void showOperationResultSuccess(String message) {
        lblStatus.setForeground(OK_COLOR);
        lblStatus.setText(message);
    }

    /**
     * Shows a message of error in red.
     *
     * @param message the message
     */
    void showOperationResultError(String message) {
        lblStatus.setForeground(ERROR_COLOR);
        lblStatus.setText("⚠ " + message);
    }

    void clearStatus() {
        lblStatus.setText(" ");
    }

    /** Disables the screen inputs when access is denied and leaves only <em>Back</em> enabled. */
    void handleDenied() {
        denied = true;
        setFormEnabled(false);
        patientTable.setEnabled(false);
        txtSearch.setEnabled(false);
        btnSearch.setEnabled(false);
        showOperationResultError(DENIED_MESSAGE);
    }

    private void onBackRequested() {
        if (hasUnsavedChanges() && !confirm.test("Discard the unsaved changes?")) {
            return;
        }
        onBack.run();
    }

    private boolean hasUnsavedChanges() {
        return selectedPatient != null && callbacks.hasUnsavedInput();
    }

    void setFormEnabled(boolean enabled) {
        callbacks.setFormFieldsEnabled(enabled);
        btnPlaceOrder.setEnabled(enabled);
    }

    boolean isDenied() {
        return denied;
    }

    Patient getSelectedPatient() {
        return selectedPatient;
    }

    void setSelectedPatient(Patient selectedPatient) {
        this.selectedPatient = selectedPatient;
    }

    String getStatusMessage() {
        return lblStatus.getText();
    }

    /** One item of a list: the id that the service expects and the text that the user reads. */
    static final class Option {
        private final String id;
        private final String label;

        Option(String id, String label) {
            this.id = id;
            this.label = label;
        }

        String id() {
            return id;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
