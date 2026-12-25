package com.hikmahspace.model;

import com.hikmahspace.util.DBConnection;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Database access for rooms: view, search, update and soft delete. */
public class RoomDAO {

    private static final String SELECT_ROOMS =
            "SELECT r.*, COALESCE(SUM(TIME_TO_SEC(TIMEDIFF(b.end_time, b.start_time))) / 3600, 0) AS booked_hours "
            + "FROM rooms r "
            + "LEFT JOIN bookings b ON b.room_id = r.room_id AND b.is_deleted = 0 "
            + "  AND b.status <> 'CANCELLED' AND b.booking_date BETWEEN ? AND ? "
            + "WHERE r.is_deleted = ? AND (r.room_code LIKE ? OR r.room_name LIKE ? "
            + "  OR r.room_name_en LIKE ? OR r.zone LIKE ? OR r.room_type LIKE ?) "
            + "GROUP BY r.room_id ORDER BY r.level, r.zone, r.room_code";

    /**
     * Lists rooms matching the keyword (empty keyword = all).
     * Booked hours are counted for bookings between from and to, inclusive.
     */
    public List<Room> search(String keyword, boolean archived, LocalDate from, LocalDate to) throws SQLException {
        String like = "%" + keyword.trim() + "%";
        List<Room> rooms = new ArrayList<>();
        try (PreparedStatement ps = DBConnection.prepare(SELECT_ROOMS)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            ps.setBoolean(3, archived);
            for (int i = 4; i <= 8; i++) {
                ps.setString(i, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rooms.add(map(rs));
                }
            }
        }
        return rooms;
    }

    public int countActive() throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare("SELECT COUNT(*) FROM rooms WHERE is_deleted = 0");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public void update(Room room) throws SQLException {
        String sql = "UPDATE rooms SET room_name = ?, room_type = ?, capacity = ? WHERE room_id = ?";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setString(1, room.getRoomName());
            ps.setString(2, room.getRoomType());
            ps.setInt(3, room.getCapacity());
            ps.setInt(4, room.getRoomId());
            ps.executeUpdate();
        }
    }

    /** Soft delete (true) or restore (false). The row is never removed. */
    public void setDeleted(int roomId, boolean deleted) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare("UPDATE rooms SET is_deleted = ? WHERE room_id = ?")) {
            ps.setBoolean(1, deleted);
            ps.setInt(2, roomId);
            ps.executeUpdate();
        }
    }

    private Room map(ResultSet rs) throws SQLException {
        Room r = new Room();
        r.setRoomId(rs.getInt("room_id"));
        r.setRoomCode(rs.getString("room_code"));
        r.setRoomName(rs.getString("room_name"));
        r.setZone(rs.getString("zone"));
        r.setLevel(rs.getInt("level"));
        r.setRoomType(rs.getString("room_type"));
        r.setRoomNameEn(rs.getString("room_name_en"));
        r.setMinPeople(rs.getInt("min_people"));
        r.setMaxHours(rs.getDouble("max_hours"));
        r.setCapacity(rs.getInt("capacity"));
        r.setOpenHoursPerDay(rs.getDouble("open_hours_per_day"));
        r.setDeleted(rs.getBoolean("is_deleted"));
        r.setBookedHours(rs.getDouble("booked_hours"));
        r.setPolygonCoords(rs.getString("polygon_coords"));
        return r;
    }
}
