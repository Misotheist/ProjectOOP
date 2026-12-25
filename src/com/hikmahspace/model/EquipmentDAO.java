package com.hikmahspace.model;

import com.hikmahspace.util.DBConnection;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Database access for equipment: view, search, add, update and soft delete. */
public class EquipmentDAO {

    private static final String SELECT = "SELECT e.*, r.room_code FROM equipment e "
            + "JOIN rooms r ON r.room_id = e.room_id ";

    public List<Equipment> search(String keyword, boolean archived) throws SQLException {
        String sql = SELECT + "WHERE e.is_deleted = ? AND (e.asset_tag LIKE ? OR e.name LIKE ? "
                + "OR e.status LIKE ? OR r.room_code LIKE ?) ORDER BY r.room_code, e.asset_tag";
        String like = "%" + keyword.trim() + "%";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setBoolean(1, archived);
            for (int i = 2; i <= 5; i++) {
                ps.setString(i, like);
            }
            return list(ps);
        }
    }

    /** Active equipment in one room, for the booking slip. */
    public List<Equipment> findByRoom(int roomId) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare(SELECT + "WHERE e.room_id = ? AND e.is_deleted = 0")) {
            ps.setInt(1, roomId);
            return list(ps);
        }
    }

    /** Active equipment that is not AVAILABLE, for the monthly report. */
    public List<Equipment> findNeedingAttention() throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare(
                SELECT + "WHERE e.is_deleted = 0 AND e.status <> 'AVAILABLE' ORDER BY r.room_code")) {
            return list(ps);
        }
    }

    /** Rooms where a core item is under MAINTENANCE or BROKEN. */
    public Set<Integer> findRoomIdsWithFaultyCore() throws SQLException {
        String sql = "SELECT DISTINCT room_id FROM equipment "
                + "WHERE is_core = 1 AND is_deleted = 0 AND status <> 'AVAILABLE'";
        Set<Integer> ids = new HashSet<>();
        try (PreparedStatement ps = DBConnection.prepare(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getInt(1));
            }
        }
        return ids;
    }

    public void insert(Equipment e) throws SQLException {
        String sql = "INSERT INTO equipment (room_id, asset_tag, name, status, is_core) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setInt(1, e.getRoomId());
            ps.setString(2, e.getAssetTag());
            ps.setString(3, e.getName());
            ps.setString(4, e.getStatus());
            ps.setBoolean(5, e.isCore());
            ps.executeUpdate();
        }
    }

    public void update(Equipment e) throws SQLException {
        String sql = "UPDATE equipment SET room_id = ?, name = ?, status = ?, is_core = ? WHERE equipment_id = ?";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setInt(1, e.getRoomId());
            ps.setString(2, e.getName());
            ps.setString(3, e.getStatus());
            ps.setBoolean(4, e.isCore());
            ps.setInt(5, e.getEquipmentId());
            ps.executeUpdate();
        }
    }

    /** Soft delete (true) or restore (false). */
    public void setDeleted(int equipmentId, boolean deleted) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare("UPDATE equipment SET is_deleted = ? WHERE equipment_id = ?")) {
            ps.setBoolean(1, deleted);
            ps.setInt(2, equipmentId);
            ps.executeUpdate();
        }
    }

    private List<Equipment> list(PreparedStatement ps) throws SQLException {
        List<Equipment> items = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Equipment e = new Equipment();
                e.setEquipmentId(rs.getInt("equipment_id"));
                e.setRoomId(rs.getInt("room_id"));
                e.setRoomCode(rs.getString("room_code"));
                e.setAssetTag(rs.getString("asset_tag"));
                e.setName(rs.getString("name"));
                e.setStatus(rs.getString("status"));
                e.setCore(rs.getBoolean("is_core"));
                e.setDeleted(rs.getBoolean("is_deleted"));
                items.add(e);
            }
        }
        return items;
    }
}
