package com.hikmahspace.model;

import com.hikmahspace.util.DBConnection;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Database access for bookings, including clash checks and analytics queries. */
public class BookingDAO {

    // A booking "counts" if it is not soft-deleted and not cancelled.
    private static final String ACTIVE = "b.is_deleted = 0 AND b.status <> 'CANCELLED'";

    /** Lists bookings. userId = null means all users (admin). */
    public List<Booking> search(String keyword, boolean archived, Integer userId) throws SQLException {
        String sql = "SELECT b.*, u.full_name, r.room_code, r.room_name, r.zone, r.level FROM bookings b "
                + "JOIN users u ON u.user_id = b.user_id JOIN rooms r ON r.room_id = b.room_id "
                + "WHERE b.is_deleted = ? AND (? IS NULL OR b.user_id = ?) "
                + "AND (r.room_code LIKE ? OR r.room_name LIKE ? OR u.full_name LIKE ? OR u.id_number LIKE ? "
                + "OR b.purpose LIKE ? OR b.status LIKE ? OR b.booking_date LIKE ?) "
                + "ORDER BY b.booking_date DESC, b.start_time";
        String like = "%" + keyword.trim() + "%";
        List<Booking> list = new ArrayList<>();
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setBoolean(1, archived);
            ps.setObject(2, userId);
            ps.setObject(3, userId);
            for (int i = 4; i <= 10; i++) {
                ps.setString(i, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    /** True if the room already has an active booking overlapping this slot. */
    public boolean hasClash(int roomId, LocalDate date, LocalTime start, LocalTime end, int excludeBookingId)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM bookings b WHERE " + ACTIVE
                + " AND b.room_id = ? AND b.booking_date = ? AND b.start_time < ? AND b.end_time > ?"
                + " AND b.booking_id <> ?";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setInt(1, roomId);
            ps.setDate(2, Date.valueOf(date));
            ps.setTime(3, Time.valueOf(end));
            ps.setTime(4, Time.valueOf(start));
            ps.setInt(5, excludeBookingId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /**
     * Room code of another active booking the same person already has in this slot, or null.
     * One person can only be in one room at a time, so this stops people holding several rooms "just in case".
     */
    public String userClash(int userId, LocalDate date, LocalTime start, LocalTime end, int excludeBookingId)
            throws SQLException {
        String sql = "SELECT r.room_code FROM bookings b JOIN rooms r ON r.room_id = b.room_id WHERE " + ACTIVE
                + " AND b.user_id = ? AND b.booking_date = ? AND b.start_time < ? AND b.end_time > ?"
                + " AND b.booking_id <> ? LIMIT 1";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(date));
            ps.setTime(3, Time.valueOf(end));
            ps.setTime(4, Time.valueOf(start));
            ps.setInt(5, excludeBookingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** IDs of rooms that are already booked at some point in this slot. */
    public Set<Integer> findBusyRoomIds(LocalDate date, LocalTime start, LocalTime end) throws SQLException {
        String sql = "SELECT DISTINCT b.room_id FROM bookings b WHERE " + ACTIVE
                + " AND b.booking_date = ? AND b.start_time < ? AND b.end_time > ?";
        Set<Integer> ids = new HashSet<>();
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setDate(1, Date.valueOf(date));
            ps.setTime(2, Time.valueOf(end));
            ps.setTime(3, Time.valueOf(start));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }

    /** Active bookings overlapping a slot, by room ID (for the floor map inspector). */
    public Map<Integer, Booking> findInSlot(LocalDate date, LocalTime start, LocalTime end) throws SQLException {
        String sql = "SELECT b.*, u.full_name, r.room_code, r.room_name, r.zone, r.level FROM bookings b "
                + "JOIN users u ON u.user_id = b.user_id JOIN rooms r ON r.room_id = b.room_id WHERE " + ACTIVE
                + " AND b.booking_date = ? AND b.start_time < ? AND b.end_time > ? ORDER BY b.start_time";
        Map<Integer, Booking> byRoom = new LinkedHashMap<>();
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setDate(1, Date.valueOf(date));
            ps.setTime(2, Time.valueOf(end));
            ps.setTime(3, Time.valueOf(start));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Booking b = map(rs);
                    byRoom.putIfAbsent(b.getRoomId(), b);
                }
            }
        }
        return byRoom;
    }

    /** Start/end of one active booking, for in-memory slot checks. */
    public record Slot(int roomId, LocalTime start, LocalTime end) {
    }

    /** All active bookings on a date, in one query (used to check many time slots at once). */
    public List<Slot> findSlotsOnDate(LocalDate date) throws SQLException {
        String sql = "SELECT b.room_id, b.start_time, b.end_time FROM bookings b WHERE " + ACTIVE + " AND b.booking_date = ?";
        List<Slot> slots = new ArrayList<>();
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setDate(1, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    slots.add(new Slot(rs.getInt(1), rs.getTime(2).toLocalTime(), rs.getTime(3).toLocalTime()));
                }
            }
        }
        return slots;
    }

    /** Number of bookings starting in each 2-hour block between two dates, e.g. "08:00" -> 5. */
    public Map<String, Integer> countByTwoHourBlock(LocalDate from, LocalDate to) throws SQLException {
        String sql = "SELECT FLOOR(HOUR(b.start_time) / 2) * 2 AS h, COUNT(*) FROM bookings b WHERE " + ACTIVE
                + " AND b.booking_date BETWEEN ? AND ? GROUP BY h ORDER BY h";
        Map<String, Integer> counts = new LinkedHashMap<>();
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    counts.put(String.format("%02d:00", rs.getInt(1)), rs.getInt(2));
                }
            }
        }
        return counts;
    }

    /** Booked hours per library zone between two dates, e.g. "A" -> 12.0. */
    public Map<String, Double> bookedHoursByBlock(LocalDate from, LocalDate to) throws SQLException {
        String sql = "SELECT r.zone, SUM(TIME_TO_SEC(TIMEDIFF(b.end_time, b.start_time))) / 3600 FROM bookings b "
                + "JOIN rooms r ON r.room_id = b.room_id WHERE " + ACTIVE
                + " AND b.booking_date BETWEEN ? AND ? GROUP BY r.zone ORDER BY r.zone";
        Map<String, Double> hours = new LinkedHashMap<>();
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    hours.put(rs.getString(1), rs.getDouble(2));
                }
            }
        }
        return hours;
    }

    public void insert(Booking b) throws SQLException {
        String sql = "INSERT INTO bookings (user_id, room_id, booking_date, start_time, end_time, group_size, purpose) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setInt(1, b.getUserId());
            ps.setInt(2, b.getRoomId());
            ps.setDate(3, Date.valueOf(b.getDate()));
            ps.setTime(4, Time.valueOf(b.getStartTime()));
            ps.setTime(5, Time.valueOf(b.getEndTime()));
            ps.setInt(6, b.getGroupSize());
            ps.setString(7, b.getPurpose());
            ps.executeUpdate();
        }
    }

    public void update(Booking b) throws SQLException {
        String sql = "UPDATE bookings SET room_id = ?, booking_date = ?, start_time = ?, end_time = ?, "
                + "group_size = ?, purpose = ?, status = ? WHERE booking_id = ?";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setInt(1, b.getRoomId());
            ps.setDate(2, Date.valueOf(b.getDate()));
            ps.setTime(3, Time.valueOf(b.getStartTime()));
            ps.setTime(4, Time.valueOf(b.getEndTime()));
            ps.setInt(5, b.getGroupSize());
            ps.setString(6, b.getPurpose());
            ps.setString(7, b.getStatus());
            ps.setInt(8, b.getBookingId());
            ps.executeUpdate();
        }
    }

    /**
     * Cancels the user's own confirmed booking. The WHERE clause re-checks owner and status, so a student or lecturer
     * can never cancel someone else's booking. Returns false if nothing was cancelled.
     */
    public boolean cancel(int bookingId, int userId) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare(
                "UPDATE bookings SET status = 'CANCELLED' WHERE booking_id = ? AND user_id = ? AND status = 'CONFIRMED' AND is_deleted = 0")) {
            ps.setInt(1, bookingId);
            ps.setInt(2, userId);
            return ps.executeUpdate() == 1;
        }
    }

    /** Soft delete (true) or restore (false). */
    public void setDeleted(int bookingId, boolean deleted) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare("UPDATE bookings SET is_deleted = ? WHERE booking_id = ?")) {
            ps.setBoolean(1, deleted);
            ps.setInt(2, bookingId);
            ps.executeUpdate();
        }
    }

    private Booking map(ResultSet rs) throws SQLException {
        Booking b = new Booking();
        b.setBookingId(rs.getInt("booking_id"));
        b.setUserId(rs.getInt("user_id"));
        b.setRoomId(rs.getInt("room_id"));
        b.setDate(rs.getDate("booking_date").toLocalDate());
        b.setStartTime(rs.getTime("start_time").toLocalTime());
        b.setEndTime(rs.getTime("end_time").toLocalTime());
        b.setGroupSize(rs.getInt("group_size"));
        b.setPurpose(rs.getString("purpose"));
        b.setStatus(rs.getString("status"));
        b.setDeleted(rs.getBoolean("is_deleted"));
        b.setUserName(rs.getString("full_name"));
        b.setRoomCode(rs.getString("room_code"));
        b.setRoomName(rs.getString("room_name"));
        b.setZone(rs.getString("zone"));
        b.setLevel(rs.getInt("level"));
        return b;
    }
}
