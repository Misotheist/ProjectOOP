package com.hikmahspace.view;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/** Turns database codes into words people read easily, e.g. POSTGRADUATE -> "Postgraduate room". */
public final class Labels {

    private static final Map<String, String> SPECIAL = Map.of(
            "CARREL", "Carrel room", "DISCUSSION", "Discussion room", "POSTGRADUATE", "Postgraduate room",
            "SEMINAR", "Seminar room", "SMART", "Smart room", "TRAINING", "Training room",
            "VIEWING", "Viewing room", "MEETING", "Meeting room");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);

    private Labels() {
    }

    /** "SOFTWARE_ENGINEERING" -> "Software Engineering". */
    public static String pretty(String code) {
        if (code == null) {
            return "";
        }
        if (SPECIAL.containsKey(code)) {
            return SPECIAL.get(code);
        }
        StringBuilder sb = new StringBuilder();
        for (String word : code.toLowerCase(Locale.ROOT).split("_")) {
            if (!word.isEmpty()) {
                sb.append(sb.length() == 0 ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return sb.toString();
    }

    /** "Today", "Tomorrow" or "Sat, 12 Dec". */
    public static String day(LocalDate date) {
        LocalDate today = LocalDate.now();
        if (date.equals(today)) {
            return "Today";
        }
        return date.equals(today.plusDays(1)) ? "Tomorrow" : date.format(DAY);
    }

    /** "10:00 - 12:00". */
    public static String slot(LocalTime start, LocalTime end) {
        return start + " - " + end;
    }
}
