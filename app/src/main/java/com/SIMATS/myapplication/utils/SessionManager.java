package com.SIMATS.myapplication.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * SessionManager - Manages user session data using SharedPreferences
 */
public class SessionManager {

    private static final String PREF_NAME = "EduPredictSession";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_USER_ID = "userId";
    private static final String KEY_REG_ID = "regId";
    private static final String KEY_NAME = "name";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_ROLE = "role";
    private static final String KEY_CURRENT_MODE = "currentMode"; // faculty or mentor
    private static final String KEY_STATUS = "status";
    private static final String KEY_FORCE_PASSWORD_CHANGE = "forcePasswordChange";
    private static final String KEY_AUTO_COUNSELLING = "autoCounselling";

    private SharedPreferences pref;
    private SharedPreferences.Editor editor;
    private Context context;

    public SessionManager(Context context) {
        this.context = context;
        pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = pref.edit();
    }

    /**
     * Create login session
     */
    public void createLoginSession(int userId, String regId, String name, String email, 
                                    String role, String status, boolean forcePasswordChange) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putInt(KEY_USER_ID, userId);
        editor.putString(KEY_REG_ID, regId);
        editor.putString(KEY_NAME, name);
        editor.putString(KEY_EMAIL, email);
        editor.putString(KEY_ROLE, role);
        editor.putString(KEY_STATUS, status);
        editor.putBoolean(KEY_FORCE_PASSWORD_CHANGE, forcePasswordChange);
        
        // Set default mode for faculty users
        if ("faculty".equals(role)) {
            editor.putString(KEY_CURRENT_MODE, "faculty");
        }
        
        editor.apply();
    }
    
    public void setAutoCounselling(boolean isEnabled) {
        editor.putBoolean(KEY_AUTO_COUNSELLING, isEnabled);
        editor.apply();
    }
    
    public boolean isAutoCounsellingEnabled() {
        return pref.getBoolean(KEY_AUTO_COUNSELLING, false);
    }

    /**
     * Check if user is logged in
     */
    public boolean isLoggedIn() {
        return pref.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    /**
     * Get user ID
     */
    public int getUserId() {
        return pref.getInt(KEY_USER_ID, -1);
    }

    /**
     * Get registration ID
     */
    public String getRegId() {
        return pref.getString(KEY_REG_ID, "");
    }

    /**
     * Get user name
     */
    public String getName() {
        return pref.getString(KEY_NAME, "");
    }

    /**
     * Get user name (alias for getName)
     */
    public String getUserName() {
        return getName();
    }

    /**
     * Get user role (alias for getRole)
     */
    public String getUserRole() {
        return getRole();
    }

    /**
     * Get email
     */
    public String getEmail() {
        return pref.getString(KEY_EMAIL, "");
    }

    /**
     * Get role (admin or faculty)
     */
    public String getRole() {
        return pref.getString(KEY_ROLE, "");
    }

    /**
     * Check if user is admin
     */
    public boolean isAdmin() {
        return "admin".equals(getRole());
    }

    /**
     * Check if user is faculty (can also be mentor)
     */
    public boolean isFaculty() {
        return "faculty".equals(getRole());
    }

    /**
     * Get current mode (for faculty users: faculty or mentor)
     */
    public String getCurrentMode() {
        return pref.getString(KEY_CURRENT_MODE, "faculty");
    }

    /**
     * Switch mode between faculty and mentor
     */
    public void switchMode(String mode) {
        editor.putString(KEY_CURRENT_MODE, mode);
        editor.apply();
    }

    /**
     * Check if password change is required
     */
    public boolean isForcePasswordChange() {
        return pref.getBoolean(KEY_FORCE_PASSWORD_CHANGE, false);
    }

    /**
     * Mark password as changed
     */
    public void setPasswordChanged() {
        editor.putBoolean(KEY_FORCE_PASSWORD_CHANGE, false);
        editor.apply();
    }

    /**
     * Logout user - clear all session data
     */
    public void logout() {
        editor.clear();
        editor.apply();
    }
}
