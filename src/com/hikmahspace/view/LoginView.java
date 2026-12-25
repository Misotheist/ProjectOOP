package com.hikmahspace.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.GridLayout;

public class LoginView extends JFrame {

    private final JTextField idField = new JTextField(15);
    private final JPasswordField passwordField = new JPasswordField(15);
    private final JButton loginButton = new JButton("Login");
    private final JButton registerButton = new JButton("New here? Create an account");

    public LoginView() {
        super("UTeM HikmahSpace - Login");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        idField.putClientProperty("JTextField.placeholderText", "ID number or email");
        passwordField.putClientProperty("JTextField.placeholderText", "Your password");
        passwordField.putClientProperty("JPasswordField.showRevealButton", true);
        form.add(new JLabel("Matric / Staff No. or email:"));
        form.add(idField);
        form.add(new JLabel("Password:"));
        form.add(passwordField);
        form.add(new JLabel());
        form.add(loginButton);
        form.add(new JLabel());
        registerButton.putClientProperty("JButton.buttonType", "borderless");
        registerButton.setToolTipText("Students and lecturers can sign up with their email");
        form.add(registerButton);
        JLabel header = new JLabel("<html><b style='font-size:14pt'>UTeM HikmahSpace</b><br>"
                + "Room booking \u00b7 Perpustakaan Laman Hikmah, UTeM</html>");
        header.setBorder(BorderFactory.createEmptyBorder(15, 15, 0, 15));
        JPanel content = new JPanel(new java.awt.BorderLayout());
        content.add(header, java.awt.BorderLayout.NORTH);
        content.add(form, java.awt.BorderLayout.CENTER);
        setContentPane(content);
        getRootPane().setDefaultButton(loginButton);
        pack();
        setLocationRelativeTo(null);
    }

    public String getIdNumber() { return idField.getText(); }
    public String getPassword() { return new String(passwordField.getPassword()); }
    public JButton getLoginButton() { return loginButton; }
    public JButton getRegisterButton() { return registerButton; }

    /** Puts a new account's ID in the login box so the user only has to type the password. */
    public void prefill(String idNumber) {
        idField.setText(idNumber);
        passwordField.setText("");
        passwordField.requestFocusInWindow();
    }

    public void showInfo(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    public void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Login failed", JOptionPane.ERROR_MESSAGE);
    }
}
