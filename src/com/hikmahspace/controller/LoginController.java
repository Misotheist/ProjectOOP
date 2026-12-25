package com.hikmahspace.controller;

import com.hikmahspace.model.User;
import com.hikmahspace.model.UserDAO;
import com.hikmahspace.view.LoginView;
import com.hikmahspace.view.MainView;

import java.sql.SQLException;

/** Checks the login, then opens the main window with tabs for the user's role. */
public class LoginController {

    private final LoginView view = new LoginView();
    private final UserDAO dao = new UserDAO();

    public LoginController() {
        view.getLoginButton().addActionListener(e -> login());
        view.getRegisterButton().addActionListener(e -> register());
    }

    public void start() {
        view.setVisible(true);
    }

    private void login() {
        User user;
        try {
            user = dao.login(view.getIdNumber(), view.getPassword());
        } catch (SQLException ex) {
            view.showError("Cannot reach the database. Is MySQL running in XAMPP?\n" + ex.getMessage());
            return;
        }
        if (user == null) {
            view.showError("Wrong ID number, email or password.");
            return;
        }
        view.dispose();
        openMainWindow(user);
    }

    /** Sign-up: role, email and password. The ID number is generated and shown to the user. */
    private void register() {
        javax.swing.JRadioButton student = new javax.swing.JRadioButton("Student", true);
        javax.swing.JRadioButton lecturer = new javax.swing.JRadioButton("Lecturer");
        javax.swing.ButtonGroup roles = new javax.swing.ButtonGroup();
        roles.add(student);
        roles.add(lecturer);
        javax.swing.JPanel rolePanel = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        rolePanel.add(student);
        rolePanel.add(javax.swing.Box.createHorizontalStrut(12));
        rolePanel.add(lecturer);
        javax.swing.JTextField email = new javax.swing.JTextField(24);
        email.putClientProperty("JTextField.placeholderText", "e.g. ali@student.utem.edu.my");
        javax.swing.JLabel emailHint = new javax.swing.JLabel(" ");
        emailHint.putClientProperty("FlatLaf.style", "font: -1; foreground: $Component.error.focusedBorderColor");
        // red outline and a short hint while the email is not valid yet
        email.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void check() {
                String text = email.getText();
                boolean bad = !text.isBlank() && !UserDAO.isValidEmail(text);
                email.putClientProperty("JComponent.outline", bad ? "error" : null);
                emailHint.setText(bad ? "Not a valid email yet, e.g. ali@student.utem.edu.my" : " ");
            }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { check(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { check(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { check(); }
        });
        javax.swing.JPasswordField password = new javax.swing.JPasswordField(24);
        password.putClientProperty("JTextField.placeholderText", "At least " + UserDAO.MIN_PASSWORD_LENGTH + " characters");
        password.putClientProperty("JPasswordField.showRevealButton", true);
        Object[] form = {"I am a:", rolePanel, "Email:", email, emailHint, "Password:", password,
            "<html><small>Lecturers get a staff ID automatically. Students add their matric number<br>"
                + "(once) in Account settings after signing in, where you can also set your full name.</small></html>"};
        while (true) { // keep what was typed until it is valid or the user cancels
            int answer = javax.swing.JOptionPane.showConfirmDialog(view, form, "Create an account",
                    javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE);
            if (answer != javax.swing.JOptionPane.OK_OPTION) {
                return;
            }
            String pw = new String(password.getPassword());
            String problem = UserDAO.checkRegistration(email.getText(), pw);
            try {
                if (problem == null && dao.emailExists(email.getText())) {
                    problem = "An account with this email already exists. Sign in with it, or use another email.";
                }
                if (problem != null) {
                    view.showError(problem);
                    continue;
                }
                String role = student.isSelected() ? "STUDENT" : "LECTURER";
                String id = dao.register(email.getText(), pw, role);
                if (id == null) {
                    view.showInfo("Account created", "Welcome to UTeM HikmahSpace!\n\nSign in with your email and password.\n"
                            + "Then open Account settings on your Home tab to add your matric number.\n"
                            + "You can enter it only once, so have your student card ready.");
                    view.prefill(email.getText().trim().toLowerCase());
                } else {
                    view.showInfo("Account created", "Welcome to UTeM HikmahSpace!\n\nYour staff ID is:  " + id
                            + "\n\nSign in with this ID (or your email) and your password.");
                    view.prefill(id);
                }
                return;
            } catch (SQLException ex) {
                view.showError("Could not create the account: " + ex.getMessage());
                return;
            }
        }
    }

    static void openMainWindow(User user) {
        MainView main = new MainView("UTeM HikmahSpace - " + user.getFullName() + " (" + user.getRole() + ")", user.getFullName());
        main.getSignOutButton().addActionListener(e -> {
            main.dispose();
            new LoginController().start();
        });
        BookingController bookings = new BookingController(user);
        main.addTab(user.isAdmin() ? "Dashboard" : "Home", new DashboardController(user,
                () -> main.selectTab("Smart Recommender"), () -> main.selectTab("Floor Map")).getView());
        main.addTab(user.isAdmin() ? "All Bookings" : "My Bookings", bookings.getView());
        main.addTab("Floor Map", new FloorMapController(bookings, user.isAdmin()).getView());
        main.addTab("Smart Recommender", new RecommenderController(bookings).getView());
        if (user.isAdmin()) {
            main.addTab("Rooms", new RoomController().getView());
            main.addTab("Equipment", new EquipmentController().getView());
        }
        main.setVisible(true);
    }
}
