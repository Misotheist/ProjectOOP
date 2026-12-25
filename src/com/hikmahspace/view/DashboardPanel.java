package com.hikmahspace.view;

import com.formdev.flatlaf.ui.FlatLineBorder;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.data.category.DefaultCategoryDataset;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * Home / Dashboard tab. Admins get KPI tiles, two charts, busiest rooms and a needs-attention list.
 * Students and lecturers get their own tiles, how busy today is, and their upcoming bookings.
 */
public class DashboardPanel extends JPanel {

    public static final Color GOOD = new Color(30, 150, 60);
    public static final Color WARN = new Color(220, 140, 0);
    public static final Color BAD = new Color(210, 40, 40);
    private static final Color BAR = new Color(66, 133, 244);

    private final JLabel greeting = new JLabel();
    private final JLabel subtitle = new JLabel();
    private final List<StatCard> cards = new ArrayList<>();
    private final DefaultCategoryDataset timesDataset = new DefaultCategoryDataset();
    private final DefaultCategoryDataset blocksDataset = new DefaultCategoryDataset();
    private final List<JFreeChart> charts = new ArrayList<>();
    private final JLabel leftList = listLabel();
    private final JLabel rightList = listLabel();
    private final List<JPanel> listCards = new ArrayList<>();
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton reportButton = new JButton("Export monthly report (PDF)");
    private final JButton findRoomButton = new JButton("Find a room");
    private final JButton floorMapButton = new JButton("Open floor map");
    private final JButton accountButton = new JButton("Account settings");
    private final JLabel notice = new JLabel();

    public DashboardPanel(boolean admin) {
        super(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        // Header: greeting on the left, actions on the right
        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);
        greeting.setFont(greeting.getFont().deriveFont(Font.BOLD, 22f));
        titles.add(greeting);
        titles.add(subtitle);
        notice.setVisible(false);
        notice.setIcon(javax.swing.UIManager.getIcon("OptionPane.warningIcon"));
        notice.putClientProperty("FlatLaf.style", "foreground: $Component.warning.focusedBorderColor; font: bold");
        titles.add(Box.createVerticalStrut(6));
        titles.add(notice);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        if (admin) {
            reportButton.setToolTipText("Utilization, busiest rooms and equipment issues for this month");
            actions.add(reportButton);
        } else {
            findRoomButton.setToolTipText("Let the Smart Recommender pick the best free room");
            actions.add(findRoomButton);
            actions.add(floorMapButton);
            accountButton.setToolTipText("Change your full name or password");
            actions.add(accountButton);
        }
        actions.add(refreshButton);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(titles, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        String[] tiles = admin
                ? new String[] {"Bookings today", "Rooms free right now", "Average utilization (14 days)",
                    "Equipment needing attention", "Congestion right now"}
                : new String[] {"Your next booking", "Upcoming bookings", "Rooms free right now"};
        JPanel tileRow = new JPanel(new GridLayout(1, tiles.length, 12, 0));
        tileRow.setOpaque(false);
        for (String t : tiles) {
            StatCard card = new StatCard(t);
            cards.add(card);
            tileRow.add(card);
        }

        JPanel body = new JPanel(new GridLayout(admin ? 2 : 1, 2, 12, 12));
        body.setOpaque(false);
        if (admin) {
            body.add(chartCard(barChart(timesDataset, "Average rooms booked", false), "When are the rooms busiest? (last 14 days)"));
            body.add(chartCard(barChart(blocksDataset, "Utilization %", true), "Utilization by zone (last 14 days)"));
            body.add(listCard("Busiest rooms (last 14 days)", leftList));
            body.add(listCard("Needs attention", rightList));
        } else {
            body.add(chartCard(barChart(timesDataset, "Rooms booked", false), "How busy is the library today?"));
            body.add(listCard("Your upcoming bookings", leftList));
        }

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);
        top.add(header, BorderLayout.NORTH);
        top.add(tileRow, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        styleAll();
    }

    public void setGreeting(String hello, String sub) {
        greeting.setText(hello);
        subtitle.setText(sub);
    }

    /** A reminder under the greeting, or null to hide it. */
    public void setNotice(String text) {
        notice.setText(text);
        notice.setVisible(text != null);
    }

    public StatCard card(int index) { return cards.get(index); }
    public DefaultCategoryDataset getTimesDataset() { return timesDataset; }
    public DefaultCategoryDataset getBlocksDataset() { return blocksDataset; }
    public JButton getRefreshButton() { return refreshButton; }
    public JButton getReportButton() { return reportButton; }
    public JButton getFindRoomButton() { return findRoomButton; }
    public JButton getFloorMapButton() { return floorMapButton; }
    public JButton getAccountButton() { return accountButton; }

    /** Left list card body (HTML without the html tag). */
    public void setLeftList(String html) {
        leftList.setText("<html>" + html + "</html>");
    }

    public void setRightList(String html) {
        rightList.setText("<html>" + html + "</html>");
    }

    private static JLabel listLabel() {
        JLabel label = new JLabel();
        label.setVerticalAlignment(SwingConstants.TOP);
        return label;
    }

    private JFreeChart barChart(DefaultCategoryDataset data, String valueAxis, boolean horizontal) {
        JFreeChart chart = ChartFactory.createBarChart(null, null, valueAxis, data,
                horizontal ? PlotOrientation.HORIZONTAL : PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        BarRenderer renderer = (BarRenderer) plot.getRenderer();
        renderer.setBarPainter(new StandardBarPainter()); // flat bars, no gradient or shine
        renderer.setShadowVisible(false);
        renderer.setMaximumBarWidth(0.12);
        renderer.setSeriesPaint(0, BAR);
        plot.setOutlineVisible(false);
        plot.setRangeGridlinesVisible(true);
        plot.getDomainAxis().setMaximumCategoryLabelLines(2); // 7 slots (8 a.m.-10 p.m.): long labels wrap instead of "10 AM-..."
        ((NumberAxis) plot.getRangeAxis()).setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        if (horizontal) {
            plot.getRangeAxis().setRange(0, 100);
        }
        charts.add(chart);
        return chart;
    }

    private JPanel chartCard(JFreeChart chart, String title) {
        ChartPanel panel = new ChartPanel(chart);
        panel.setPopupMenu(null);
        panel.setMouseZoomable(false);
        panel.setOpaque(false);
        JPanel card = titledCard(title);
        card.add(panel, BorderLayout.CENTER);
        return card;
    }

    private JPanel listCard(String title, JLabel content) {
        JPanel card = titledCard(title);
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel titledCard(String title) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 14f));
        card.add(heading, BorderLayout.NORTH);
        listCards.add(card);
        return card;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (charts != null) {
            styleAll(); // keep charts and cards readable after a light/dark switch
        }
    }

    private void styleAll() {
        Color bg = UIManager.getColor("Panel.background");
        Color fg = UIManager.getColor("Label.foreground");
        Color grid = UIManager.getColor("Component.borderColor");
        subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
        for (JPanel card : listCards) {
            card.setBorder(BorderFactory.createCompoundBorder(
                    new FlatLineBorder(new Insets(0, 0, 0, 0), grid, 1, 14),
                    BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        }
        for (JFreeChart chart : charts) {
            chart.setBackgroundPaint(bg);
            CategoryPlot plot = chart.getCategoryPlot();
            plot.setBackgroundPaint(bg);
            plot.setRangeGridlinePaint(grid);
            plot.getDomainAxis().setTickLabelPaint(fg);
            plot.getRangeAxis().setTickLabelPaint(fg);
            plot.getRangeAxis().setLabelPaint(fg);
            plot.getDomainAxis().setAxisLinePaint(grid);
            plot.getRangeAxis().setAxisLinePaint(grid);
        }
        if (leftList != null) {
            leftList.setForeground(fg);
            rightList.setForeground(fg);
        }
    }
}
