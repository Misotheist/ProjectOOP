package com.hikmahspace.model;

import com.hikmahspace.util.DBConnection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HexFormat;

public class UserDAO {

    public static final int MIN_PASSWORD_LENGTH = 6;
    /** UTeM matric no.: programme letter (B degree, D diploma, M master, P PhD) followed by 9 digits, e.g. B032310001. */
    private static final java.util.regex.Pattern MATRIC = java.util.regex.Pattern.compile("^[BDMP][0-9]{9}$");
    /**
     * Practical email rule: name@domain.tld. The name uses letters, digits and . _ % + - with no dot at either end
     * and no ".."; each domain part is letters/digits/hyphens (not at its ends); the ending is 2+ letters.
     */
    private static final java.util.regex.Pattern EMAIL = java.util.regex.Pattern.compile(
            "^[A-Za-z0-9_%+-]+(\\.[A-Za-z0-9_%+-]+)*@([A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}$");

    /** True when the email has a valid format and fits the users.email column (100 characters). */
    public static boolean isValidEmail(String email) {
        String e = email.trim();
        return e.length() <= 100 && e.indexOf('@') <= 64 && EMAIL.matcher(e).matches();
    }

    /** Returns the user if the ID number (or email) and password match, otherwise null. */
    public User login(String idOrEmail, String password) throws SQLException {
        String sql = "SELECT user_id, id_number, full_name, role, email FROM users "
                + "WHERE (id_number = ? OR email = ?) AND password_hash = ? AND is_deleted = 0";
        try (PreparedStatement ps = DBConnection.prepare(sql)) {
            ps.setString(1, idOrEmail.trim());
            ps.setString(2, idOrEmail.trim().toLowerCase());
            ps.setString(3, sha256(password));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                User user = new User(rs.getInt("user_id"), rs.getString("id_number"),
                        rs.getString("full_name"), rs.getString("role"));
                user.setEmail(rs.getString("email"));
                return user;
            }
        }
    }

    /** Plain-language problem with a sign-up, or null when the email and password are acceptable. */
    public static String checkRegistration(String email, String password) {
        if (!isValidEmail(email)) {
            return "\"" + email.trim() + "\" is not a valid email address.\nUse the form name@domain, e.g. ali@student.utem.edu.my.";
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            return "The password needs at least " + MIN_PASSWORD_LENGTH + " characters.";
        }
        return null;
    }

    /** A starting full name from the email, e.g. "ali.ahmad@..." becomes "Ali Ahmad". The user can change it later. */
    public static String nameFromEmail(String email) {
        StringBuilder name = new StringBuilder();
        for (String part : email.trim().split("@")[0].split("[._\\-+0-9]+")) {
            if (!part.isEmpty()) {
                name.append(name.isEmpty() ? "" : " ").append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase());
            }
        }
        return name.isEmpty() ? "New User" : name.toString();
    }

    /** Next ID after the highest existing one with that prefix, keeping its width: B032310001 -> B032310002, STF1001 -> STF1002. */
    public static String nextId(String prefix, String highest, String first) {
        if (highest == null) {
            return first;
        }
        String digits = highest.substring(prefix.length());
        return prefix + String.format("%0" + digits.length() + "d", Long.parseLong(digits) + 1);
    }

    public boolean emailExists(String email) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare("SELECT 1 FROM users WHERE email = ?")) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Plain-language problem with a matric no., or null when it has the right format. */
    public static String checkMatric(String matric) {
        String m = matric.trim().toUpperCase();
        if (m.isEmpty()) {
            return "Please enter your matric number.";
        }
        if (!MATRIC.matcher(m).matches()) {
            return "\"" + matric.trim() + "\" is not a valid matric number.\n"
                    + "It is one letter (B, D, M or P) followed by 9 digits, e.g. B032310001.";
        }
        return null;
    }

    /**
     * Creates a STUDENT or LECTURER account. Lecturers get the next staff ID (STF1002, ...), which is returned.
     * Students get no ID here (null is returned): they enter their own matric no. once, in Account settings.
     */
    public String register(String email, String password, String role) throws SQLException {
        if (!role.equals("STUDENT") && !role.equals("LECTURER")) {
            throw new IllegalArgumentException("Only students and lecturers can sign up");
        }
        boolean student = role.equals("STUDENT");
        // only IDs made of STF plus digits count, so ADM001 or hand-made IDs never break the numbering
        String sql = "SELECT id_number FROM users WHERE id_number REGEXP '^STF[0-9]+$' "
                + "ORDER BY LENGTH(id_number) DESC, id_number DESC LIMIT 1";
        for (int attempt = 0; ; attempt++) {
            String id = null;
            if (!student) {
                String highest = null;
                try (PreparedStatement ps = DBConnection.prepare(sql); ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        highest = rs.getString(1);
                    }
                }
                id = nextId("STF", highest, "STF1001");
            }
            try (PreparedStatement ps = DBConnection.prepare(
                    "INSERT INTO users (id_number, full_name, email, password_hash, role) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, id); // NULL for students until they enter their matric no.
                ps.setString(2, nameFromEmail(email));
                ps.setString(3, email.trim().toLowerCase());
                ps.setString(4, sha256(password));
                ps.setString(5, role);
                ps.executeUpdate();
                return id;
            } catch (java.sql.SQLIntegrityConstraintViolationException e) {
                if (student || attempt >= 2 || emailExists(email)) {
                    throw e; // a duplicate email is a real error; a duplicate staff ID means someone signed up at the same moment
                }
            }
        }
    }

    public boolean idNumberTaken(String idNumber) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare("SELECT 1 FROM users WHERE id_number = ?")) {
            ps.setString(1, idNumber.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Saves a student's matric no. The WHERE clause only matches while it is still empty, so it can be set
     * exactly once, even if two windows try. Returns false if it was already set (or the user is not a student).
     */
    public boolean setMatricOnce(int userId, String matric) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare(
                "UPDATE users SET id_number = ? WHERE user_id = ? AND role = 'STUDENT' AND id_number IS NULL")) {
            ps.setString(1, matric.trim().toUpperCase());
            ps.setInt(2, userId);
            return ps.executeUpdate() == 1;
        }
    }

    public void updateFullName(int userId, String fullName) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare("UPDATE users SET full_name = ? WHERE user_id = ?")) {
            ps.setString(1, fullName.trim());
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    /** Changes the password if the current one is right; false when it is wrong. */
    public boolean changePassword(int userId, String currentPassword, String newPassword) throws SQLException {
        try (PreparedStatement ps = DBConnection.prepare(
                "UPDATE users SET password_hash = ? WHERE user_id = ? AND password_hash = ?")) {
            ps.setString(1, sha256(newPassword));
            ps.setInt(2, userId);
            ps.setString(3, sha256(currentPassword));
            return ps.executeUpdate() == 1;
        }
    }

    static String sha256(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every JVM ships SHA-256
        }
    }
}
