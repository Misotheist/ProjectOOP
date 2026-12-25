package com.hikmahspace.controller;

import com.hikmahspace.model.User;
import com.hikmahspace.model.UserDAO;
import com.hikmahspace.view.AccountDialog;
import com.hikmahspace.view.AccountDialog.Field;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.sql.SQLException;

/**
 * Account settings for students and lecturers: full name, password, and for students the matric no.,
 * which can be entered only once. Problems are shown live under each field; Save works when there are none.
 */
public class AccountController {

    private final User user;
    private final UserDAO dao = new UserDAO();
    private final AccountDialog view;
    private final Runnable onSaved;

    public AccountController(User user, Component parent, Runnable onSaved) {
        this.user = user;
        this.onSaved = onSaved;
        boolean student = "STUDENT".equals(user.getRole());
        view = new AccountDialog(SwingUtilities.getWindowAncestor(parent), user.getFullName(), user.getEmail(), user.getRole(),
                student ? "Matric no." : "Staff ID", user.getIdNumber());
        view.onChange(this::check);
        view.getSaveButton().addActionListener(e -> save());
    }

    public void open() {
        view.setVisible(true);
    }

    private boolean changingPassword() {
        return !view.getCurrentPassword().isEmpty() || !view.getNewPassword().isEmpty() || !view.getRepeatPassword().isEmpty();
    }

    private String matric() {
        return view.isMatricEditable() ? view.getMatric().trim().toUpperCase() : "";
    }

    /** Live check after each keystroke; returns true when everything can be saved. */
    private boolean check() {
        String name = view.getFullName().trim();
        String nameProblem = name.isEmpty() ? "Please enter your full name."
                : name.length() > 100 ? "That is too long (100 characters at most)." : null;
        view.setProblem(Field.NAME, nameProblem);

        String matricProblem = null;
        String repeatProblem = null;
        if (!matric().isEmpty() || !view.getMatricRepeat().isBlank()) {
            matricProblem = matric().isEmpty() ? "Please enter your matric number."
                    : UserDAO.checkMatric(matric()) != null ? "One letter (B, D, M or P) + 9 digits, e.g. B032310001." : null;
            repeatProblem = matricProblem == null && !matric().equals(view.getMatricRepeat().trim().toUpperCase())
                    ? "The two matric numbers are not the same." : null;
        }
        if (view.isMatricEditable()) {
            view.setProblem(Field.MATRIC, matricProblem);
            view.setProblem(Field.MATRIC_REPEAT, repeatProblem);
        }

        String currentProblem = null;
        String newProblem = null;
        String repeatPwProblem = null;
        if (changingPassword()) {
            currentProblem = view.getCurrentPassword().isEmpty() ? "Enter your current password first." : null;
            newProblem = view.getNewPassword().length() < UserDAO.MIN_PASSWORD_LENGTH
                    ? "At least " + UserDAO.MIN_PASSWORD_LENGTH + " characters." : null;
            repeatPwProblem = !view.getNewPassword().equals(view.getRepeatPassword()) ? "The two new passwords are not the same." : null;
        }
        view.setProblem(Field.CURRENT, currentProblem);
        view.setProblem(Field.NEW, newProblem);
        view.setProblem(Field.REPEAT, repeatPwProblem);

        boolean changed = !name.equals(user.getFullName()) || !matric().isEmpty() || changingPassword();
        boolean ok = nameProblem == null && matricProblem == null && repeatProblem == null
                && currentProblem == null && newProblem == null && repeatPwProblem == null;
        view.getSaveButton().setEnabled(changed && ok);
        view.setStatus(!changed ? "No changes yet." : ok ? " " : "Fix the red fields to save.");
        return changed && ok;
    }

    private void save() {
        if (!check()) {
            return;
        }
        String matric = matric();
        try {
            if (!matric.isEmpty()) {
                if (dao.idNumberTaken(matric)) {
                    view.setProblem(Field.MATRIC, "This matric number is already used by another account.");
                    return;
                }
                int answer = JOptionPane.showConfirmDialog(view,
                        "<html>Save <b style='font-size:120%'>" + matric + "</b> as your matric number?<br><br>"
                                + "You can only do this once. It <b>cannot be changed</b> afterwards.</html>",
                        "Confirm your matric number", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (answer != JOptionPane.YES_OPTION) {
                    return; // back to the form, nothing saved
                }
            }
            if (changingPassword() && !dao.changePassword(user.getUserId(), view.getCurrentPassword(), view.getNewPassword())) {
                view.setProblem(Field.CURRENT, "This is not your current password.");
                return;
            }
            if (!matric.isEmpty()) {
                if (!dao.setMatricOnce(user.getUserId(), matric)) {
                    error("Your matric number was already saved earlier, so it was not changed.");
                    return;
                }
                user.setIdNumber(matric);
            }
            String name = view.getFullName().trim();
            if (!name.equals(user.getFullName())) {
                dao.updateFullName(user.getUserId(), name);
                user.setFullName(name);
            }
        } catch (java.sql.SQLIntegrityConstraintViolationException ex) {
            view.setProblem(Field.MATRIC, "This matric number is already used by another account.");
            return;
        } catch (SQLException ex) {
            error("Could not save: " + ex.getMessage());
            return;
        }
        view.dispose();
        onSaved.run();
        JOptionPane.showMessageDialog(view.getOwner(), "Your changes are saved.", "Account settings", JOptionPane.INFORMATION_MESSAGE);
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(view, message, "Account settings", JOptionPane.ERROR_MESSAGE);
    }
}
