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
 * Faculty Settings Activity - Profile info, change password, help, and logout
 */
public class FacultySettingsActivity extends AppCompatActivity {

    private ImageView btnBack;
    private TextView tvName, tvRole;
    private android.widget.Switch switchAutoCounselling;
    private LinearLayout btnChangePassword, btnSwitchRole, btnHelpFaq, btnLogout;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_faculty_settings);

        sessionManager = new SessionManager(this);

        initViews();
        loadProfileInfo();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvName = findViewById(R.id.tvName);
        tvRole = findViewById(R.id.tvRole);
        switchAutoCounselling = findViewById(R.id.switchAutoCounselling);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        btnSwitchRole = findViewById(R.id.btnSwitchRole);
        btnHelpFaq = findViewById(R.id.btnHelpFaq);
        btnLogout = findViewById(R.id.btnLogout);
    }

    private void loadProfileInfo() {
        String name = sessionManager.getUserName();
        String role = sessionManager.getUserRole();
        boolean isAutoCounselling = sessionManager.isAutoCounsellingEnabled();

        if (name != null && !name.isEmpty()) {
            tvName.setText(name);
        }
        
        if (role != null && !role.isEmpty()) {
            String displayRole = role.substring(0, 1).toUpperCase() + role.substring(1);
            tvRole.setText(displayRole);
        }

        if (switchAutoCounselling != null) {
            switchAutoCounselling.setChecked(isAutoCounselling);
        }
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        if (switchAutoCounselling != null) {
            switchAutoCounselling.setOnCheckedChangeListener((buttonView, isChecked) -> {
                sessionManager.setAutoCounselling(isChecked);
                updateSettings("auto_counselling", isChecked ? "true" : "false");
            });
        }

        btnChangePassword.setOnClickListener(v -> {
            Intent intent = new Intent(this, ChangePasswordActivity.class);
            startActivity(intent);
        });

        btnSwitchRole.setOnClickListener(v -> {
            Intent intent = new Intent(this, RoleSelectorActivity.class);
            startActivity(intent);
        });

        btnHelpFaq.setOnClickListener(v -> {
            Intent intent = new Intent(this, HelpFaqActivity.class);
            startActivity(intent);
        });

        btnLogout.setOnClickListener(v -> showLogoutConfirmation());
    }

    private void updateSettings(String key, String value) {
        String url = com.SIMATS.myapplication.network.ApiConfig.BASE_URL + "update_settings.php";
        
        com.android.volley.toolbox.StringRequest request = new com.android.volley.toolbox.StringRequest(
            com.android.volley.Request.Method.POST, url,
            response -> {
                // Success - settings updated
            },
            error -> {
                android.widget.Toast.makeText(this, "Failed to update settings", android.widget.Toast.LENGTH_SHORT).show();
                // Revert switch on error
                if (switchAutoCounselling != null && key.equals("auto_counselling")) {
                    switchAutoCounselling.setChecked(!Boolean.parseBoolean(value));
                    sessionManager.setAutoCounselling(!Boolean.parseBoolean(value));
                }
            }) {
            @Override
            protected java.util.Map<String, String> getParams() {
                java.util.Map<String, String> params = new java.util.HashMap<>();
                params.put("user_id", String.valueOf(sessionManager.getUserId()));
                params.put("key", key);
                params.put("value", value);
                return params;
            }
        };
        com.SIMATS.myapplication.network.VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void showLogoutConfirmation() {
        new AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Yes", (dialog, which) -> performLogout())
            .setNegativeButton("No", null)
            .show();
    }

    private void performLogout() {
        sessionManager.logout();
        Intent intent = new Intent(this, LoginPage.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
