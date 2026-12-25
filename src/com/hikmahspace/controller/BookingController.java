package com.hikmahspace.controller;

import com.hikmahspace.model.Booking;
import com.hikmahspace.model.BookingDAO;
import com.hikmahspace.model.EquipmentDAO;
import com.hikmahspace.model.Room;
import com.hikmahspace.model.RoomDAO;
import com.hikmahspace.model.User;
import com.hikmahspace.model.UtilizationCalculator;
import com.hikmahspace.util.PdfReportGenerator;
import com.hikmahspace.view.DateField;
import com.hikmahspace.view.Labels;
import com.hikmahspace.view.Pickers;
import com.hikmahspace.view.TablePanel;

import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Desktop;
import java.io.File;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Bookings tab: new booking (with clash, capacity, equipment and congestion checks),
 * view, search, edit, soft delete / restore, and PDF booking slip.
 * Students and lecturers see only their own bookings and cannot edit them: they can only cancel
 * a confirmed booking that has not started yet. Admins see all and can edit or delete.
 */
public class BookingController {

    private static final String[] STATUSES = {"CONFIRMED", "CANCELLED", "COMPLETED"};
    static final LocalTime OPENS = Pickers.OPENS;
    static final LocalTime CLOSES = Pickers.CLOSES;

    private final User user;
    private final TablePanel view;
    private final BookingDAO dao = new BookingDAO();
    private final RoomDAO roomDao = new RoomDAO();
    private final EquipmentDAO equipmentDao = new EquipmentDAO();
    private List<Booking> bookings = List.of();

    public BookingController(User user) {
        this.user = user;
        String[] buttons = user.isAdmin()
                ? new String[] {"New booking", "Edit", "Print slip (PDF)", "Delete"}
                : new String[] {"New booking", "Print slip (PDF)", "Cancel booking"};
        view = new TablePanel("room / name / matric no. / purpose / status / date",
                new String[] {"ID", "Date", "Start", "End", "Room", "Room name", "Booked by", "Group", "Purpose", "Status"}, buttons);
        view.setColumnWidth(5, 180);
        view.setColumnWidth(8, 160);
        view.onSearch(this::load);
        view.button("New booking").addActionListener(e -> {
            Booking b = new Booking();
            b.setDate(LocalDate.now().plusDays(1));
            b.setStartTime(LocalTime.of(10, 0));
            b.setEndTime(LocalTime.of(12, 0));
            b.setGroupSize(1);
            showForm(b);
        });
        view.button("Print slip (PDF)").addActionListener(e -> printSlip());
        if (user.isAdmin()) {
            view.button("Edit").addActionListener(e -> {
                Booking b = selected();
                if (b != null) {
                    showForm(b);
                }
            });
            view.button("Delete").addActionListener(e -> toggleDelete());
        } else {
            view.hideArchive();
            view.button("Cancel booking").addActionListener(e -> cancel());
        }
        load();
    }

    public TablePanel getView() {
        return view;
    }

    void load() {
        try {
            bookings = dao.search(view.getKeyword(), view.isArchiveShown(), user.isAdmin() ? null : user.getUserId());
        } catch (SQLException ex) {
            view.showError("Could not load bookings: " + ex.getMessage());
            return;
        }
        List<Object[]> rows = new ArrayList<>(bookings.size());
        for (Booking b : bookings) {
            rows.add(new Object[] {
                b.getBookingId(), b.getDate(), b.getStartTime(), b.getEndTime(), b.getRoomCode(), b.getRoomName(),
                b.getUserName(), b.getGroupSize(), b.getPurpose(), Labels.pretty(b.getStatus())
            });
        }
        view.setRows(rows);
    }

    private Booking selected() {
        int id = view.getSelectedId();
        if (id < 0) {
            view.showError("Select a booking first.");
            return null;
        }
        return bookings.stream().filter(b -> b.getBookingId() == id).findFirst().orElse(null);
    }

    /** Opens the booking form. bookingId 0 means a new booking. Also used by the recommender. */
    void showForm(Booking b) {
        List<Room> rooms;
        try {
            rooms = roomDao.search("", false, LocalDate.now(), LocalDate.now());
        } catch (SQLException ex) {
            view.showError(ex.getMessage());
            return;
        }
        boolean adding = b.getBookingId() == 0;
        if (adding) { // only offer rooms this user may book (a room picked on the map stays, so the reason is explained)
            rooms.removeIf(r -> !canUse(r) && r.getRoomId() != b.getRoomId());
        }
        JComboBox<Room> room = new JComboBox<>(rooms.toArray(new Room[0]));
        rooms.stream().filter(r -> r.getRoomId() == b.getRoomId()
                        || b.getRoomId() == 0 && "STUDENT".equals(user.getRole()) && "CARREL".equals(r.getRoomType()))
                .findFirst().ifPresent(room::setSelectedItem); // students start on a carrel, the room they need most
        // new bookings: past dates are not offered; edits keep the booking's own date even if it has passed
        DateField date = Pickers.datePicker(b.getDate(), adding ? LocalDate.now() : null);
        JComboBox<LocalTime> start = Pickers.timePicker(b.getStartTime());
        JComboBox<LocalTime> end = Pickers.timePicker(b.getEndTime());
        JSpinner group = Pickers.numberPicker(b.getGroupSize(), 1, 500);
        if (adding) {
            // small helpers so the form starts valid: group size follows the room's minimum,
            // and moving the start time keeps a sensible end time (2 hours, or the room's limit)
            Runnable fitGroup = () -> {
                Room r = (Room) room.getSelectedItem();
                if (r != null && (Integer) group.getValue() < r.getMinPeople()) {
                    group.setValue(r.getMinPeople());
                }
            };
            room.addActionListener(ev -> fitGroup.run());
            fitGroup.run();
            start.addActionListener(ev -> {
                LocalTime s = (LocalTime) start.getSelectedItem();
                Room r = (Room) room.getSelectedItem();
                if (s != null) {
                    LocalTime want = s.plusHours(r != null && r.getMaxHours() > 0 ? Math.min(2, (int) r.getMaxHours()) : 2);
                    end.setSelectedItem(want.isAfter(CLOSES) || want.isBefore(s) ? CLOSES : want);
                }
            });
        }
        JTextField purpose = new JTextField(b.getPurpose() == null ? "" : b.getPurpose(), 25);
        purpose.putClientProperty("JTextField.placeholderText", "e.g. FYP discussion, group revision, thesis meeting");
        JComboBox<String> status = new JComboBox<>(STATUSES);
        status.setSelectedItem(b.getStatus());
        Object[] form = user.isAdmin() && !adding
                ? new Object[] {"Room:", room, "Date:", date, "Start time:", start, "End time:", end,
                    "Number of people:", group, "Purpose:", purpose, "Status:", status}
                : new Object[] {"Room:", room, "Date:", date, "Start time:", start, "End time:", end,
                    "Number of people:", group, "Purpose:", purpose};

        // Keep the form open until the input is valid, so the user never has to retype anything.
        while (view.showForm(adding ? "New booking" : "Edit booking", form)) {
            Room r = (Room) room.getSelectedItem();
            LocalDate d = Pickers.dateOf(date);
            LocalTime s = Pickers.timeOf(start);
            LocalTime e = Pickers.timeOf(end);
            int size = (Integer) group.getValue();
            String error = validate(r, d, s, e, size, adding);
            if (error == null && adding && !canUse(r)) {
                error = "The " + r.getRoomNameEn() + " is only for postgraduate students (matric no. starting with M or P)."
                        + (user.getIdNumber() == null ? "\nIf you are one, add your matric no. in Account settings first." : "");
            }
            try {
                if (error == null && dao.hasClash(r.getRoomId(), d, s, e, b.getBookingId())) {
                    error = r.getRoomCode() + " is already booked between " + s + " and " + e + " on " + Labels.day(d)
                            + ".\nPick another time or room, or use the Smart Recommender to find a free one.";
                }
                // checked for new bookings only, so an admin can still correct existing ones
                String other = error == null && adding ? dao.userClash(user.getUserId(), d, s, e, 0) : null;
                if (other != null) {
                    error = "You already have a booking in " + other
                            + " that overlaps " + Labels.slot(s, e) + " on " + Labels.day(d)
                            + ".\nOne person can hold only one room at a time. Pick another time, or cancel the other booking first.";
                }
                if (error != null) {
                    view.showError(error);
                    continue;
                }
                Set<Integer> faulty = equipmentDao.findRoomIdsWithFaultyCore();
                if (faulty.contains(r.getRoomId()) && !view.confirm("Heads up: some key equipment in " + r.getRoomCode()
                        + " is under maintenance or broken.\nBook it anyway?")) {
                    continue;
                }
                String congestion = congestionMessage(d, s, e);
                if (congestion.startsWith("PEAK") && !view.confirm("This is a very busy time.\n" + congestion + "\n\nBook anyway?")) {
                    continue;
                }
                b.setUserId(adding ? user.getUserId() : b.getUserId());
                b.setRoomId(r.getRoomId());
                b.setDate(d);
                b.setStartTime(s);
                b.setEndTime(e);
                b.setGroupSize(size);
                b.setPurpose(purpose.getText().trim());
                b.setStatus(user.isAdmin() && !adding ? (String) status.getSelectedItem() : b.getStatus());
                if (adding) {
                    dao.insert(b);
                    view.showInfo("You're booked!\n\n" + r.getRoomName() + " (" + r.getRoomCode() + ")\n"
                            + Labels.day(d) + ", " + Labels.slot(s, e) + "\n\nYou can print a slip from the Bookings tab.");
                } else {
                    dao.update(b);
                }
            } catch (SQLException ex) {
                view.showError("Save failed: " + ex.getMessage());
            }
            break;
        }
        load();
    }

    /** Postgraduate rooms: postgraduate students (matric no. starting with M or P) and admins only. */
    boolean canUse(Room room) {
        if (!room.isPostgraduateOnly() || user.isAdmin()) {
            return true;
        }
        String id = user.getIdNumber();
        return "STUDENT".equals(user.getRole()) && id != null && (id.startsWith("M") || id.startsWith("P"));
    }

    /** Returns an error message, or null when the input is valid. */
    static String validate(Room room, LocalDate date, LocalTime start, LocalTime end, int groupSize, boolean isNew) {
        if (room == null) {
            return "Choose a room.";
        }
        if (date == null || start == null || end == null) {
            return "Please pick a date and a start and end time.";
        }
        if (!end.isAfter(start)) {
            return "The end time must be later than the start time.";
        }
        if (start.isBefore(OPENS) || end.isAfter(CLOSES)) {
            java.time.format.DateTimeFormatter ampm = java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH);
            return "Rooms can only be booked from " + OPENS.format(ampm) + " to " + CLOSES.format(ampm) + ".";
        }
        if (!Pickers.isOpenDay(date)) {
            return "The library is closed on Saturdays and Sundays. Please pick a weekday.";
        }
        if (Pickers.hitsFridayBreak(date, start, end)) {
            return "On Fridays the library closes for Friday prayers from 12:15 PM to 2:45 PM.\n"
                    + "Please book a time that ends by 12:00 PM or starts from 3:00 PM.";
        }
        if (room.getMaxHours() > 0 && java.time.Duration.between(start, end).toMinutes() > room.getMaxHours() * 60) {
            return Labels.pretty(room.getRoomType()) + "s can be booked for at most "
                    + (int) room.getMaxHours() + " hours at a time. Please choose a shorter time.";
        }
        if (isNew && date.isBefore(LocalDate.now())) {
            return "That date has already passed. Please pick today or a later date.";
        }
        if (groupSize <= 0) {
            return "Please enter how many people will attend.";
        }
        if (groupSize < room.getMinPeople()) {
            return room.getRoomNameEn() + " is for groups of " + room.getMinPeople() + " to " + room.getCapacity()
                    + " people. For fewer people, try a carrel room.";
        }
        if (groupSize > room.getCapacity()) {
            return room.getRoomName() + " only fits " + room.getCapacity() + " people. Please choose a bigger room.";
        }
        return null;
    }

    /**
     * Congestion forecaster: "LEVEL: ..." for the slot. When PEAK, suggests the quietest
     * 2-hour block that day.
     */
    String congestionMessage(LocalDate date, LocalTime start, LocalTime end) throws SQLException {
        int totalRooms = roomDao.countActive();
        List<BookingDAO.Slot> day = dao.findSlotsOnDate(date); // one query, then every slot is checked in memory
        int busy = UtilizationCalculator.busyRooms(day, start, end);
        String level = UtilizationCalculator.congestionLevel(busy, totalRooms);
        String msg = level + ": " + busy + " of " + totalRooms + " rooms are already booked in this slot.";
        if (!level.equals("PEAK")) {
            return msg;
        }
        LocalTime best = OPENS;
        int bestBusy = Integer.MAX_VALUE;
        for (LocalTime t = OPENS; t.isBefore(CLOSES); t = t.plusHours(2)) {
            int n = UtilizationCalculator.busyRooms(day, t, t.plusHours(2));
            if (n < bestBusy) {
                bestBusy = n;
                best = t;
            }
        }
        return msg + " Off-peak suggestion: " + best + "-" + best.plusHours(2) + " (" + bestBusy + " rooms booked).";
    }

    private void printSlip() {
        Booking b = selected();
        if (b == null) {
            return;
        }
        File file = new File(System.getProperty("user.home"), "HikmahSpace-Booking-" + b.getBookingId() + ".pdf");
        try {
            PdfReportGenerator.bookingSlip(b, equipmentDao.findByRoom(b.getRoomId()), file);
            openFile(file, view);
        } catch (Exception ex) {
            view.showError("Could not create PDF: " + ex.getMessage());
        }
    }

    /** Opens the PDF if the OS allows it, and always tells the user where it was saved. */
    static void openFile(File file, Component parent) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file);
            }
        } catch (Exception ignored) {
            // no PDF viewer: the message below still gives the path
        }
        JOptionPane.showMessageDialog(parent, "Saved: " + file.getAbsolutePath());
    }

    /** Students and lecturers: cancel one of their own confirmed bookings that has not started yet. */
    private void cancel() {
        Booking b = selected();
        if (b == null) {
            return;
        }
        if (!"CONFIRMED".equals(b.getStatus())) {
            view.showError("This booking is already " + Labels.pretty(b.getStatus()).toLowerCase() + ", so it can't be cancelled.");
            return;
        }
        if (!LocalDateTime.of(b.getDate(), b.getStartTime()).isAfter(LocalDateTime.now())) {
            view.showError("This booking has already started, so it can't be cancelled.");
            return;
        }
        if (!view.confirm("Cancel your booking for " + b.getRoomCode() + " (" + b.getRoomName() + ") on "
                + Labels.day(b.getDate()) + ", " + Labels.slot(b.getStartTime(), b.getEndTime()) + "?"
                + "\n\nThe room becomes free for others. This can't be undone; to use the room again, make a new booking.")) {
            return;
        }
        try {
            if (!dao.cancel(b.getBookingId(), user.getUserId())) {
                view.showError("This booking could not be cancelled. It may have changed; the list is refreshed.");
            }
        } catch (SQLException ex) {
            view.showError("Failed: " + ex.getMessage());
        }
        load();
    }

    private void toggleDelete() {
        Booking b = selected();
        if (b == null) {
            return;
        }
        boolean archived = view.isArchiveShown();
        if (!view.confirm((archived ? "Restore" : "Delete") + " the booking for " + b.getRoomCode() + " (" + b.getRoomName() + ") on "
                + Labels.day(b.getDate()) + ", " + Labels.slot(b.getStartTime(), b.getEndTime()) + "?"
                + (archived ? "" : "\n\nIt moves to the archive, so you can restore it later."))) {
            return;
        }
        try {
            dao.setDeleted(b.getBookingId(), !archived);
        } catch (SQLException ex) {
            view.showError("Failed: " + ex.getMessage());
        }
        load();
    }
}
