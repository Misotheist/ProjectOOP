package com.hikmahspace.controller;

import com.hikmahspace.model.Booking;
import com.hikmahspace.model.BookingDAO;
import com.hikmahspace.model.Equipment;
import com.hikmahspace.model.EquipmentDAO;
import com.hikmahspace.model.Room;
import com.hikmahspace.model.RoomDAO;
import com.hikmahspace.model.RoomRecommender;
import com.hikmahspace.model.UtilizationCalculator;
import com.hikmahspace.view.FloorMapPanel;
import com.hikmahspace.view.Labels;
import com.hikmahspace.view.Theme;

import javax.swing.JOptionPane;
import javax.swing.Timer;
import java.awt.Color;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Floor Map tab. Availability mode colours rooms for the chosen slot; heatmap mode (admin)
 * colours them by utilization. Clicking a booked room suggests the best free alternative on any level.
 */
public class FloorMapController {

    static final int HEATMAP_DAYS = 14;

    private final FloorMapPanel view;
    private final BookingController bookingController;
    private final RoomDAO roomDao = new RoomDAO();
    private final BookingDAO bookingDao = new BookingDAO();
    private final EquipmentDAO equipmentDao = new EquipmentDAO();
    private LocalDate date;
    private LocalTime start;
    private LocalTime end;
    private Map<Integer, Booking> bookedNow = Map.of();

    public FloorMapController(BookingController bookingController, boolean admin) {
        this.bookingController = bookingController;
        view = new FloorMapPanel(admin);
        view.getDayBox().addActionListener(e -> refresh());
        view.getSlotBox().addActionListener(e -> refresh());
        view.getLevelBox().addActionListener(e -> refresh());
        view.getModeBox().addActionListener(e -> refresh());
        view.getBookButton().addActionListener(e -> book(view.getSelectedRoom()));
        view.setOnRoomClicked(this::roomClicked);
        refresh();
    }

    public FloorMapPanel getView() {
        return view;
    }

    private void refresh() {
        date = Inputs.parseDate(view.getDateText());
        start = Inputs.parseTime(view.getStartText());
        end = Inputs.parseTime(view.getEndText());
        if (date == null || start == null || end == null || !end.isAfter(start)) {
            error("Enter a valid date (yyyy-mm-dd) and times (HH:mm), with end after start.");
            return;
        }
        boolean heatmap = view.isHeatmapMode();
        view.setLegend(heatmap);
        try {
            // Booked hours come from the last 14 days up to the chosen date (used by heatmap mode).
            List<Room> rooms = roomDao.search("", false, date.minusDays(HEATMAP_DAYS - 1), date).stream()
                    .filter(r -> r.getLevel() == view.getLevel())
                    .collect(Collectors.toList());
            bookedNow = bookingDao.findInSlot(date, start, end);
            Set<Integer> faulty = equipmentDao.findRoomIdsWithFaultyCore();
            Map<Integer, List<Equipment>> equipment = equipmentDao.search("", false).stream()
                    .collect(Collectors.groupingBy(Equipment::getRoomId));

            Map<Integer, Color> colors = new HashMap<>();
            Map<Integer, String> inspector = new HashMap<>();
            int free = 0;
            for (Room r : rooms) {
                double util = UtilizationCalculator.utilizationPercent(r.getBookedHours(), r.getOpenHoursPerDay(), HEATMAP_DAYS);
                Booking b = bookedNow.get(r.getRoomId());
                String status;
                if (b != null) {
                    status = "<font color='" + Theme.hex(FloorMapPanel.BOOKED) + "'><b>Booked</b></font> " + b.getStartTime() + "-" + b.getEndTime()
                            + "<br>by " + b.getUserName() + "<br>" + (b.getPurpose() == null ? "" : b.getPurpose());
                    colors.put(r.getRoomId(), FloorMapPanel.BOOKED);
                } else if (faulty.contains(r.getRoomId())) {
                    status = "<font color='" + Theme.hex(new Color(176, 140, 0)) + "'><b>Available, equipment under maintenance</b></font>";
                    colors.put(r.getRoomId(), FloorMapPanel.MAINTENANCE);
                    free++;
                } else {
                    status = "<font color='" + Theme.hex(FloorMapPanel.FREE) + "'><b>Available</b></font>";
                    colors.put(r.getRoomId(), FloorMapPanel.FREE);
                    free++;
                }
                if (heatmap) {
                    colors.put(r.getRoomId(), heatColor(util));
                }
                inspector.put(r.getRoomId(), inspectorHtml(r, status, util, equipment.getOrDefault(r.getRoomId(), List.of())));
            }
            view.showLevel(view.getLevel(), rooms, colors, inspector);
            view.setStatus(heatmap
                    ? "Level " + view.getLevel() + ": utilization over the " + HEATMAP_DAYS + " days up to " + date + "."
                    : "Level " + view.getLevel() + ", " + date + " " + start + "-" + end + ": " + free + " of " + rooms.size()
                        + " rooms free. " + bookingController.congestionMessage(date, start, end));
        } catch (SQLException ex) {
            error("Could not load the map: " + ex.getMessage());
        }
    }

    private String inspectorHtml(Room r, String status, double util, List<Equipment> items) {
        StringBuilder sb = new StringBuilder()
                .append("<b style='font-size:13px'>").append(r.getRoomName()).append("</b><br>")
                .append(r.getRoomCode()).append(" &middot; Zone ").append(r.getZone()).append(", Level ").append(r.getLevel())
                .append("<br>").append(Labels.pretty(r.getRoomType())).append(" &middot; ").append(r.getCapacity()).append(r.getCapacity() == 1 ? " seat<br><br>" : " seats<br><br>")
                .append("<b>").append(date).append(" ").append(start).append("-").append(end).append("</b><br>")
                .append(status).append("<br><br>")
                .append("<b>Utilization</b> (last ").append(HEATMAP_DAYS).append(" days): ")
                .append(String.format("%.0f%%", util)).append("<br><br><b>Equipment</b><br>");
        if (items.isEmpty()) {
            sb.append("None listed");
        }
        for (Equipment e : items) {
            sb.append("&bull; ").append(e.getName()).append(": ")
                    .append(e.getStatus().equals("AVAILABLE") ? "Working" : "<font color='" + Theme.hex(FloorMapPanel.BOOKED) + "'>" + Labels.pretty(e.getStatus()) + "</font>")
                    .append("<br>");
        }
        return sb.toString();
    }

    /**
     * Heatmap colour, one hue per legend band (so a mid value never turns grey), darker as use rises:
     * blue below 30%, orange from 30% to 75%, red from 75%.
     */
    static Color heatColor(double percent) {
        if (percent < 30) {
            return blend(new Color(150, 190, 245), new Color(60, 120, 220), percent / 30);
        }
        if (percent < 75) {
            return blend(new Color(255, 205, 100), new Color(240, 140, 0), (percent - 30) / 45);
        }
        return blend(new Color(240, 90, 70), new Color(180, 15, 15), Math.min(1, (percent - 75) / 25));
    }

    private static Color blend(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    private void roomClicked(Room room, int clicks) {
        if (view.isHeatmapMode()) {
            return;
        }
        if (bookedNow.containsKey(room.getRoomId())) {
            suggestAlternative(room);
        } else if (clicks == 2) {
            book(room);
        }
    }

    /** Smart conflict recovery: offer the recommender's best free room on any level. */
    private void suggestAlternative(Room booked) {
        Room alt;
        try {
            List<Room> all = roomDao.search("", false, date, date);
            Set<Integer> busy = bookedNow.keySet();
            Set<Integer> faulty = equipmentDao.findRoomIdsWithFaultyCore();
            List<Room> options = RoomRecommender.recommend(all, booked.getRoomType(), booked.getCapacity(), busy, faulty);
            if (options.isEmpty()) {
                options = RoomRecommender.recommend(all, booked.getRoomType(), 1, busy, faulty);
            }
            if (options.isEmpty()) {
                options = RoomRecommender.recommend(all, "ANY", booked.getCapacity(), busy, faulty);
            }
            alt = options.isEmpty() ? null : options.get(0);
        } catch (SQLException ex) {
            error("Could not find alternatives: " + ex.getMessage());
            return;
        }
        Booking b = bookedNow.get(booked.getRoomId());
        String msg = booked.getRoomCode() + " " + booked.getRoomName() + " is booked " + b.getStartTime() + "-" + b.getEndTime()
                + " on " + date + ".";
        if (alt == null) {
            JOptionPane.showMessageDialog(view, msg + "\nNo free alternative found for this slot. Try another time.");
            return;
        }
        String[] choices = {"Jump to Room & Book", "Cancel"};
        int pick = JOptionPane.showOptionDialog(view, msg + "\n\nRecommended alternative:\n" + alt.getRoomCode() + " "
                        + alt.getRoomName() + "\nLevel " + alt.getLevel() + ", Zone " + alt.getZone() + ", "
                        + alt.getCapacity() + (alt.getCapacity() == 1 ? " seat (" : " seats (") + Labels.pretty(alt.getRoomType()) + ")",
                "Room already booked", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, choices, choices[0]);
        if (pick != 0) {
            return;
        }
        if (view.getLevel() != alt.getLevel()) {
            view.getLevelBox().setSelectedIndex(alt.getLevel() - 2); // triggers refresh()
        }
        view.flashRoom(alt.getRoomId());
        Timer later = new Timer(1500, e -> book(alt)); // let the room flash before the form opens
        later.setRepeats(false);
        later.start();
    }

    private void book(Room room) {
        if (room == null) {
            error("Click a room on the map first.");
            return;
        }
        Booking b = new Booking();
        b.setRoomId(room.getRoomId());
        b.setDate(date);
        b.setStartTime(start);
        b.setEndTime(end);
        b.setGroupSize(1);
        bookingController.showForm(b);
        refresh();
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(view, message, "Error", JOptionPane.ERROR_MESSAGE);
    }
}
