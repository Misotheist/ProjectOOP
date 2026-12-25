package com.hikmahspace.model;

import java.time.LocalDate;
import java.time.LocalTime;

/** One row of the bookings table, plus room and user details for display. */
public class Booking {

    private int bookingId;
    private int userId;
    private int roomId;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    private int groupSize;
    private String purpose;
    private String status = "CONFIRMED";
    private boolean deleted;
    private String userName;
    private String roomCode;
    private String roomName;
    private String zone;
    private int level;

    public int getBookingId() { return bookingId; }
    public void setBookingId(int bookingId) { this.bookingId = bookingId; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public int getRoomId() { return roomId; }
    public void setRoomId(int roomId) { this.roomId = roomId; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public int getGroupSize() { return groupSize; }
    public void setGroupSize(int groupSize) { this.groupSize = groupSize; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }

    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }

    public String getZone() { return zone; }
    public void setZone(String block) { this.zone = block; }

    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
}
