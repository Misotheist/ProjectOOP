package com.hikmahspace.model;

import java.time.LocalTime;
import java.util.List;

/** Calculation module: room utilization and peak-hour congestion. */
public final class UtilizationCalculator {

    private UtilizationCalculator() {
    }

    /** Utilization % = booked hours / total operating hours x 100, capped at 100. */
    public static double utilizationPercent(double bookedHours, double openHoursPerDay, int days) {
        double totalHours = openHoursPerDay * days;
        if (totalHours <= 0) {
            return 0;
        }
        return Math.min(100.0, bookedHours / totalHours * 100.0);
    }

    /** Number of different rooms with a booking overlapping [start, end). */
    public static int busyRooms(List<BookingDAO.Slot> slots, LocalTime start, LocalTime end) {
        return (int) slots.stream()
                .filter(s -> s.start().isBefore(end) && s.end().isAfter(start))
                .mapToInt(BookingDAO.Slot::roomId)
                .distinct()
                .count();
    }

    /**
     * Congestion level for one 2-hour block: share of rooms already booked in it.
     * Below 40% is LOW, below 75% is MODERATE, otherwise PEAK.
     */
    public static String congestionLevel(int roomsBookedInSlot, int totalRooms) {
        if (totalRooms <= 0) {
            return "LOW";
        }
        double score = (double) roomsBookedInSlot / totalRooms * 100.0;
        if (score < 40) {
            return "LOW";
        }
        return score < 75 ? "MODERATE" : "PEAK";
    }
}
