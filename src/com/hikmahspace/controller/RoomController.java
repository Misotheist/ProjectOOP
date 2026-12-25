package com.hikmahspace.controller;

import com.hikmahspace.model.Room;
import com.hikmahspace.model.RoomDAO;
import com.hikmahspace.model.UtilizationCalculator;
import com.hikmahspace.view.Labels;
import com.hikmahspace.view.TablePanel;

import javax.swing.JComboBox;
import javax.swing.JTextField;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Rooms tab (admin): view, search, edit, soft delete and restore, with utilization %. */
public class RoomController {

    static final int WINDOW_DAYS = 7;

    private final TablePanel view = new TablePanel("code / name / zone / room type",
            new String[] {"ID", "Code", "Name", "Zone", "Level", "Room type", "Capacity", "Util. % (next 7 days)"},
            "Edit", "Delete");
    private final RoomDAO dao = new RoomDAO();
    private List<Room> rooms = List.of();

    public RoomController() {
        view.setColumnWidth(2, 220);
        view.onSearch(this::load);
        view.button("Edit").addActionListener(e -> edit());
        view.button("Delete").addActionListener(e -> toggleDelete());
        load();
    }

    public TablePanel getView() {
        return view;
    }

    private void load() {
        LocalDate from = LocalDate.now();
        try {
            rooms = dao.search(view.getKeyword(), view.isArchiveShown(), from, from.plusDays(WINDOW_DAYS - 1));
        } catch (SQLException ex) {
            view.showError("Could not load rooms. Is MySQL running in XAMPP?\n" + ex.getMessage());
            return;
        }
        List<Object[]> rows = new ArrayList<>(rooms.size());
        for (Room r : rooms) {
            double util = UtilizationCalculator.utilizationPercent(r.getBookedHours(), r.getOpenHoursPerDay(), WINDOW_DAYS);
            rows.add(new Object[] {
                r.getRoomId(), r.getRoomCode(), r.getRoomName(), r.getZone(), r.getLevel(),
                Labels.pretty(r.getRoomType()), r.getCapacity(), String.format("%.1f", util)
            });
        }
        view.setRows(rows);
    }

    private Room selected() {
        int id = view.getSelectedId();
        if (id < 0) {
            view.showError("Select a room first.");
            return null;
        }
        return rooms.stream().filter(r -> r.getRoomId() == id).findFirst().orElse(null);
    }

    private void edit() {
        Room room = selected();
        if (room == null) {
            return;
        }
        JTextField name = new JTextField(room.getRoomName());
        JTextField capacity = new JTextField(String.valueOf(room.getCapacity()));
        JComboBox<String> spec = new JComboBox<>(Room.ROOM_TYPES);
        spec.setSelectedItem(room.getRoomType());
        if (!view.showForm("Edit " + room.getRoomCode(),
                new Object[] {"Name:", name, "Capacity:", capacity, "Room type:", spec})) {
            return;
        }
        int cap = Inputs.parsePositiveInt(capacity.getText());
        if (name.getText().isBlank() || cap <= 0) {
            view.showError("Name is required and capacity must be a positive number.");
            return;
        }
        room.setRoomName(name.getText().trim());
        room.setCapacity(cap);
        room.setRoomType((String) spec.getSelectedItem());
        try {
            dao.update(room);
        } catch (SQLException ex) {
            view.showError("Update failed: " + ex.getMessage());
        }
        load();
    }

    private void toggleDelete() {
        Room room = selected();
        if (room == null) {
            return;
        }
        boolean archived = view.isArchiveShown();
        if (!view.confirm((archived ? "Restore " : "Delete ") + room.getRoomCode() + " (" + room.getRoomName() + ")?"
                + (archived ? "" : "\n\nIt will no longer appear for booking. You can restore it from the archive."))) {
            return;
        }
        try {
            dao.setDeleted(room.getRoomId(), !archived);
        } catch (SQLException ex) {
            view.showError("Failed: " + ex.getMessage());
        }
        load();
    }
}
