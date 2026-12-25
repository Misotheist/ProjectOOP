package com.hikmahspace.controller;

import com.hikmahspace.model.Booking;
import com.hikmahspace.model.BookingDAO;
import com.hikmahspace.model.Equipment;
import com.hikmahspace.model.EquipmentDAO;
import com.hikmahspace.model.Room;
import com.hikmahspace.model.RoomDAO;
import com.hikmahspace.model.User;
import com.hikmahspace.model.UtilizationCalculator;
import com.hikmahspace.util.PdfReportGenerator;
import com.hikmahspace.view.DashboardPanel;
import com.hikmahspace.view.Labels;
import com.hikmahspace.view.Pickers;

import javax.swing.JOptionPane;
import java.awt.Color;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.File;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Home / Dashboard tab. Refreshes every time the tab is shown, so numbers are always current.
 * Admins see library-wide figures; students and lecturers see their own bookings.
 */
public class DashboardController {

    private static final int WINDOW_DAYS = 14;

    private final User user;
    private final DashboardPanel view;
    private final BookingDAO bookingDao = new BookingDAO();
    private final RoomDAO roomDao = new RoomDAO();
    private final EquipmentDAO equipmentDao = new EquipmentDAO();

    public DashboardController(User user, Runnable openRecommender, Runnable openFloorMap) {
        this.user = user;
        view = new DashboardPanel(user.isAdmin());
        view.getRefreshButton().addActionListener(e -> refresh());
        view.getReportButton().addActionListener(e -> exportReport());
        view.getFindRoomButton().addActionListener(e -> openRecommender.run());
        view.getFloorMapButton().addActionListener(e -> openFloorMap.run());
        view.getAccountButton().addActionListener(e -> new AccountController(user, view, () -> {
            if (javax.swing.SwingUtilities.getWindowAncestor(view) instanceof com.hikmahspace.view.MainView main) {
                main.setUserName(user.getFullName());
                main.setTitle("UTeM HikmahSpace - " + user.getFullName() + " (" + user.getRole() + ")");
            }
            refresh();
        }).open());
        view.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                refresh();
            }
        });
        refresh();
    }

    public DashboardPanel getView() {
        return view;
    }

    private void refresh() {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        view.setGreeting(greeting(now) + ", " + user.getFullName().split(" ")[0] + "!",
                today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
                        + (user.isAdmin() ? "  ·  Overview of Laman Hikmah Library rooms" : "  ·  Here's your day at the library"));
        view.setNotice("STUDENT".equals(user.getRole()) && user.getIdNumber() == null
                ? "Your matric number is missing. Add it once in Account settings (top right)." : null);
        try {
            List<BookingDAO.Slot> todaySlots = bookingDao.findSlotsOnDate(today);
            int totalRooms = roomDao.countActive();
            boolean open = !now.isBefore(Pickers.OPENS) && now.isBefore(Pickers.CLOSES);
            int busyNow = open ? UtilizationCalculator.busyRooms(todaySlots, now, now.plusMinutes(1)) : 0;
            if (open) {
                view.card(user.isAdmin() ? 1 : 2).set((totalRooms - busyNow) + " / " + totalRooms,
                        busyNow + (busyNow == 1 ? " room in use" : " rooms in use"), DashboardPanel.GOOD);
            } else {
                view.card(user.isAdmin() ? 1 : 2).set("Closed", "Rooms open " + Pickers.OPENS + " - " + Pickers.CLOSES, null);
            }
            if (user.isAdmin()) {
                refreshAdmin(today, todaySlots, totalRooms, busyNow, open);
            } else {
                refreshPersonal(today, now, todaySlots);
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(view, "Could not load the dashboard. Is MySQL running in XAMPP?\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshAdmin(LocalDate today, List<BookingDAO.Slot> todaySlots, int totalRooms, int busyNow, boolean open)
            throws SQLException {
        view.card(0).set(String.valueOf(todaySlots.size()),
                plural(todaySlots.stream().mapToInt(BookingDAO.Slot::roomId).distinct().count(), "room") + " booked today", null);

        List<Room> rooms = roomDao.search("", false, today.minusDays(WINDOW_DAYS - 1), today);
        Map<Integer, Double> util = new HashMap<>();
        for (Room r : rooms) {
            util.put(r.getRoomId(), UtilizationCalculator.utilizationPercent(r.getBookedHours(), r.getOpenHoursPerDay(), WINDOW_DAYS));
        }
        double avg = util.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
        view.card(2).set(String.format("%.0f%%", avg), "of opening hours booked", heat(avg));

        List<Equipment> attention = equipmentDao.findNeedingAttention();
        long broken = attention.stream().filter(e -> e.getStatus().equals("BROKEN")).count();
        view.card(3).set(String.valueOf(attention.size()),
                attention.isEmpty() ? "All equipment working" : broken + " broken, " + (attention.size() - broken) + " in maintenance",
                attention.isEmpty() ? DashboardPanel.GOOD : DashboardPanel.BAD);

        String level = UtilizationCalculator.congestionLevel(busyNow, totalRooms);
        view.card(4).set(open ? Labels.pretty(level) : "-", open ? busyNow + " of " + totalRooms + " rooms busy" : "Outside opening hours",
                !open ? null : level.equals("PEAK") ? DashboardPanel.BAD : level.equals("MODERATE") ? DashboardPanel.WARN : DashboardPanel.GOOD);

        // Chart 1: average rooms booked per 2-hour block per day
        view.getTimesDataset().clear();
        Map<String, Integer> perBlock = bookingDao.countByTwoHourBlock(today.minusDays(WINDOW_DAYS - 1), today);
        for (LocalTime t = Pickers.OPENS; t.isBefore(Pickers.CLOSES); t = t.plusHours(2)) { // every opening slot, quiet ones too
            String block = String.format("%02d:00", t.getHour());
            view.getTimesDataset().addValue((double) perBlock.getOrDefault(block, 0) / WINDOW_DAYS, "Rooms", slotLabel(block));
        }

        // Chart 2: average utilization per block
        Map<String, Double> byBlock = new TreeMap<>(rooms.stream().collect(Collectors.groupingBy(Room::getZone,
                Collectors.averagingDouble(r -> util.get(r.getRoomId())))));
        view.getBlocksDataset().clear();
        byBlock.forEach((block, pct) -> view.getBlocksDataset().addValue(pct, "Utilization", "Zone " + block));

        StringBuilder busiest = new StringBuilder("<table width='100%'>");
        rooms.stream().sorted(Comparator.comparingDouble((Room r) -> util.get(r.getRoomId())).reversed()).limit(6)
                .forEach(r -> busiest.append("<tr><td><b>").append(r.getRoomName()).append("</b><br><font color='gray'>")
                        .append(r.getRoomCode()).append(" · Level ").append(r.getLevel()).append("</font></td><td align='right'>")
                        .append(bar(util.get(r.getRoomId()))).append("</td></tr>"));
        view.setLeftList(busiest.append("</table>").toString());

        StringBuilder issues = new StringBuilder();
        if (attention.isEmpty()) {
            issues.append("<font color='#1e963c'>&#10004; All equipment is working. Nothing needs attention.</font>");
        }
        for (Equipment e : attention) {
            issues.append(e.getStatus().equals("BROKEN") ? "<font color='#d22828'>&#9679;</font> " : "<font color='#dc8c00'>&#9679;</font> ")
                    .append("<b>").append(e.getName()).append("</b> in ").append(e.getRoomCode())
                    .append(" <font color='gray'>(").append(Labels.pretty(e.getStatus())).append(e.isCore() ? ", room is flagged" : "")
                    .append(")</font><br>");
        }
        view.setRightList(issues.toString());
    }

    private void refreshPersonal(LocalDate today, LocalTime now, List<BookingDAO.Slot> todaySlots) throws SQLException {
        List<Booking> upcoming = bookingDao.search("", false, user.getUserId()).stream()
                .filter(b -> b.getStatus().equals("CONFIRMED"))
                .filter(b -> b.getDate().isAfter(today) || (b.getDate().equals(today) && b.getEndTime().isAfter(now)))
                .sorted(Comparator.comparing(Booking::getDate).thenComparing(Booking::getStartTime))
                .collect(Collectors.toList());
        if (upcoming.isEmpty()) {
            view.card(0).set("None", "Use \"Find a room\" to book one", null);
        } else {
            Booking next = upcoming.get(0);
            view.card(0).set(next.getRoomCode(), Labels.day(next.getDate()) + ", " + Labels.slot(next.getStartTime(), next.getEndTime())
                    + " · " + next.getRoomName(), DashboardPanel.GOOD);
        }
        view.card(1).set(String.valueOf(upcoming.size()), upcoming.size() == 1 ? "booking coming up" : "bookings coming up", null);

        view.getTimesDataset().clear();
        for (LocalTime t = Pickers.OPENS; t.isBefore(Pickers.CLOSES); t = t.plusHours(2)) {
            view.getTimesDataset().addValue(UtilizationCalculator.busyRooms(todaySlots, t, t.plusHours(2)), "Rooms",
                    slotLabel(String.format("%02d:00", t.getHour())));
        }

        StringBuilder list = new StringBuilder();
        if (upcoming.isEmpty()) {
            list.append("<font color='gray'>You have no upcoming bookings.<br>Click <b>Find a room</b> above to book one.</font>");
        }
        for (Booking b : upcoming.stream().limit(8).collect(Collectors.toList())) {
            list.append("<b>").append(Labels.day(b.getDate())).append("</b>, ").append(Labels.slot(b.getStartTime(), b.getEndTime()))
                    .append("<br>").append(b.getRoomName()).append(" <font color='gray'>(").append(b.getRoomCode())
                    .append(", Level ").append(b.getLevel()).append(")</font><br>")
                    .append(b.getPurpose() == null || b.getPurpose().isEmpty() ? "" : "<i>" + b.getPurpose() + "</i><br>")
                    .append("<br>");
        }
        view.setLeftList(list.toString());
    }

    /** "08:00" -> "8-10 AM", "10:00" -> "10 AM-12 PM", "14:00" -> "2-4 PM". */
    static String slotLabel(String hhmm) {
        int start = Integer.parseInt(hhmm.substring(0, 2));
        int end = start + 2;
        String startHalf = start < 12 ? "AM" : "PM";
        String endHalf = end < 12 ? "AM" : "PM";
        return startHalf.equals(endHalf)
                ? hour12(start) + "-" + hour12(end) + " " + endHalf
                : hour12(start) + " " + startHalf + "-" + hour12(end) + " " + endHalf;
    }

    private static int hour12(int h) {
        return h % 12 == 0 ? 12 : h % 12;
    }

    private static Color heat(double pct) {
        return pct < 30 ? DashboardPanel.GOOD : pct < 75 ? DashboardPanel.WARN : DashboardPanel.BAD;
    }

    /** A small text progress bar for the busiest-rooms list. */
    private static String bar(double pct) {
        int filled = (int) Math.round(pct / 10);
        String color = pct < 30 ? "#1e963c" : pct < 75 ? "#dc8c00" : "#d22828";
        return "<font color='" + color + "'>" + "&#9608;".repeat(filled) + "</font><font color='#8a8a8a'>"
                + "&#9608;".repeat(10 - filled) + "</font> " + String.format("%.0f%%", pct);
    }

    private static String greeting(LocalTime now) {
        return now.getHour() < 12 ? "Good morning" : now.getHour() < 18 ? "Good afternoon" : "Good evening";
    }

    private void exportReport() {
        YearMonth month = YearMonth.now();
        int days = month.lengthOfMonth();
        try {
            List<Room> rooms = roomDao.search("", false, month.atDay(1), month.atEndOfMonth());
            rooms.sort(Comparator.comparingDouble(Room::getBookedHours).reversed());
            Map<Integer, Double> util = new HashMap<>();
            for (Room r : rooms) {
                util.put(r.getRoomId(), UtilizationCalculator.utilizationPercent(r.getBookedHours(), r.getOpenHoursPerDay(), days));
            }
            File file = new File(System.getProperty("user.home"), "HikmahSpace-Report-" + month + ".pdf");
            PdfReportGenerator.monthlyReport(month, rooms, util,
                    bookingDao.bookedHoursByBlock(month.atDay(1), month.atEndOfMonth()),
                    equipmentDao.findNeedingAttention(), file);
            BookingController.openFile(file, view);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(view, "Could not create report: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String plural(long n, String word) {
        return n + " " + word + (n == 1 ? "" : "s");
    }
}
