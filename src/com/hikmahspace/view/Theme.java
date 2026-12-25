package com.hikmahspace.view;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import java.awt.Color;
import java.util.Map;
import java.util.prefs.Preferences;

/** Light/dark theme switch. The choice is remembered for the next time the app starts. */
public final class Theme {

    private static final Preferences PREFS = Preferences.userNodeForPackage(Theme.class);
    private static final String KEY = "darkMode";

    private Theme() {
    }

    /**
     * Easier-on-the-eyes dark palette: brighter hint/secondary text, striped table rows,
     * a clearer selection and rounder controls. Light mode keeps FlatLaf's defaults.
     */
    private static final Map<String, String> DARK_TWEAKS = Map.ofEntries(
            Map.entry("@background", "#2b2d31"),
            Map.entry("@foreground", "#e6e7ea"),
            Map.entry("@accentColor", "#4c9aff"),
            Map.entry("Label.disabledForeground", "#a4a9b2"),
            Map.entry("Component.borderColor", "#4a4e55"),
            Map.entry("TextField.placeholderForeground", "#8c919a"),
            Map.entry("Table.alternateRowColor", "#31343a"),
            Map.entry("Table.gridColor", "#3d4047"),
            Map.entry("Table.selectionBackground", "#2f5c9e"),
            Map.entry("Table.selectionForeground", "#ffffff"),
            Map.entry("TableHeader.background", "#33363c"),
            Map.entry("TabbedPane.underlineColor", "#4c9aff"),
            Map.entry("TabbedPane.selectedBackground", "#363940"),
            Map.entry("Button.arc", "8"),
            Map.entry("Component.arc", "8"),
            Map.entry("TextComponent.arc", "8"));

    /** Call once at start-up, before any window is created. */
    public static void applySaved() {
        install(PREFS.getBoolean(KEY, false));
    }

    private static void install(boolean dark) {
        if (dark) {
            FlatDarkLaf laf = new FlatDarkLaf();
            laf.setExtraDefaults(DARK_TWEAKS);
            FlatLaf.setup(laf);
        } else {
            FlatLightLaf.setup();
        }
    }

    /** Status colours (green/amber/red) brightened in dark mode so they stay readable on the dark background. */
    public static Color readable(Color c) {
        if (c == null || !isDark()) {
            return c;
        }
        return new Color(c.getRed() + (255 - c.getRed()) * 3 / 10, c.getGreen() + (255 - c.getGreen()) * 3 / 10,
                c.getBlue() + (255 - c.getBlue()) * 3 / 10);
    }

    /** The same as {@link #readable(Color)}, as #rrggbb for HTML labels. */
    public static String hex(Color c) {
        Color r = readable(c);
        return String.format("#%02x%02x%02x", r.getRed(), r.getGreen(), r.getBlue());
    }

    public static boolean isDark() {
        return FlatLaf.isLafDark();
    }

    /** Switches theme, repaints every open window and remembers the choice. */
    public static void setDark(boolean dark) {
        install(dark);
        FlatLaf.updateUI();
        PREFS.putBoolean(KEY, dark);
    }
}
