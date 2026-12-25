package com.hikmahspace.view;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import java.awt.Component;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;

/** Main window: one tab per screen. Tabs are added by LoginController based on role. */
public class MainView extends JFrame {

    private static final int MENU_KEY = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

    private final JTabbedPane tabs = new JTabbedPane();
    private final JMenuBar menuBar = new JMenuBar();
    private final JButton signOut = new JButton("Sign out");
    private final javax.swing.JLabel who = new javax.swing.JLabel();

    public MainView(String title, String userName) {
        super(title);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1320, 860);
        setLocationRelativeTo(null);
        setExtendedState(MAXIMIZED_BOTH); // the floor map is 1280 x 905 px
        setContentPane(tabs);

        // the menu item and the toolbar button are two views of the same setting
        JCheckBoxMenuItem darkItem = new JCheckBoxMenuItem("Dark mode", Theme.isDark());
        darkItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_D, MENU_KEY));
        JButton darkButton = new JButton(themeLabel()); // a plain button: its label says what a click does
        darkButton.setToolTipText("Switch between light and dark mode (Ctrl+D)");
        darkButton.setFocusable(false);
        Runnable sync = () -> {
            darkItem.setSelected(Theme.isDark());
            darkButton.setText(themeLabel());
        };
        darkItem.addActionListener(e -> { Theme.setDark(darkItem.isSelected()); sync.run(); });
        darkButton.addActionListener(e -> { Theme.setDark(!Theme.isDark()); sync.run(); });

        JMenu view = new JMenu("View");
        view.setMnemonic(KeyEvent.VK_V);
        view.add(darkItem);

        JMenu help = new JMenu("Help");
        help.setMnemonic(KeyEvent.VK_H);
        JMenuItem shortcuts = new JMenuItem("Keyboard shortcuts");
        shortcuts.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0));
        shortcuts.addActionListener(e -> showShortcuts());
        help.add(shortcuts);

        signOut.setToolTipText("Sign out and return to the login screen");
        signOut.setFocusable(false);
        menuBar.add(view);
        menuBar.add(help);
        menuBar.add(Box.createHorizontalGlue());
        setUserName(userName);
        menuBar.add(who);
        menuBar.add(darkButton);
        menuBar.add(Box.createHorizontalStrut(6));
        menuBar.add(signOut);
        menuBar.add(Box.createHorizontalStrut(6));
        setJMenuBar(menuBar);
    }

    /** Updates the "Signed in as" text, e.g. after the user changes their name. */
    public void setUserName(String userName) {
        who.setText("Signed in as " + userName + "   ");
    }

    private static String themeLabel() {
        return Theme.isDark() ? "Light mode" : "Dark mode";
    }

    public JButton getSignOutButton() {
        return signOut;
    }

    /** Adds a tab; the first nine can be opened with Alt+1 ... Alt+9. */
    public void addTab(String title, Component content) {
        tabs.addTab(title, content);
        int index = tabs.getTabCount() - 1;
        if (index < 9) {
            tabs.setMnemonicAt(index, KeyEvent.VK_1 + index);
            tabs.setToolTipTextAt(index, "Alt+" + (index + 1));
        }
    }

    public void selectTab(String title) {
        int index = tabs.indexOfTab(title);
        if (index >= 0) {
            tabs.setSelectedIndex(index);
        }
    }

    private void showShortcuts() {
        JOptionPane.showMessageDialog(this, "<html><table cellpadding=3>"
                + "<tr><td><b>Alt+1 ... Alt+6</b></td><td>Jump to a tab</td></tr>"
                + "<tr><td><b>Ctrl+F</b></td><td>Search the current list</td></tr>"
                + "<tr><td><b>Ctrl+N</b></td><td>New booking / add item</td></tr>"
                + "<tr><td><b>Double-click / Enter</b></td><td>Edit the selected row</td></tr>"
                + "<tr><td><b>Delete</b></td><td>Delete the selected row (you can restore it from the archive)</td></tr>"
                + "<tr><td><b>Ctrl+D</b></td><td>Dark / light mode</td></tr>"
                + "<tr><td><b>F1</b></td><td>This list</td></tr></table></html>",
                "Keyboard shortcuts", JOptionPane.PLAIN_MESSAGE);
    }
}
