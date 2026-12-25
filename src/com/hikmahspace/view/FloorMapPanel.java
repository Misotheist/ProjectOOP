package com.hikmahspace.view;

import com.hikmahspace.model.Room;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Floor map screen: the level's plan with each room drawn as a translucent, clickable polygon,
 * a Room Inspector card on the right, and a polygon tracer for adding new rooms.
 */
public class FloorMapPanel extends JPanel {

    public static final String MODE_AVAILABILITY = "Availability";
    public static final String MODE_HEATMAP = "Utilization heatmap (last 14 days)";
    public static final Color FREE = new Color(30, 170, 60);
    public static final Color BOOKED = new Color(220, 20, 20);
    public static final Color MAINTENANCE = new Color(255, 215, 0);

    private static final int SLOT_FIRST_HOUR = Pickers.OPENS.getHour();
    private static final int SLOT_LAST_HOUR = Pickers.CLOSES.getHour();
    private static final String HINT = "<html><i>Hover over a room to inspect it.</i></html>";

    private final JComboBox<String> levelBox = new JComboBox<>(new String[] {"Level 2", "Level 3", "Level 4"});
    private final JComboBox<String> modeBox = new JComboBox<>(new String[] {MODE_AVAILABILITY, MODE_HEATMAP});
    private final List<LocalDate> days = new ArrayList<>();
    private final JComboBox<String> dayBox = new JComboBox<>();
    private final JComboBox<String> slotBox = new JComboBox<>();
    private final JButton bookButton = new JButton("Book selected room");
    private final JCheckBox tracerBox = new JCheckBox("Polygon tracer");
    private final JButton zoomInButton = new JButton("+");
    private final JButton zoomOutButton = new JButton("\u2212");
    private final JButton fitButton = new JButton("Fit");
    private final JLabel legendLabel = new JLabel();
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel inspector = new JLabel(HINT, SwingConstants.LEFT);
    private final MapCanvas canvas = new MapCanvas();

    public FloorMapPanel(boolean showHeatmapMode) {
        super(new BorderLayout(5, 5));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(levelBox);
        if (showHeatmapMode) {
            top.add(modeBox);
        }
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 14; i++) {
            LocalDate d = today.plusDays(i);
            if (!Pickers.isOpenDay(d)) {
                continue; // the library is closed at weekends
            }
            days.add(d);
            String label = d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH));
            dayBox.addItem(i == 0 ? "Today, " + label : i == 1 ? "Tomorrow, " + label : label);
        }
        int nowHour = LocalTime.now().getHour();
        for (int h = SLOT_FIRST_HOUR; h < SLOT_LAST_HOUR; h += 2) {
            slotBox.addItem(String.format("%02d:00 - %02d:00", h, h + 2));
            if (nowHour >= h && nowHour < h + 2) {
                slotBox.setSelectedIndex(slotBox.getItemCount() - 1); // default to the current slot
            }
        }
        top.add(dayBox);
        top.add(slotBox);
        top.add(legendLabel);
        setLegend(false);
        zoomInButton.setToolTipText("Zoom in (or scroll the mouse wheel over the map)");
        zoomOutButton.setToolTipText("Zoom out");
        fitButton.setToolTipText("Show the whole floor");
        zoomInButton.addActionListener(e -> canvas.zoomAt(1.5, canvas.getWidth() / 2.0, canvas.getHeight() / 2.0));
        zoomOutButton.addActionListener(e -> canvas.zoomAt(1 / 1.5, canvas.getWidth() / 2.0, canvas.getHeight() / 2.0));
        fitButton.addActionListener(e -> canvas.zoomAt(0, 0, 0));
        top.add(zoomOutButton);
        top.add(zoomInButton);
        top.add(fitButton);

        inspector.setVerticalAlignment(SwingConstants.TOP);
        inspector.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Room Inspector"), BorderFactory.createEmptyBorder(4, 6, 4, 6)));
        inspector.setPreferredSize(new Dimension(260, 400));

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(statusLabel, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        tracerBox.setToolTipText("Left-click corners, right-click to print and copy \"x1,y1;x2,y2;...\" for polygon_coords");
        buttons.add(tracerBox);
        buttons.add(bookButton);
        bottom.add(buttons, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(inspector, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);
        tracerBox.addActionListener(e -> {
            canvas.tracePoints.reset();
            canvas.repaint();
        });
    }

    /** The library's public floors are Levels 2-4. */
    public int getLevel() { return levelBox.getSelectedIndex() + 2; }
    public JComboBox<String> getLevelBox() { return levelBox; }
    public JComboBox<String> getModeBox() { return modeBox; }
    public boolean isHeatmapMode() { return MODE_HEATMAP.equals(modeBox.getSelectedItem()); }
    public JComboBox<String> getDayBox() { return dayBox; }
    public JComboBox<String> getSlotBox() { return slotBox; }
    public String getDateText() { return days.get(dayBox.getSelectedIndex()).toString(); }
    public String getStartText() { return ((String) slotBox.getSelectedItem()).substring(0, 5); }
    public String getEndText() { return ((String) slotBox.getSelectedItem()).substring(8); }
    public JButton getBookButton() { return bookButton; }
    public Room getSelectedRoom() { return canvas.selected; }

    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    public void setLegend(boolean heatmap) {
        legendLabel.setText(heatmap
                ? "<html><font color='#3c78dc'>■</font> 0-30%  <font color='#f0a000'>■</font> 30-75%  "
                    + "<font color='#c81414'>■</font> 75-100% utilized</html>"
                : "<html><font color='#1eaa3c'>■</font> Available  <font color='#dc1414'>■</font> Booked  "
                    + "<font color='#c8a000'>■</font> Equipment maintenance</html>");
    }

    /** Called with the clicked room and the click count (1 or 2). */
    public void setOnRoomClicked(BiConsumer<Room, Integer> action) {
        canvas.onClick = action;
    }

    /**
     * Shows a level. colors and inspectorHtml are keyed by room ID; inspectorHtml is the
     * HTML body shown in the Room Inspector for that room.
     */
    public void showLevel(int level, List<Room> rooms, Map<Integer, Color> colors, Map<Integer, String> inspectorHtml) {
        canvas.rooms = new ArrayList<>();
        canvas.polygons = new ArrayList<>();
        canvas.labels = new ArrayList<>();
        for (Room r : rooms) {
            Polygon p = r.toPolygon();
            if (p != null) {
                canvas.rooms.add(r);
                canvas.polygons.add(p);
                canvas.labels.add(labelSpot(p));
            }
        }
        if (canvas.level != level) {
            canvas.zoomAt(0, 0, 0); // a new floor starts fully in view
        }
        canvas.level = level;
        canvas.colors = colors;
        canvas.details = inspectorHtml;
        canvas.selected = null;
        canvas.hovered = null;
        inspector.setText(HINT);
        canvas.repaint();
    }

    /** Selects a room on the current level and makes it blink a few times. */
    public void flashRoom(int roomId) {
        canvas.rooms.stream().filter(r -> r.getRoomId() == roomId).findFirst().ifPresent(r -> {
            canvas.selected = r;
            showInInspector(r);
            int[] ticks = {0};
            Timer timer = new Timer(200, null);
            timer.addActionListener(e -> {
                canvas.flashing = ticks[0] % 2 == 0 ? r : null;
                canvas.repaint();
                if (++ticks[0] >= 10) {
                    canvas.flashing = null;
                    timer.stop();
                }
            });
            timer.start();
        });
    }

    /**
     * Where a room's number goes: the inside point farthest from the walls (x, y, clearance), so L-shaped rooms
     * like L-shaped areas get their number in open space instead of over a neighbour.
     */
    static double[] labelSpot(Polygon p) {
        Rectangle b = p.getBounds();
        double[] best = {b.getCenterX(), b.getCenterY(), 0};
        for (int i = 0; i <= 20; i++) {
            for (int j = 0; j <= 20; j++) {
                double x = b.x + b.width * i / 20.0;
                double y = b.y + b.height * j / 20.0;
                if (!p.contains(x, y)) {
                    continue;
                }
                double clear = Double.MAX_VALUE;
                for (int k = 0; k < p.npoints; k++) {
                    int n = (k + 1) % p.npoints;
                    clear = Math.min(clear, java.awt.geom.Line2D.ptSegDist(p.xpoints[k], p.ypoints[k], p.xpoints[n], p.ypoints[n], x, y));
                }
                // prefer the middle when clearances tie (rectangles)
                clear -= 0.01 * Math.hypot(x - b.getCenterX(), y - b.getCenterY());
                if (clear > best[2]) {
                    best = new double[] {x, y, clear};
                }
            }
        }
        return best;
    }

    private void showInInspector(Room r) {
        inspector.setText(r == null ? HINT : "<html>" + canvas.details.getOrDefault(r.getRoomId(), "") + "</html>");
    }

    /**
     * The map: the system-drawn library plan (FloorPlan) with the bookable rooms on top, zoomed to fit the panel.
     * Polygons are stored in the plan's 1280 x 905 coordinates; one transform maps them to the screen and its
     * inverse maps the mouse back.
     */
    private class MapCanvas extends JPanel {

        private int level;
        private List<Room> rooms = new ArrayList<>();
        private List<Polygon> polygons = new ArrayList<>();
        private List<double[]> labels = new ArrayList<>();
        private Map<Integer, Color> colors = Map.of();
        private Map<Integer, String> details = Map.of();
        private Room hovered;
        private Room selected;
        private Room flashing;
        private final Polygon tracePoints = new Polygon();
        private BiConsumer<Room, Integer> onClick = (r, n) -> { };
        private double zoom = 1;
        private double panX;
        private double panY;
        private Point2D dragFrom;

        /** Multiplies the zoom by factor, keeping the screen point (x, y) still; factor 0 resets to the whole floor. */
        void zoomAt(double factor, double x, double y) {
            double next = factor == 0 ? 1 : Math.max(1, Math.min(8, zoom * factor));
            panX = x - (x - panX) * next / zoom;
            panY = y - (y - panY) * next / zoom;
            zoom = next;
            clampPan();
            zoomOutButton.setEnabled(zoom > 1);
            fitButton.setEnabled(zoom > 1);
            zoomInButton.setEnabled(zoom < 8);
            repaint();
        }

        private void clampPan() {
            panX = Math.max(getWidth() * (1 - zoom), Math.min(0, panX));
            panY = Math.max(getHeight() * (1 - zoom), Math.min(0, panY));
        }

        MapCanvas() {
            setPreferredSize(new Dimension(1000, 700));
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    Room r = roomAt(e);
                    setCursor(Cursor.getPredefinedCursor(r != null || tracerBox.isSelected()
                            ? (tracerBox.isSelected() ? Cursor.CROSSHAIR_CURSOR : Cursor.HAND_CURSOR) : Cursor.DEFAULT_CURSOR));
                    if (r != hovered) {
                        hovered = r;
                        showInInspector(r != null ? r : selected);
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = null;
                    showInInspector(selected);
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (tracerBox.isSelected()) {
                        trace(e);
                        return;
                    }
                    selected = roomAt(e);
                    showInInspector(selected);
                    repaint();
                    if (selected != null) {
                        onClick.accept(selected, e.getClickCount());
                    }
                }
            };
            MouseAdapter navigate = new MouseAdapter() {
                @Override
                public void mouseWheelMoved(MouseWheelEvent e) {
                    zoomAt(Math.pow(1.2, -e.getPreciseWheelRotation()), e.getX(), e.getY());
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    dragFrom = zoom > 1 && !tracerBox.isSelected() ? e.getPoint() : null;
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (dragFrom != null) {
                        panX += e.getX() - dragFrom.getX();
                        panY += e.getY() - dragFrom.getY();
                        dragFrom = e.getPoint();
                        clampPan();
                        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                        repaint();
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addMouseListener(navigate);
            addMouseMotionListener(navigate);
            addMouseWheelListener(navigate);
            zoomAt(0, 0, 0);
        }

        /** Polygon tracer: left-click adds a corner, right-click prints and copies the polygon_coords string. */
        private void trace(MouseEvent e) {
            if (SwingUtilities.isRightMouseButton(e)) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < tracePoints.npoints; i++) {
                    sb.append(i == 0 ? "" : ";").append(tracePoints.xpoints[i]).append(',').append(tracePoints.ypoints[i]);
                }
                System.out.println("'" + sb + "'");
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sb.toString()), null);
                setStatus("Copied polygon_coords: " + sb);
                tracePoints.reset();
            } else {
                Point2D point = toMap(e);
                tracePoints.addPoint((int) Math.round(point.getX()), (int) Math.round(point.getY()));
                setStatus("Tracer: " + tracePoints.npoints + " point(s). Right-click to finish.");
            }
            repaint();
        }

        /** Room number in the middle of the room, in white like the printed plan. */
        private void drawRoomLabel(Graphics2D g2, Room r, double[] spot) {
            String code = r.getRoomCode();
            String number = code.substring(code.lastIndexOf('-') + 1).replaceFirst("^0+(?=.)", "");
            g2.setColor(Color.WHITE);
            g2.setFont(getFont().deriveFont(Font.BOLD, spot[2] < 7 ? 7.5f : spot[2] < 12 ? 10f : 13f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(number, (float) (spot[0] - fm.stringWidth(number) / 2.0), (float) (spot[1] + fm.getAscent() / 2.0 - 1));
        }

        /** The plan sheet scaled to fit the panel and centred, then zoomed and panned. */
        private AffineTransform mapToScreen() {
            double scale = Math.min(getWidth() / (double) FloorPlan.WIDTH, getHeight() / (double) FloorPlan.HEIGHT);
            AffineTransform t = AffineTransform.getTranslateInstance((getWidth() - FloorPlan.WIDTH * scale) / 2,
                    (getHeight() - FloorPlan.HEIGHT * scale) / 2);
            t.scale(scale, scale);
            AffineTransform view = new AffineTransform(zoom, 0, 0, zoom, panX, panY);
            view.concatenate(t);
            return view;
        }

        private Point2D toMap(MouseEvent e) {
            try {
                return mapToScreen().inverseTransform(e.getPoint(), null);
            } catch (NoninvertibleTransformException ex) {
                return e.getPoint(); // only when the panel has no size yet
            }
        }

        private Room roomAt(MouseEvent e) {
            Point2D point = toMap(e);
            for (int i = 0; i < polygons.size(); i++) {
                if (polygons.get(i).contains(point)) {
                    return rooms.get(i);
                }
            }
            return null;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (level == 0) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            boolean dark = Theme.isDark();
            g2.setColor(dark ? new Color(34, 36, 40) : Color.WHITE);
            g2.fillRect(0, 0, getWidth(), getHeight());
            AffineTransform screen = g2.getTransform();
            AffineTransform toScreen = mapToScreen();
            g2.transform(toScreen);
            FloorPlan.paintBase(g2, level, dark, getFont());

            // bookable rooms: block colour as on the plan, tinted with the live status (availability or heatmap)
            Composite normal = g2.getComposite();
            for (int i = 0; i < polygons.size(); i++) {
                Room r = rooms.get(i);
                Polygon p = polygons.get(i);
                g2.setColor(FloorPlan.blockColor(r.getZone(), dark));
                g2.fillPolygon(p);
                float alpha = r == flashing ? 0.95f : r == hovered ? 0.88f : 0.75f;
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                g2.setColor(colors.getOrDefault(r.getRoomId(), FREE));
                g2.fillPolygon(p);
                g2.setComposite(normal);
                boolean strong = r == hovered || r == selected || r == flashing;
                float width = (float) ((strong ? 3 : 1.5) / Math.sqrt(zoom)); // outlines stay thin when zoomed in
                g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setColor(r == selected || r == flashing ? new Color(0, 70, 255) : r == hovered ? Color.BLACK : Color.WHITE);
                g2.drawPolygon(p);
                drawRoomLabel(g2, r, labels.get(i));
            }
            FloorPlan.paintLegends(g2, level, dark, getFont());

            // the hovered room's full name, since rotated rooms are too narrow to print it inside
            Room named = hovered != null ? hovered : selected;
            if (named != null && rooms.contains(named)) {
                // drawn in screen pixels so it stays the same readable size at any zoom
                Rectangle b = toScreen.createTransformedShape(polygons.get(rooms.indexOf(named))).getBounds();
                g2.setTransform(screen);
                String text = named.getRoomCode() + "  " + named.getRoomName();
                g2.setFont(getFont().deriveFont(Font.BOLD, 13f));
                FontMetrics fm = g2.getFontMetrics();
                int w = fm.stringWidth(text) + 16;
                int x = Math.max(0, Math.min(b.x + b.width / 2 - w / 2, getWidth() - w));
                int y = Math.min(b.y + b.height + 6, getHeight() - 26);
                g2.setColor(dark ? new Color(20, 20, 24, 235) : new Color(40, 40, 45, 235));
                g2.fillRoundRect(x, y, w, 24, 12, 12);
                g2.setColor(Color.WHITE);
                g2.drawString(text, x + 8, y + 17);
                g2.transform(toScreen);
            }
            if (tracePoints.npoints > 0) {
                g2.setColor(Color.MAGENTA);
                g2.setStroke(new BasicStroke(2f));
                g2.drawPolyline(tracePoints.xpoints, tracePoints.ypoints, tracePoints.npoints);
                for (int i = 0; i < tracePoints.npoints; i++) {
                    g2.fillOval(tracePoints.xpoints[i] - 3, tracePoints.ypoints[i] - 3, 6, 6);
                }
            }
            g2.dispose();
        }
    }
}
