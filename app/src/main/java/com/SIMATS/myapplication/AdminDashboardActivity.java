package com.SIMATS.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Admin Dashboard Activity
 */
public class AdminDashboardActivity extends AppCompatActivity {

    private static final String TAG = "AdminDashboard";

    private TextView tvWelcome;
    private TextView tvTotalAdmins;
    private TextView tvTotalFaculty;
    private TextView tvActiveAccounts;
    private TextView tvInactiveAccounts;
    private Button btnManageUsers;
    private ImageButton btnSettings;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        sessionManager = new SessionManager(this);

        // Initialize views
        tvWelcome = findViewById(R.id.tvWelcome);
        tvTotalAdmins = findViewById(R.id.tvTotalAdmins);
        tvTotalFaculty = findViewById(R.id.tvTotalFaculty);
        tvActiveAccounts = findViewById(R.id.tvActiveAccounts);
        tvInactiveAccounts = findViewById(R.id.tvInactiveAccounts);
        btnManageUsers = findViewById(R.id.btnManageUsers);
        Button btnManageRiskRules = findViewById(R.id.btnManageRiskRules);
        btnSettings = findViewById(R.id.btnSettings);

        // Set welcome message
        tvWelcome.setText("Welcome, " + sessionManager.getName());

        // Load dashboard data
        loadDashboardData();

        // Manage Users button
        btnManageUsers.setOnClickListener(v -> {
            Intent intent = new Intent(this, UserManagementActivity.class);
            startActivity(intent);
        });

        // Manage Risk Rules button
        btnManageRiskRules.setOnClickListener(v -> {
            Intent intent = new Intent(this, ManageRiskRulesActivity.class);
            startActivity(intent);
        });

        // Settings button - navigate to admin settings
        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(this, admin_settings.class);
            startActivity(intent);
        });
    }

    private void loadDashboardData() {
        StringRequest request = new StringRequest(Request.Method.GET, ApiConfig.ADMIN_DASHBOARD,
                response -> {
                    Log.d(TAG, "Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");
                            tvTotalAdmins.setText(String.valueOf(data.getInt("total_admins")));
                            tvTotalFaculty.setText(String.valueOf(data.getInt("total_faculty")));
                            tvActiveAccounts.setText(String.valueOf(data.getInt("active_accounts")));
                            tvInactiveAccounts.setText(String.valueOf(data.getInt("inactive_accounts")));
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                    }
                },
                error -> {
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to load dashboard", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void logout() {
        sessionManager.logout();
        Intent intent = new Intent(this, LoginPage.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
