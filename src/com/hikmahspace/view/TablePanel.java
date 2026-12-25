package com.hikmahspace.view;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;

/**
 * Reusable list screen: search bar, archive toggle, table, and a row of buttons.
 * Used for Rooms, Bookings and Equipment. Column 0 must hold the row's ID.
 * When the archive is shown, the "Delete" button becomes "Restore" and other buttons are disabled.
 */
public class TablePanel extends JPanel {

    private final JTextField searchField = new JTextField(20);
    private final JCheckBox archiveBox = new JCheckBox("Show archive (deleted)");
    private final Map<String, JButton> buttons = new LinkedHashMap<>();
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JLabel countLabel = new JLabel(" ");

    public TablePanel(String searchHint, String[] columns, String... buttonLabels) {
        super(new BorderLayout(5, 5));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        searchField.putClientProperty("JTextField.placeholderText", "Type to filter...");
        searchField.putClientProperty("JTextField.showClearButton", true);
        searchField.setToolTipText("Results update as you type (Ctrl+F)");
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(26);
        table.removeColumn(table.getColumnModel().getColumn(0)); // the ID stays in the model for getSelectedId()
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                JButton edit = buttons.get("Edit");
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0 && edit != null && edit.isEnabled()) {
                    edit.doClick(); // double-click a row to edit it
                }
            }
        });
        bindKey(table, JComponent.WHEN_FOCUSED, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), () -> { click("Delete"); click("Cancel booking"); });
        bindKey(table, JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), () -> click("Edit"));
        int menuKey = java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        // WHEN_IN_FOCUSED_WINDOW only fires for the panel that is showing, i.e. the open tab
        bindKey(this, JComponent.WHEN_IN_FOCUSED_WINDOW, KeyStroke.getKeyStroke(KeyEvent.VK_F, menuKey), () -> {
            searchField.requestFocusInWindow();
            searchField.selectAll();
        });
        bindKey(this, JComponent.WHEN_IN_FOCUSED_WINDOW, KeyStroke.getKeyStroke(KeyEvent.VK_N, menuKey), () -> { click("New booking"); click("Add"); });
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Search " + searchHint + ":"));
        top.add(searchField);
        top.add(archiveBox);

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        for (String label : buttonLabels) {
            JButton b = new JButton(label);
            b.setToolTipText(TIPS.get(label));
            buttons.put(label, b);
            buttonRow.add(b);
        }
        countLabel.putClientProperty("FlatLaf.style", "foreground: $Label.disabledForeground"); // follows light/dark theme
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(countLabel, BorderLayout.WEST);
        bottom.add(buttonRow, BorderLayout.EAST);
        archiveBox.setToolTipText("Deleted items are kept here and can be restored");
        archiveBox.addActionListener(e -> updateButtons());
        updateButtons();

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    private static final Map<String, String> TIPS = Map.of(
            "New booking", "Book a room (Ctrl+N)",
            "Add", "Add a new item (Ctrl+N)",
            "Edit", "Edit the selected row (double-click or Enter)",
            "Print slip (PDF)", "Save a booking slip as PDF for the selected booking",
            "Delete", "Move the selected row to the archive (Delete key)",
            "Cancel booking", "Cancel the selected booking (Delete key)");

    private static void bindKey(JComponent c, int when, KeyStroke key, Runnable action) {
        String name = key.toString();
        c.getInputMap(when).put(key, name);
        c.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void click(String label) {
        JButton b = buttons.get(label);
        if (b != null && b.isEnabled()) {
            b.doClick();
        }
    }

    /** Row buttons work only with a selected row; in the archive only Restore works. */
    private void updateButtons() {
        boolean archived = archiveBox.isSelected();
        boolean rowSelected = table.getSelectedRow() >= 0;
        buttons.forEach((label, b) -> {
            boolean needsRow = !label.equals("New booking") && !label.equals("Add");
            if (label.equals("Delete")) {
                b.setText(archived ? "Restore" : "Delete");
                b.setToolTipText(archived ? "Bring the selected row back" : TIPS.get(label));
                b.setEnabled(rowSelected);
            } else {
                b.setEnabled(!archived && (!needsRow || rowSelected));
            }
        });
    }

    /** For lists without an archive (students' and lecturers' own bookings). */
    public void hideArchive() {
        archiveBox.setSelected(false);
        archiveBox.setVisible(false);
    }

    public JTextField getSearchField() { return searchField; }
    /** Runs the action as the user types (after a short pause), on Enter, and when the archive toggle changes. */
    public void onSearch(Runnable action) {
        Timer debounce = new Timer(250, e -> action.run());
        debounce.setRepeats(false);
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { debounce.restart(); }
            @Override
            public void removeUpdate(DocumentEvent e) { debounce.restart(); }
            @Override
            public void changedUpdate(DocumentEvent e) { debounce.restart(); }
        });
        searchField.addActionListener(e -> action.run());
        archiveBox.addActionListener(e -> action.run());
    }
    public JCheckBox getArchiveBox() { return archiveBox; }
    public DefaultTableModel getTableModel() { return tableModel; }

    /** Replaces all rows with one table event, instead of one event (and one re-sort) per addRow. */
    public void setRows(List<Object[]> rows) {
        Vector<Vector<Object>> data = new Vector<>(rows.size());
        for (Object[] row : rows) {
            data.add(new Vector<>(Arrays.asList(row)));
        }
        tableModel.getDataVector().clear();
        tableModel.getDataVector().addAll(data);
        tableModel.fireTableDataChanged();
        updateButtons();
        countLabel.setText(rows.isEmpty()
                ? (searchField.getText().isBlank() ? (isArchiveShown() ? "  The archive is empty." : "  Nothing here yet.") : "  No matches for \"" + searchField.getText().trim()
                    + "\". Try another word.")
                : "  " + rows.size() + (rows.size() == 1 ? " result" : " results")
                    + (buttons.containsKey("Edit") && !isArchiveShown() ? "  ·  double-click a row to edit" : ""));
    }

    public String getKeyword() {
        return searchField.getText();
    }

    public boolean isArchiveShown() {
        return archiveBox.isSelected();
    }

    /** The button created with this label (for "Delete", also when it shows "Restore"). */
    public JButton button(String label) {
        return buttons.get(label);
    }

    public void setColumnWidth(int column, int width) {
        table.getColumnModel().getColumn(table.convertColumnIndexToView(column)).setPreferredWidth(width);
    }

    /** ID (column 0) of the selected row, or -1 if nothing is selected. */
    public int getSelectedId() {
        int row = table.getSelectedRow();
        return row < 0 ? -1 : (int) tableModel.getValueAt(table.convertRowIndexToModel(row), 0);
    }

    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Something went wrong", JOptionPane.ERROR_MESSAGE);
    }

    public void showInfo(String message) {
        JOptionPane.showMessageDialog(this, message, "UTeM HikmahSpace", JOptionPane.INFORMATION_MESSAGE);
    }

    public boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Please confirm", JOptionPane.YES_NO_OPTION)
                == JOptionPane.YES_OPTION;
    }

    /** Shows a form of label/field pairs; true if the user clicked OK. */
    public boolean showForm(String title, Object[] labelsAndFields) {
        return JOptionPane.showConfirmDialog(this, labelsAndFields, title, JOptionPane.OK_CANCEL_OPTION)
                == JOptionPane.OK_OPTION;
    }
}
