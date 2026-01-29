package com.SIMATS.myapplication;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.SIMATS.myapplication.utils.SessionManager;

/**
 * Admin Settings Activity - Profile info, change password, help, and logout
 */
public class admin_settings extends AppCompatActivity {

    private ImageView btnBack;
    private TextView tvName, tvRole;
    private LinearLayout btnChangePassword, btnHelpFaq, btnLogout;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_settings);

        sessionManager = new SessionManager(this);

        initViews();
        loadProfileInfo();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvName = findViewById(R.id.tvName);
        tvRole = findViewById(R.id.tvRole);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        btnHelpFaq = findViewById(R.id.btnHelpFaq);
        btnLogout = findViewById(R.id.btnLogout);
    }

    private void loadProfileInfo() {
        // Get user info from session
        String name = sessionManager.getUserName();
        String role = sessionManager.getUserRole();

        if (name != null && !name.isEmpty()) {
            tvName.setText(name);
        }
        
        if (role != null && !role.isEmpty()) {
            // Capitalize first letter
            String displayRole = role.substring(0, 1).toUpperCase() + role.substring(1);
            tvRole.setText(displayRole);
        }
    }

    private void setupListeners() {
        // Back button - navigate to Admin Dashboard
        btnBack.setOnClickListener(v -> {
            navigateToAdminDashboard();
        });

        // Change Password
        btnChangePassword.setOnClickListener(v -> {
            Intent intent = new Intent(this, ChangePasswordActivity.class);
            startActivity(intent);
        });

        // Help & FAQ
        btnHelpFaq.setOnClickListener(v -> {
            Intent intent = new Intent(this, HelpFaqActivity.class);
            startActivity(intent);
        });

        // Logout
        btnLogout.setOnClickListener(v -> {
            showLogoutConfirmation();
        });
    }

    private void showLogoutConfirmation() {
        new AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Yes", (dialog, which) -> {
                performLogout();
            })
            .setNegativeButton("No", null)
            .show();
    }

    private void performLogout() {
        // Clear session
        sessionManager.logout();

        // Navigate to Login page
        Intent intent = new Intent(this, LoginPage.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void navigateToAdminDashboard() {
        Intent intent = new Intent(this, AdminDashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        navigateToAdminDashboard();
    }
}