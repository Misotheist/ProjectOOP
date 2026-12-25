package com.hikmahspace.controller;

import com.hikmahspace.model.Equipment;
import com.hikmahspace.model.EquipmentDAO;
import com.hikmahspace.model.Room;
import com.hikmahspace.model.RoomDAO;
import com.hikmahspace.view.Labels;
import com.hikmahspace.view.TablePanel;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Equipment tab (admin): add, view, search, edit status, soft delete and restore. */
public class EquipmentController {

    private static final String[] STATUSES = {"AVAILABLE", "MAINTENANCE", "BROKEN"};

    private final TablePanel view = new TablePanel("asset tag / name / status / room",
            new String[] {"ID", "Room", "Asset tag", "Name", "Status", "Core item"},
            "Add", "Edit", "Delete");
    private final EquipmentDAO dao = new EquipmentDAO();
    private final RoomDAO roomDao = new RoomDAO();
    private List<Equipment> items = List.of();

    public EquipmentController() {
        view.setColumnWidth(3, 220);
        view.onSearch(this::load);
        view.button("Add").addActionListener(e -> showForm(null));
        view.button("Edit").addActionListener(e -> {
            Equipment item = selected();
            if (item != null) {
                showForm(item);
            }
        });
        view.button("Delete").addActionListener(e -> toggleDelete());
        load();
    }

    public TablePanel getView() {
        return view;
    }

    private void load() {
        try {
            items = dao.search(view.getKeyword(), view.isArchiveShown());
        } catch (SQLException ex) {
            view.showError("Could not load equipment: " + ex.getMessage());
            return;
        }
        List<Object[]> rows = new ArrayList<>(items.size());
        for (Equipment e : items) {
            rows.add(new Object[] {
                e.getEquipmentId(), e.getRoomCode(), e.getAssetTag(), e.getName(), Labels.pretty(e.getStatus()), e.isCore() ? "Yes" : "No"
            });
        }
        view.setRows(rows);
    }

    private Equipment selected() {
        int id = view.getSelectedId();
        if (id < 0) {
            view.showError("Select an item first.");
            return null;
        }
        return items.stream().filter(e -> e.getEquipmentId() == id).findFirst().orElse(null);
    }

    /** item == null means add a new one. */
    private void showForm(Equipment item) {
        List<Room> rooms;
        try {
            rooms = roomDao.search("", false, LocalDate.now(), LocalDate.now());
        } catch (SQLException ex) {
            view.showError(ex.getMessage());
            return;
        }
        boolean adding = item == null;
        JComboBox<Room> room = new JComboBox<>(rooms.toArray(new Room[0]));
        JTextField tag = new JTextField(adding ? "" : item.getAssetTag());
        tag.setEditable(adding);
        JTextField name = new JTextField(adding ? "" : item.getName());
        JComboBox<String> status = new JComboBox<>(STATUSES);
        JCheckBox core = new JCheckBox("Room cannot be used properly without it");
        if (!adding) {
            rooms.stream().filter(r -> r.getRoomId() == item.getRoomId()).findFirst().ifPresent(room::setSelectedItem);
            status.setSelectedItem(item.getStatus());
            core.setSelected(item.isCore());
        }
        if (!view.showForm(adding ? "Add equipment" : "Edit " + item.getAssetTag(),
                new Object[] {"Room:", room, "Asset tag:", tag, "Name:", name, "Status:", status, "Core item:", core})) {
            return;
        }
        if (room.getSelectedItem() == null || tag.getText().isBlank() || name.getText().isBlank()) {
            view.showError("Room, asset tag and name are required.");
            return;
        }
        Equipment e = adding ? new Equipment() : item;
        e.setRoomId(((Room) room.getSelectedItem()).getRoomId());
        e.setAssetTag(tag.getText().trim());
        e.setName(name.getText().trim());
        e.setStatus((String) status.getSelectedItem());
        e.setCore(core.isSelected());
        try {
            if (adding) {
                dao.insert(e);
            } else {
                dao.update(e);
            }
        } catch (SQLException ex) {
            view.showError("Save failed (is the asset tag already used?): " + ex.getMessage());
        }
        load();
    }

    private void toggleDelete() {
        Equipment item = selected();
        if (item == null) {
            return;
        }
        boolean archived = view.isArchiveShown();
        if (!view.confirm((archived ? "Restore " : "Delete ") + item.getName() + " (" + item.getAssetTag() + ")?"
                + (archived ? "" : "\n\nIt moves to the archive, so you can restore it later."))) {
            return;
        }
        try {
            dao.setDeleted(item.getEquipmentId(), !archived);
        } catch (SQLException ex) {
            view.showError("Failed: " + ex.getMessage());
        }
        load();
    }
}
