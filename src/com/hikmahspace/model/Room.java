package com.hikmahspace.model;

import java.awt.Polygon;

/** One row of the rooms table, plus booked hours used for utilization. */
public class Room {

    /** Same values as the rooms.room_type ENUM in the database. */
    public static final String[] ROOM_TYPES = {
        "CARREL", "DISCUSSION", "POSTGRADUATE", "SEMINAR", "SMART", "TRAINING", "VIEWING", "MEETING"
    };

    private int roomId;
    private String roomCode;
    private String roomName;
    private String zone;
    private int level;
    private String roomType;
    private String roomNameEn;
    private int minPeople = 1;
    private double maxHours; // 0 = no limit
    private int capacity;
    private double openHoursPerDay;
    private boolean deleted;
    private double bookedHours;
    private String polygonCoords;

    public int getRoomId() { return roomId; }
    public void setRoomId(int roomId) { this.roomId = roomId; }

    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }

    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }

    public String getRoomType() { return roomType; }
    public void setRoomType(String roomType) { this.roomType = roomType; }

    public String getRoomNameEn() { return roomNameEn; }
    public void setRoomNameEn(String roomNameEn) { this.roomNameEn = roomNameEn; }

    public int getMinPeople() { return minPeople; }
    public void setMinPeople(int minPeople) { this.minPeople = minPeople; }

    public double getMaxHours() { return maxHours; }
    public void setMaxHours(double maxHours) { this.maxHours = maxHours; }

    /** Postgraduate rooms are for postgraduate students only (matric no. starting with M or P). */
    public boolean isPostgraduateOnly() { return "POSTGRADUATE".equals(roomType); }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    public double getOpenHoursPerDay() { return openHoursPerDay; }
    public void setOpenHoursPerDay(double openHoursPerDay) { this.openHoursPerDay = openHoursPerDay; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public double getBookedHours() { return bookedHours; }
    public void setBookedHours(double bookedHours) { this.bookedHours = bookedHours; }

    public String getPolygonCoords() { return polygonCoords; }
    public void setPolygonCoords(String polygonCoords) { this.polygonCoords = polygonCoords; }

    /** The room's shape on its floor map, or null if it has none. Format: "x1,y1;x2,y2;...". */
    public Polygon toPolygon() {
        if (polygonCoords == null || polygonCoords.isBlank()) {
            return null;
        }
        Polygon polygon = new Polygon();
        for (String point : polygonCoords.trim().split("[;\\s]+")) {
            String[] xy = point.split(",");
            polygon.addPoint(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
        }
        return polygon;
    }

    /** Shown in combo boxes. */
    @Override
    public String toString() {
        return roomCode + " - " + (roomNameEn != null ? roomNameEn : roomName) + " (" + capacity + (capacity == 1 ? " seat)" : " seats)");
    }
}
