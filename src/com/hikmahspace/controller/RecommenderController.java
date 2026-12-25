package com.hikmahspace.controller;

import com.hikmahspace.model.Booking;
import com.hikmahspace.model.BookingDAO;
import com.hikmahspace.model.EquipmentDAO;
import com.hikmahspace.model.Room;
import com.hikmahspace.model.RoomDAO;
import com.hikmahspace.model.RoomRecommender;
import com.hikmahspace.view.RecommenderPanel;

import javax.swing.JOptionPane;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/** Recommender tab: ranks free rooms for a slot and shows the congestion forecast. */
public class RecommenderController {

    private final RecommenderPanel view;
    private final BookingController bookingController;
    private final RoomDAO roomDao = new RoomDAO();
    private final BookingDAO bookingDao = new BookingDAO();
    private final EquipmentDAO equipmentDao = new EquipmentDAO();
    private LocalDate date;
    private LocalTime start;
    private LocalTime end;
    private int groupSize;

    public RecommenderController(BookingController bookingController) {
        this.bookingController = bookingController;
        String[] specs = new String[Room.ROOM_TYPES.length + 1];
        specs[0] = "ANY";
        System.arraycopy(Room.ROOM_TYPES, 0, specs, 1, Room.ROOM_TYPES.length);
        view = new RecommenderPanel(specs);
        view.getFindButton().addActionListener(e -> find());
        view.getBookButton().addActionListener(e -> book());
        // show suggestions for the default slot as soon as the tab is opened
        view.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && view.isShowing()) {
                find();
            }
        });
    }

    public RecommenderPanel getView() {
        return view;
    }

    private void find() {
        date = view.getDate();
        start = view.getStart();
        end = view.getEnd();
        groupSize = view.getGroupSize();
        if (!end.isAfter(start)) {
            view.getTableModel().setRowCount(0);
            view.setCongestionText("The end time must be later than the start time.");
            return;
        }
        view.getTableModel().setRowCount(0);
        try {
            List<Room> rooms = roomDao.search("", false, date, date);
            Set<Integer> busy = bookingDao.findBusyRoomIds(date, start, end);
            Set<Integer> faulty = equipmentDao.findRoomIdsWithFaultyCore();
            rooms.removeIf(r -> !bookingController.canUse(r)); // e.g. postgraduate rooms for other users
            List<Room> ranked = RoomRecommender.recommend(rooms, view.getRoomType(), groupSize, busy, faulty);
            int rank = 1;
            for (Room r : ranked) {
                view.getTableModel().addRow(new Object[] {
                    r.getRoomId(), rank++, r.getRoomCode(), r.getRoomNameEn(), r.getZone(), r.getLevel(),
                    r.getCapacity(), r.getCapacity() - groupSize,
                    faulty.contains(r.getRoomId()) ? "Some key equipment is not working" : ""
                });
            }
            String forecast = bookingController.congestionMessage(date, start, end);
            view.setCongestionText(ranked.isEmpty()
                    ? "No free room fits. Try another time, fewer people or \"Any type of room\"."
                    : ranked.size() + (ranked.size() == 1 ? " room fits" : " rooms fit")
                        + ", best match first. Double-click one to book it.   " + forecast);
        } catch (SQLException ex) {
            error("Search failed: " + ex.getMessage());
        }
    }

    private void book() {
        int roomId = view.getSelectedId();
        if (roomId < 0) {
            error("Find rooms, then select one to book.");
            return;
        }
        Booking b = new Booking();
        b.setRoomId(roomId);
        b.setDate(date);
        b.setStartTime(start);
        b.setEndTime(end);
        b.setGroupSize(groupSize);
        bookingController.showForm(b);
        find(); // refresh: the booked room is no longer free
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(view, message, "Something went wrong", JOptionPane.ERROR_MESSAGE);
    }
}
