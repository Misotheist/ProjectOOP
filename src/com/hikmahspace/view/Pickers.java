package com.hikmahspace.view;

import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.time.LocalDate;
import java.time.LocalTime;

/** Date, time and number pickers, so users never have to type a date or time format. */
public final class Pickers {

    public static final LocalTime OPENS = LocalTime.of(8, 0);
    public static final LocalTime CLOSES = LocalTime.of(22, 0); // the library closes at 10 p.m.
    /** On Fridays the library closes for Friday prayers (guidebook: 12.15 pm - 2.45 pm). */
    public static final LocalTime FRIDAY_BREAK_FROM = LocalTime.of(12, 15);
    public static final LocalTime FRIDAY_BREAK_TO = LocalTime.of(14, 45);

    /** Semester hours: open Monday to Friday, closed on Saturday and Sunday. */
    public static boolean isOpenDay(LocalDate date) {
        return date.getDayOfWeek() != java.time.DayOfWeek.SATURDAY && date.getDayOfWeek() != java.time.DayOfWeek.SUNDAY;
    }

    /** True when start-end overlaps the Friday prayer break. */
    public static boolean hitsFridayBreak(LocalDate date, LocalTime start, LocalTime end) {
        return date.getDayOfWeek() == java.time.DayOfWeek.FRIDAY && start.isBefore(FRIDAY_BREAK_TO) && end.isAfter(FRIDAY_BREAK_FROM);
    }

    private Pickers() {
    }

    /** A click-to-pick calendar date, e.g. "Sat, 12 Dec 2026"; nothing is typed. */
    public static DateField datePicker(LocalDate initial) {
        return datePicker(initial, null);
    }

    /** Same, but days before earliest (e.g. today for new bookings) cannot be picked; null means no limit. */
    public static DateField datePicker(LocalDate initial, LocalDate earliest) {
        return new DateField(initial, earliest);
    }

    public static LocalDate dateOf(DateField datePicker) {
        return datePicker.getDate();
    }

    /** Times from opening to closing in 30-minute steps. */
    public static JComboBox<LocalTime> timePicker(LocalTime initial) {
        JComboBox<LocalTime> box = new JComboBox<>();
        for (LocalTime t = OPENS; !t.isAfter(CLOSES); t = t.plusMinutes(30)) {
            box.addItem(t);
        }
        box.setSelectedItem(initial);
        if (box.getSelectedItem() == null || !box.getSelectedItem().equals(initial)) {
            box.addItem(initial); // keep an existing off-grid time selectable
            box.setSelectedItem(initial);
        }
        return box;
    }

    public static LocalTime timeOf(JComboBox<LocalTime> timePicker) {
        return (LocalTime) timePicker.getSelectedItem();
    }

    public static JSpinner numberPicker(int initial, int min, int max) {
        return new JSpinner(new SpinnerNumberModel(Math.max(min, Math.min(max, initial)), min, max, 1));
    }
}
