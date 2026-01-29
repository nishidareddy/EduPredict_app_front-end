package com.SIMATS.myapplication.models;

/**
 * User Model - Represents a user in the system
 */
public class User {
    private int userId;
    private String regId;
    private String name;
    private String email;
    private String role;
    private String status;

    public User(int userId, String regId, String name, String email, String role, String status) {
        this.userId = userId;
        this.regId = regId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.status = status;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getRegId() {
        return regId;
    }

    public void setRegId(String regId) {
        this.regId = regId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isActive() {
        return "active".equals(status);
    }
}
