package com.hikmahspace.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.LocalTime;

/** Smart recommender screen: slot + group size + room type in, ranked rooms out. */
public class RecommenderPanel extends JPanel {

    public static final String[] COLUMNS = {"ID", "Rank", "Code", "Name", "Zone", "Level", "Capacity", "Spare seats", "Warning"};

    private final DateField datePicker = Pickers.datePicker(LocalDate.now().plusDays(1), LocalDate.now());
    private final JComboBox<LocalTime> startPicker = Pickers.timePicker(LocalTime.of(10, 0));
    private final JComboBox<LocalTime> endPicker = Pickers.timePicker(LocalTime.of(12, 0));
    private final JSpinner groupPicker = Pickers.numberPicker(10, 1, 500);
    private final JComboBox<String> specBox;
    private final JButton findButton = new JButton("Find best rooms");
    private final JButton bookButton = new JButton("Book selected room");
    private final JLabel congestionLabel = new JLabel(" ");
    private final DefaultTableModel tableModel = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);

    public RecommenderPanel(String[] specializations) {
        super(new BorderLayout(5, 5));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        specBox = new JComboBox<>(specializations);
        specBox.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                String text = "ANY".equals(value) ? "Any type of room" : Labels.pretty(String.valueOf(value));
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        specBox.setToolTipText("The kind of room you need");
        groupPicker.setToolTipText("How many people will use the room");
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(26);
        table.getColumnModel().getColumn(3).setPreferredWidth(200);
        table.getColumnModel().getColumn(8).setPreferredWidth(220);
        table.removeColumn(table.getColumnModel().getColumn(0)); // the ID stays in the model for getSelectedId()
        table.getSelectionModel().addListSelectionListener(e -> bookButton.setEnabled(table.getSelectedRow() >= 0));
        bookButton.setEnabled(false);
        bookButton.setToolTipText("Pick a room in the list first");
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    bookButton.doClick(); // double-click a room to book it
                }
            }
        });
        // any change to the search re-runs it, so there is no stale list on screen
        java.awt.event.ActionListener rerun = e -> findButton.doClick();
        startPicker.addActionListener(rerun);
        endPicker.addActionListener(rerun);
        specBox.addActionListener(rerun);
        datePicker.onChange(findButton::doClick);
        groupPicker.addChangeListener(e -> findButton.doClick());

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Date:"));
        form.add(datePicker);
        form.add(new JLabel("From:"));
        form.add(startPicker);
        form.add(new JLabel("To:"));
        form.add(endPicker);
        form.add(new JLabel("People:"));
        form.add(groupPicker);
        form.add(new JLabel("Need:"));
        form.add(specBox);
        form.add(findButton);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(congestionLabel, BorderLayout.CENTER);
        bottom.add(bookButton, BorderLayout.EAST);

        add(form, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    public LocalDate getDate() { return Pickers.dateOf(datePicker); }
    public LocalTime getStart() { return Pickers.timeOf(startPicker); }
    public LocalTime getEnd() { return Pickers.timeOf(endPicker); }
    public int getGroupSize() { return (Integer) groupPicker.getValue(); }
    public String getRoomType() { return (String) specBox.getSelectedItem(); }
    public JButton getFindButton() { return findButton; }
    public JButton getBookButton() { return bookButton; }
    public DefaultTableModel getTableModel() { return tableModel; }

    public void setCongestionText(String text) {
        congestionLabel.setText(text);
    }

    public int getSelectedId() {
        int row = table.getSelectedRow();
        return row < 0 ? -1 : (int) tableModel.getValueAt(table.convertRowIndexToModel(row), 0);
    }
}
