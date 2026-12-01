package es.uclm.esi.iso2.client.configuration.presentation;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;

/**
 * Shared table and button wiring and list layout helper for configuration tabs ({@link ParameterGroupPanel} and
 * {@link SchedulePanel}).
 */
final class ParameterTabSupport {
    private ParameterTabSupport() {
    }

    /**
     * Single selection, grey inactive rows, selection listener, mnemonics N, S, D and the three button actions.
     *
     * @param table the entries table
     * @param btnNew the button to start a new entry
     * @param btnSave the button to save the entry
     * @param btnDeactivate the button to deactivate the selected entry
     * @param onSelect runs when the table selection settles
     * @param onNew runs when the New button is pressed
     * @param onSave runs when the Save button is pressed
     * @param onDeactivate runs when the Deactivate button is pressed
     */
    static void wireControls(JTable table, JButton btnNew, JButton btnSave, JButton btnDeactivate,
            Runnable onSelect, Runnable onNew, Runnable onSave, Runnable onDeactivate) {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class, new ParameterGroupPanel.InactiveGreyRenderer());
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                onSelect.run();
            }
        });
        btnNew.setMnemonic('N');
        btnSave.setMnemonic('S');
        btnDeactivate.setMnemonic('D');
        btnNew.addActionListener(event -> onNew.run());
        btnSave.addActionListener(event -> onSave.run());
        btnDeactivate.addActionListener(event -> onDeactivate.run());
    }

    /**
     * The table in a scroll pane, with the button New below.
     *
     * @param table the entries table
     * @param btnNew the button to start a new entry
     * @return the panel containing the scrolled table and the New button
     */
    static JPanel buildList(JTable table, JButton btnNew) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(380, 220));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        buttons.add(btnNew);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }
}
