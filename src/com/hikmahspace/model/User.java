package com.hikmahspace.model;

/** A logged-in user. Role decides which tabs are shown. */
public class User {

    private final int userId;
    private String idNumber;
    private String fullName;
    private final String role;
    private String email;

    public User(int userId, String idNumber, String fullName, String role) {
        this.userId = userId;
        this.idNumber = idNumber;
        this.fullName = fullName;
        this.role = role;
    }

    public int getUserId() { return userId; }
    /** Matric no. (students) or staff no.; null for a student who has not entered it yet. */
    public String getIdNumber() { return idNumber; }
    public void setIdNumber(String idNumber) { this.idNumber = idNumber; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getRole() { return role; }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
