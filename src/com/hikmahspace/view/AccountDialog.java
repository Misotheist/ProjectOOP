package com.hikmahspace.view;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;

/**
 * Account settings window: profile, ID (matric no. for students, entered once), and password.
 * Each field shows a hint underneath that turns red while the input is not valid; the controller decides what is valid.
 */
public class AccountDialog extends JDialog {

    private final JTextField nameField = new JTextField(24);
    private final JTextField matricField = new JTextField(24);
    private final JTextField matricRepeat = new JTextField(24);
    private final JPasswordField currentPassword = new JPasswordField(24);
    private final JPasswordField newPassword = new JPasswordField(24);
    private final JPasswordField repeatPassword = new JPasswordField(24);
    private final JButton saveButton = new JButton("Save changes");
    private final JButton cancelButton = new JButton("Cancel");
    private final JLabel statusLabel = new JLabel(" ");
    private final boolean matricEditable;

    /**
     * @param idLabel      "Matric no." or "Staff ID"
     * @param idValue      the current ID, or null when a student has not entered the matric no. yet
     */
    public AccountDialog(Window owner, String fullName, String email, String role, String idLabel, String idValue) {
        super(owner, "Account settings", ModalityType.APPLICATION_MODAL);
        matricEditable = idValue == null;
        nameField.setText(fullName);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(16, 20, 8, 20));

        // who you are
        JLabel title = new JLabel(fullName);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JLabel sub = muted(Labels.pretty(role) + "  ·  " + email);
        content.add(left(title));
        content.add(left(sub));

        // profile
        JPanel profile = section("Profile");
        row(profile, "Full name", nameField, hint("As it should appear on bookings and slips."));
        content.add(profile);

        // ID
        JPanel id = section(idLabel);
        if (matricEditable) {
            matricField.putClientProperty("JTextField.placeholderText", "e.g. B032310001");
            matricRepeat.putClientProperty("JTextField.placeholderText", "Type it again to make sure");
            JPanel warning = new JPanel(new BorderLayout(10, 0));
            warning.putClientProperty("FlatLaf.style", "background: mix($Component.warning.focusedBorderColor,$Panel.background,15%);"
                    + "border: 8,10,8,10,$Component.warning.focusedBorderColor,1,8");
            warning.add(new JLabel(UIManager.getIcon("OptionPane.warningIcon")), BorderLayout.WEST);
            warning.add(new JLabel("<html><b>You can enter your matric number only once.</b><br>"
                    + "It cannot be changed afterwards, so check it against your student card.<br>"
                    + "Format: one letter (B, D, M or P) followed by 9 digits.</html>"), BorderLayout.CENTER);
            id.add(warning, gbc(0, GridBagConstraints.REMAINDER, 0));
            id.putClientProperty("rows", 1);
            row(id, "Matric no.", matricField, hint("Leave empty if you want to add it later."));
            row(id, "Repeat matric no.", matricRepeat, hint(" "));
        } else {
            JLabel value = new JLabel(idValue);
            value.setFont(value.getFont().deriveFont(Font.BOLD, 15f));
            row(id, idLabel, value, muted(idLabel.equals("Staff ID")
                    ? "Assigned automatically. Use it (or your email) to sign in."
                    : "Saved and locked. If it is wrong, please ask the library admin."));
        }
        content.add(id);

        // password
        JPanel password = section("Change password");
        for (JPasswordField f : new JPasswordField[] {currentPassword, newPassword, repeatPassword}) {
            f.putClientProperty("JPasswordField.showRevealButton", true);
        }
        currentPassword.putClientProperty("JTextField.placeholderText", "Only needed to change your password");
        row(password, "Current password", currentPassword, hint("Leave all three empty to keep your password."));
        row(password, "New password", newPassword, hint(" "));
        row(password, "Repeat new password", repeatPassword, hint(" "));
        content.add(password);

        JPanel buttons = new JPanel(new BorderLayout());
        buttons.setBorder(BorderFactory.createEmptyBorder(8, 20, 14, 20));
        buttons.add(statusLabel, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.add(cancelButton);
        right.add(saveButton);
        buttons.add(right, BorderLayout.EAST);

        getContentPane().add(content, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(saveButton);
        cancelButton.addActionListener(e -> dispose());
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    // ---- inputs for the controller ----
    public String getFullName() { return nameField.getText(); }
    public boolean isMatricEditable() { return matricEditable; }
    public String getMatric() { return matricField.getText(); }
    public String getMatricRepeat() { return matricRepeat.getText(); }
    public String getCurrentPassword() { return new String(currentPassword.getPassword()); }
    public String getNewPassword() { return new String(newPassword.getPassword()); }
    public String getRepeatPassword() { return new String(repeatPassword.getPassword()); }
    public JButton getSaveButton() { return saveButton; }

    /**
     * Re-runs the check after every keystroke in any field. The check returns, per field, the hint text to show
     * (null = keep the normal hint); a non-null text turns that field red. Save is enabled when nothing is red.
     */
    public void onChange(Runnable check) {
        DocumentListener listener = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { check.run(); }
            @Override public void removeUpdate(DocumentEvent e) { check.run(); }
            @Override public void changedUpdate(DocumentEvent e) { check.run(); }
        };
        for (JTextComponent f : new JTextComponent[] {nameField, matricField, matricRepeat, currentPassword, newPassword, repeatPassword}) {
            f.getDocument().addDocumentListener(listener);
        }
        check.run();
    }

    public enum Field { NAME, MATRIC, MATRIC_REPEAT, CURRENT, NEW, REPEAT }

    /** Shows a problem under a field (red), or restores its normal hint when problem is null. */
    public void setProblem(Field field, String problem) {
        JComponent f = switch (field) {
            case NAME -> nameField;
            case MATRIC -> matricField;
            case MATRIC_REPEAT -> matricRepeat;
            case CURRENT -> currentPassword;
            case NEW -> newPassword;
            case REPEAT -> repeatPassword;
        };
        f.putClientProperty("JComponent.outline", problem == null ? null : "error");
        JLabel hint = (JLabel) f.getClientProperty("hint");
        if (hint != null) {
            if (hint.getClientProperty("normal") == null) {
                hint.putClientProperty("normal", hint.getText());
            }
            hint.setText(problem == null ? (String) hint.getClientProperty("normal") : problem);
            hint.putClientProperty("FlatLaf.style", problem == null
                    ? "foreground: $Label.disabledForeground" : "foreground: $Component.error.focusedBorderColor");
        }
    }

    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    // ---- layout helpers ----
    private static JPanel section(String title) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0),
                BorderFactory.createTitledBorder(title)));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private static void row(JPanel panel, String label, JComponent field, JLabel hint) {
        Object rows = panel.getClientProperty("rows");
        int y = rows == null ? 0 : (Integer) rows;
        panel.putClientProperty("rows", y + 2);
        panel.add(new JLabel(label), gbc(0, 1, y));
        GridBagConstraints c = gbc(1, 1, y);
        c.weightx = 1;
        panel.add(field, c);
        GridBagConstraints h = gbc(1, 1, y + 1);
        h.insets = new Insets(0, 6, 6, 6);
        panel.add(hint, h);
        field.putClientProperty("hint", hint);
    }

    private static GridBagConstraints gbc(int x, int width, int y) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = width;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(4, 6, 2, 6);
        return c;
    }

    private static JLabel hint(String text) {
        JLabel l = new JLabel(text);
        l.putClientProperty("FlatLaf.style", "foreground: $Label.disabledForeground; font: -1");
        return l;
    }

    private static JLabel muted(String text) {
        return hint(text);
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }
}
