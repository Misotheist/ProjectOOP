package com.hikmahspace.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A date you pick by clicking: the button shows e.g. "Thu, 10 Dec 2026" and opens a month calendar.
 * Nothing is typed, so there are no format mistakes. Days before the earliest allowed date and weekends
 * (the library is closed on Saturday and Sunday) are greyed out.
 */
public class DateField extends JButton {

    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);

    private final LocalDate earliest;
    private final List<Runnable> listeners = new ArrayList<>();
    private LocalDate date;
    private YearMonth month;
    private final JPopupMenu popup = new JPopupMenu();

    public DateField(LocalDate initial, LocalDate earliest) {
        this.earliest = earliest;
        LocalDate d = earliest != null && initial.isBefore(earliest) ? earliest : initial;
        while (!Pickers.isOpenDay(d)) {
            d = d.plusDays(1); // weekend: move to Monday
        }
        this.date = d;
        setHorizontalAlignment(SwingConstants.LEFT);
        setToolTipText("Click to pick a date from the calendar");
        addActionListener(e -> {
            month = YearMonth.from(date);
            rebuild();
            popup.show(this, 0, getHeight());
        });
        refreshText();
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate d) {
        if (earliest != null && d.isBefore(earliest)) {
            d = earliest;
        }
        boolean changed = !d.equals(date);
        date = d;
        refreshText();
        if (changed) {
            listeners.forEach(Runnable::run);
        }
    }

    /** Runs after the user picks a different date. */
    public void onChange(Runnable action) {
        listeners.add(action);
    }

    private void refreshText() {
        LocalDate today = LocalDate.now();
        String hint = date.equals(today) ? "  (today)" : date.equals(today.plusDays(1)) ? "  (tomorrow)" : "";
        setText(date.format(SHOWN) + hint + "   \u25BE");
    }

    private boolean allowed(LocalDate d) {
        return (earliest == null || !d.isBefore(earliest)) && Pickers.isOpenDay(d);
    }

    /** Fills the popup with the calendar for the current month. */
    private void rebuild() {
        popup.removeAll();
        JPanel panel = new JPanel(new BorderLayout(4, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JButton prev = navButton("\u25C0", "Previous month");
        JButton next = navButton("\u25B6", "Next month");
        prev.setEnabled(earliest == null || month.isAfter(YearMonth.from(earliest)));
        prev.addActionListener(e -> { month = month.minusMonths(1); rebuild(); });
        next.addActionListener(e -> { month = month.plusMonths(1); rebuild(); });
        JLabel title = new JLabel(month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear(),
                SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() + 1));
        JPanel head = new JPanel(new BorderLayout());
        head.add(prev, BorderLayout.WEST);
        head.add(title, BorderLayout.CENTER);
        head.add(next, BorderLayout.EAST);

        JPanel grid = new JPanel(new GridLayout(0, 7, 2, 2));
        for (DayOfWeek d : DayOfWeek.values()) { // Monday first
            JLabel l = new JLabel(d.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), SwingConstants.CENTER);
            l.setForeground(UIManager.getColor("Label.disabledForeground"));
            grid.add(l);
        }
        LocalDate first = month.atDay(1);
        for (int i = 1; i < first.getDayOfWeek().getValue(); i++) {
            grid.add(new JLabel());
        }
        LocalDate today = LocalDate.now();
        Color accent = UIManager.getColor("Component.accentColor") != null
                ? UIManager.getColor("Component.accentColor") : new Color(38, 117, 191);
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate d = month.atDay(day);
            JButton b = new JButton(String.valueOf(day));
            b.setMargin(new Insets(4, 6, 4, 6));
            b.setFocusable(true);
            b.setEnabled(allowed(d));
            if (d.equals(date)) {
                b.setBackground(accent);
                b.setForeground(Color.WHITE);
                b.setFont(b.getFont().deriveFont(Font.BOLD));
            } else {
                b.putClientProperty("JButton.buttonType", "borderless");
                if (d.equals(today)) {
                    b.setFont(b.getFont().deriveFont(Font.BOLD));
                    b.setForeground(accent);
                }
            }
            b.setToolTipText(d.format(SHOWN) + (allowed(d) ? "" : Pickers.isOpenDay(d) ? " (not available)" : " (library closed)"));
            b.addActionListener(e -> pick(d));
            grid.add(b);
        }

        JPanel quick = new JPanel(new GridLayout(1, 2, 6, 0));
        JButton todayButton = new JButton("Today");
        JButton tomorrowButton = new JButton("Tomorrow");
        todayButton.setEnabled(allowed(today));
        todayButton.addActionListener(e -> pick(today));
        tomorrowButton.setEnabled(allowed(today.plusDays(1)));
        tomorrowButton.addActionListener(e -> pick(today.plusDays(1)));
        quick.add(todayButton);
        quick.add(tomorrowButton);

        panel.add(head, BorderLayout.NORTH);
        panel.add(grid, BorderLayout.CENTER);
        panel.add(quick, BorderLayout.SOUTH);
        popup.add(panel);
        popup.pack();
        popup.revalidate();
        popup.repaint();
    }

    private JButton navButton(String text, String tip) {
        JButton b = new JButton(text);
        b.putClientProperty("JButton.buttonType", "borderless");
        b.setToolTipText(tip);
        return b;
    }

    private void pick(LocalDate d) {
        popup.setVisible(false);
        setDate(d);
    }
}
