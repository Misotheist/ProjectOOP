package com.hikmahspace.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Perpustakaan Laman Hikmah floor plan as vector data (floorplan.txt), drawn by the system: building outline,
 * zones and named areas, toilet/lift/prayer room/entrance symbols, stairs, the sheet header, a key and the room list
 * of every zone.
 * Bookable rooms are not part of it; FloorMapPanel draws them on top from rooms.polygon_coords.
 * Everything uses the 1280 x 905 sheet coordinates that the room polygons use.
 */
public final class FloorPlan {

    public static final int WIDTH = 1280;
    public static final int HEIGHT = 905;

    /** Zone colours (bookable rooms) and area colours (collections, reading, leisure, services, galleries, core). */
    public static final Map<String, Color> BLOCK_COLORS = Map.of(
            "A", new Color(10, 85, 186), "B", new Color(160, 29, 169), "C", new Color(193, 44, 9),
            "D", new Color(19, 73, 83), "COL", new Color(7, 160, 110), "READ", new Color(60, 160, 190),
            "LEI", new Color(235, 120, 60), "SVC", new Color(225, 100, 145), "GAL", new Color(139, 104, 17),
            "CORE", new Color(125, 125, 135));

    /** Key rows for the area colours: code, Malay / English. */
    private static final String[][] AREAS = {
        {"COL", "Koleksi / Collections"}, {"READ", "Bacaan / Reading & study"}, {"LEI", "Santai / Leisure"},
        {"SVC", "Perkhidmatan / Services"}, {"GAL", "Galeri / Galleries"}};

    private record Shaped(String block, Shape shape) { }
    private record Icon(String type, double x, double y) { }
    private record Name(String block, double x, double y, double width, String malay, String english) { }
    private record Item(String number, String malay, String english) { }
    private record Legend(String block, int x, int y, int width, int column2X, int split, List<Item> items) { }

    private static final class Level {
        Shape slab;
        final List<Shaped> shapes = new ArrayList<>();
        final List<Icon> icons = new ArrayList<>();
        final List<Point2D[]> stairs = new ArrayList<>();
        final List<Name> names = new ArrayList<>();
        final List<Legend> legends = new ArrayList<>();
    }

    private static final Map<Integer, Level> LEVELS = load();

    private FloorPlan() {
    }

    private static Map<Integer, Level> load() {
        Map<Integer, Level> levels = new HashMap<>();
        try (InputStream in = FloorPlan.class.getResourceAsStream("floorplan.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            Map<String, Legend> openLegends = new HashMap<>();
            for (String line; (line = reader.readLine()) != null; ) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] f = line.split("\\|", -1);
                Level level = levels.computeIfAbsent(Integer.parseInt(f[0]), k -> new Level());
                switch (f[1]) {
                    case "slab" -> level.slab = polygon(f[2]);
                    case "shape" -> level.shapes.add(new Shaped(f[2], polygon(f[3])));
                    case "icon" -> level.icons.add(new Icon(f[2], Double.parseDouble(f[3]), Double.parseDouble(f[4])));
                    case "stairs" -> level.stairs.add(points(f[2]));
                    case "name" -> level.names.add(new Name(f[2], Double.parseDouble(f[3]), Double.parseDouble(f[4]),
                            Double.parseDouble(f[5]), f[6], f.length > 7 ? f[7] : ""));
                    case "legend" -> {
                        Legend legend = new Legend(f[2], Integer.parseInt(f[3]), Integer.parseInt(f[4]),
                                Integer.parseInt(f[5]), Integer.parseInt(f[6]), Integer.parseInt(f[7]), new ArrayList<>());
                        level.legends.add(legend);
                        openLegends.put(f[0] + f[2], legend);
                    }
                    case "item" -> openLegends.get(f[0] + f[2]).items().add(new Item(f[3], f[4], f[5]));
                    default -> throw new IOException("Unknown floor plan line: " + line);
                }
            }
        } catch (IOException | NullPointerException e) {
            throw new UncheckedIOException(new IOException("Cannot read floorplan.txt", e));
        }
        return levels;
    }

    private static Point2D[] points(String coords) {
        String[] parts = coords.split(";");
        Point2D[] points = new Point2D[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String[] xy = parts[i].split(",");
            points[i] = new Point2D.Double(Double.parseDouble(xy[0].trim()), Double.parseDouble(xy[1].trim()));
        }
        return points;
    }

    private static Shape polygon(String coords) {
        Path2D.Double path = new Path2D.Double();
        for (Point2D p : points(coords)) {
            if (path.getCurrentPoint() == null) {
                path.moveTo(p.getX(), p.getY());
            } else {
                path.lineTo(p.getX(), p.getY());
            }
        }
        path.closePath();
        return path;
    }

    static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /** Block colour; in dark mode slightly deeper (not paler), so the white names on it stay readable without glare. */
    static Color blockColor(String block, boolean dark) {
        Color c = BLOCK_COLORS.getOrDefault(block, Color.GRAY);
        return dark ? mix(c, Color.BLACK, 0.12) : c;
    }

    /** Everything under the rooms: page, header, building, blocks, icons, stairs and block names. */
    static void paintBase(Graphics2D g, int levelNumber, boolean dark, Font font) {
        Level level = LEVELS.get(levelNumber);
        Color page = dark ? new Color(34, 36, 40) : Color.WHITE;
        Color ink = dark ? new Color(225, 225, 225) : new Color(30, 30, 30);
        Color soft = dark ? new Color(150, 150, 150) : new Color(90, 90, 90);
        g.setColor(page);
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // sheet header
        g.setColor(ink);
        g.setFont(font.deriveFont(Font.BOLD, 36f));
        g.drawString("PERPUSTAKAAN LAMAN HIKMAH", 46, 78);
        g.setColor(soft);
        g.setFont(font.deriveFont(Font.ITALIC, 22f));
        drawRight(g, "Universiti Teknikal Malaysia Melaka", 1236, 72);
        g.setColor(dark ? new Color(90, 90, 95) : new Color(60, 60, 60));
        g.fillRect(0, 97, WIDTH, 11);
        g.setColor(ink);
        g.setFont(font.deriveFont(20f));
        g.drawString("Bilik dan Ruang Perpustakaan untuk Tempahan Pengguna (Kampus Induk).", 46, 136);
        g.setFont(font.deriveFont(Font.ITALIC, 17f));
        g.drawString("Library Rooms and Spaces for Booking (Main Campus)", 46, 158);
        g.setFont(font.deriveFont(Font.BOLD | Font.ITALIC, 27f));
        drawRight(g, "ARAS " + levelNumber, 1236, 139);
        drawRight(g, "Level " + levelNumber, 1236, 166);
        if (level == null) {
            return;
        }

        // building; block cells with light partition lines between them; stairs; symbols
        g.setColor(dark ? new Color(66, 61, 56) : new Color(243, 231, 220));
        g.fill(level.slab);
        g.setStroke(new BasicStroke(0.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (Shaped s : level.shapes) {
            Color c = blockColor(s.block(), dark);
            g.setColor(c);
            g.fill(s.shape());
            g.setColor(mix(c, Color.WHITE, 0.7));
            g.draw(s.shape());
        }
        level.stairs.forEach(box -> drawStairs(g, box, dark));
        for (Icon icon : level.icons) {
            drawIcon(g, icon.type(), icon.x(), icon.y(), dark ? new Color(240, 240, 240) : Color.WHITE);
        }
        drawKey(g, level, dark, font, ink);

        // names on the areas that are not booked (collections, reading areas, services ...), Malay over English
        g.setColor(Color.WHITE);
        for (Name n : level.names) {
            Font malay = font.deriveFont(Font.BOLD, 10f);
            Font english = font.deriveFont(Font.ITALIC, 9f);
            List<String> lines = new ArrayList<>(lines(g, malay, n.malay(), n.width() - 10));
            int malayLines = lines.size();
            if (!n.english().isEmpty()) {
                lines.addAll(lines(g, english, n.english(), n.width() - 10));
            }
            double y = n.y() - (lines.size() * 11.5) / 2 + 9;
            for (int i = 0; i < lines.size(); i++) {
                g.setFont(i < malayLines ? malay : english);
                String text = lines.get(i);
                g.drawString(text, (float) (n.x() - g.getFontMetrics().stringWidth(text) / 2.0), (float) y);
                y += 11.5;
            }
        }
    }

    /** The numbered room list of each block, as on the printed plan. */
    static void paintLegends(Graphics2D g, int levelNumber, boolean dark, Font font) {
        Level level = LEVELS.get(levelNumber);
        if (level == null) {
            return;
        }
        for (Legend legend : level.legends) {
            Color plain = BLOCK_COLORS.getOrDefault(legend.block(), Color.GRAY);
            Color color = dark ? mix(plain, Color.WHITE, 0.5) : plain; // text needs more contrast than shapes
            String sup = legend.block().length() > 1 ? toSuperscript(legend.block().substring(1)) : "";
            String base = legend.block().substring(0, 1);
            g.setColor(color);
            g.setFont(font.deriveFont(Font.BOLD, 17f));
            String head = "ZON " + base + sup;
            g.drawString(head, legend.x(), legend.y());
            int headWidth = g.getFontMetrics().stringWidth(head);
            g.setFont(font.deriveFont(Font.BOLD | Font.ITALIC, 10f));
            String english = " / ZONE " + base + sup;
            int y = legend.y();
            if (legend.width() < 150) { // narrow columns put "/ ZONE" on its own line
                y += 14;
                g.drawString(english.trim(), legend.x(), y);
            } else {
                g.drawString(english, legend.x() + headWidth + 2, legend.y());
            }
            int x = legend.x();
            int top = y + 16;
            y = top;
            for (int i = 0; i < legend.items().size(); i++) {
                if (legend.split() > 0 && i == legend.split()) {
                    x = legend.column2X(); // second column starts level with the first
                    y = top;
                }
                Item item = legend.items().get(i);
                boolean sub = item.number().equals("i") && i > 0 && Character.isDigit(legend.items().get(i - 1).number().charAt(0));
                int indent = sub ? 19 : 0;
                int numberWidth = Math.max(19, g.getFontMetrics(font.deriveFont(10.5f)).stringWidth(item.number() + ".") + 5);
                g.setFont(font.deriveFont(10.5f));
                g.drawString(item.number() + ".", x + indent, y);
                int textX = x + indent + numberWidth;
                int width = legend.width() - indent - numberWidth;
                y = wrap(g, item.malay(), textX, y, width, 12);
                if (!item.english().isEmpty()) {
                    g.setFont(font.deriveFont(Font.ITALIC, 10.5f));
                    y = wrap(g, item.english(), textX, y, width, 12);
                }
                y += sub || (i + 1 < legend.items().size() && legend.items().get(i + 1).number().equals("i")) ? 1 : 12;
            }
        }
    }

    /** Splits text into lines no wider than width in the given font. */
    private static List<String> lines(Graphics2D g, Font font, String text, double width) {
        FontMetrics fm = g.getFontMetrics(font);
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(next) > width && !line.isEmpty()) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        out.add(line.toString());
        return out;
    }

    private static int wrap(Graphics2D g, String text, int x, int y, int width, int lineHeight) {
        FontMetrics fm = g.getFontMetrics();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(next) > width && !line.isEmpty()) {
                g.drawString(line.toString(), x, y);
                y += lineHeight;
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        g.drawString(line.toString(), x, y);
        return y + lineHeight;
    }

    private static String toSuperscript(String digits) {
        return digits.replace('1', '¹').replace('2', '²');
    }

    private static void drawRight(Graphics2D g, String text, int right, int y) {
        g.drawString(text, right - g.getFontMetrics().stringWidth(text), y);
    }

    /** A stair flight: outlined box with a tread line about every 2 px across its long side, */
    private static void drawStairs(Graphics2D g, Point2D[] box, boolean dark) {
        Path2D.Double outline = new Path2D.Double();
        outline.moveTo(box[0].getX(), box[0].getY());
        for (int i = 1; i < box.length; i++) {
            outline.lineTo(box[i].getX(), box[i].getY());
        }
        outline.closePath();
        Color line = dark ? new Color(200, 160, 215) : new Color(135, 70, 150);
        g.setColor(dark ? new Color(85, 72, 92) : new Color(246, 232, 248));
        g.fill(outline);
        // a = start corner, u = along the flight (long side), v = across it
        Point2D a = box[0];
        double ux = box[1].getX() - a.getX(), uy = box[1].getY() - a.getY();
        double vx = box[3].getX() - a.getX(), vy = box[3].getY() - a.getY();
        if (Math.hypot(ux, uy) < Math.hypot(vx, vy)) {
            double tx = ux, ty = uy;
            ux = vx; uy = vy; vx = tx; vy = ty;
        }
        double length = Math.hypot(ux, uy);
        int treads = Math.max(3, (int) Math.round(length / 2.2));
        g.setColor(line);
        g.setStroke(new BasicStroke(0.45f));
        for (int i = 1; i < treads; i++) {
            double t = i / (double) treads;
            g.draw(new java.awt.geom.Line2D.Double(a.getX() + ux * t, a.getY() + uy * t, a.getX() + ux * t + vx, a.getY() + uy * t + vy));
        }
        g.setStroke(new BasicStroke(0.6f));
        g.draw(outline);
    }

    /** White symbols as on the printed plan: toilet (person), lift (arrows over people), prayer room (dome and crescent). */
    static void drawIcon(Graphics2D g, String type, double x, double y, Color color) {
        g.setColor(color);
        switch (type) {
            case "TOILET" -> person(g, x, y, 1.0);
            case "LIFT" -> {
                for (int i = -1; i <= 1; i++) {
                    person(g, x + i * 4.2, y + 4, 0.75);
                }
                Path2D.Double up = new Path2D.Double();
                up.moveTo(x - 4.5, y - 3); up.lineTo(x - 2, y - 3); up.lineTo(x - 3.25, y - 5.5); up.closePath();
                Path2D.Double down = new Path2D.Double();
                down.moveTo(x + 2, y - 5.5); down.lineTo(x + 4.5, y - 5.5); down.lineTo(x + 3.25, y - 3); down.closePath();
                g.fill(up);
                g.fill(down);
            }
            case "ENTRANCE" -> {
                Path2D.Double arrow = new Path2D.Double();
                arrow.moveTo(x, y - 7); arrow.lineTo(x + 6, y); arrow.lineTo(x + 2.2, y); arrow.lineTo(x + 2.2, y + 7);
                arrow.lineTo(x - 2.2, y + 7); arrow.lineTo(x - 2.2, y); arrow.lineTo(x - 6, y); arrow.closePath();
                g.setColor(new Color(20, 140, 60));
                g.fill(arrow);
            }
            case "PRAYER" -> {
                java.awt.geom.Area dome = new java.awt.geom.Area(new Ellipse2D.Double(x - 4, y - 2, 8, 7));
                dome.intersect(new java.awt.geom.Area(new Rectangle2D.Double(x - 4, y - 2, 8, 3.5)));
                dome.add(new java.awt.geom.Area(new Rectangle2D.Double(x - 5, y + 1.5, 10, 1.6)));
                java.awt.geom.Area moon = new java.awt.geom.Area(new Ellipse2D.Double(x - 1.4, y - 6.4, 2.8, 2.8));
                moon.subtract(new java.awt.geom.Area(new Ellipse2D.Double(x - 0.6, y - 6.9, 2.6, 2.6)));
                dome.add(moon);
                g.fill(dome);
            }
            default -> { }
        }
    }

    /** A standing person about 10 px tall at scale 1, centred on (x, y). */
    private static void person(Graphics2D g, double x, double y, double s) {
        g.fill(new Ellipse2D.Double(x - 1.35 * s, y - 5 * s, 2.7 * s, 2.7 * s));
        g.fill(new RoundRectangle2D.Double(x - 1.9 * s, y - 2 * s, 3.8 * s, 4.4 * s, 1.4 * s, 1.4 * s));
        g.fill(new Rectangle2D.Double(x - 1.5 * s, y + 1.6 * s, 1.3 * s, 3.4 * s));
        g.fill(new Rectangle2D.Double(x + 0.2 * s, y + 1.6 * s, 1.3 * s, 3.4 * s));
    }

    /** Symbol key in the bottom-left corner of the sheet, listing only the symbols this level has. */
    private static void drawKey(Graphics2D g, Level level, boolean dark, Font font, Color ink) {
        List<String[]> rows = new ArrayList<>();
        java.util.Set<String> types = new java.util.HashSet<>();
        level.icons.forEach(i -> types.add(i.type()));
        if (types.contains("TOILET")) rows.add(new String[] {"TOILET", "Tandas / Toilet"});
        if (types.contains("LIFT")) rows.add(new String[] {"LIFT", "Lif / Lift"});
        if (!level.stairs.isEmpty()) rows.add(new String[] {"STAIRS", "Tangga / Stairs"});
        if (types.contains("PRAYER")) rows.add(new String[] {"PRAYER", "Surau / Prayer room"});
        if (types.contains("ENTRANCE")) rows.add(new String[] {"ENTRANCE", "Pintu masuk / Entrance"});
        int x = 46;
        int top = HEIGHT - 22 - Math.max(rows.size(), AREAS.length) * 22;
        int y = top;
        g.setColor(ink);
        g.setFont(font.deriveFont(Font.BOLD, 11f));
        g.drawString("PETUNJUK / KEY", x, y - 8);
        Color tile = dark ? new Color(90, 90, 98) : new Color(110, 110, 118);
        for (String[] row : rows) {
            if (row[0].equals("STAIRS")) {
                drawStairs(g, new Point2D[] {new Point2D.Double(x, y), new Point2D.Double(x + 18, y),
                        new Point2D.Double(x + 18, y + 16), new Point2D.Double(x, y + 16)}, dark);
            } else if (row[0].equals("ENTRANCE")) {
                drawIcon(g, row[0], x + 9, y + 8.5, Color.WHITE);
            } else {
                g.setColor(tile);
                g.fill(new RoundRectangle2D.Double(x, y, 18, 16, 4, 4));
                drawIcon(g, row[0], x + 9, y + 8.5, Color.WHITE);
            }
            g.setColor(ink);
            g.setFont(font.deriveFont(11f));
            g.drawString(row[1], x + 26, y + 12);
            y += 22;
        }
        // area colours, in a second column
        java.util.Set<String> kinds = new java.util.HashSet<>();
        level.shapes.forEach(s -> kinds.add(s.block()));
        int ax = x + 150;
        int ay = top;
        for (String[] area : AREAS) {
            if (!kinds.contains(area[0])) {
                continue;
            }
            g.setColor(blockColor(area[0], dark));
            g.fill(new RoundRectangle2D.Double(ax, ay, 18, 16, 4, 4));
            g.setColor(ink);
            g.drawString(area[1], ax + 26, ay + 12);
            ay += 22;
        }
    }
}
