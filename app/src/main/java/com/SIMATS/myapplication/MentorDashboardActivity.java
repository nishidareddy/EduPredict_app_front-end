package com.SIMATS.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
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
 * Mentor Dashboard Activity - Shows mentee statistics and navigation to mentor features
 */
public class MentorDashboardActivity extends AppCompatActivity {

    private static final String TAG = "MentorDashboard";

    private TextView tvWelcome, tvTotalMentees, tvNewRequests, tvPendingCounselling, tvCompletedCounselling;
    private Button btnMyMentees, btnCounsellingPage;
    private ProgressBar progressBar;
    private ImageView iconMenu, iconSettings, iconBell;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mentor_dashboard);

        sessionManager = new SessionManager(this);

        initViews();
        setupListeners();
        loadDashboardData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload data when returning to dashboard
        loadDashboardData();
    }

    private void initViews() {
        tvWelcome = findViewById(R.id.tvWelcome);
        tvTotalMentees = findViewById(R.id.tvTotalMentees);
        tvNewRequests = findViewById(R.id.tvNewRequests);
        tvPendingCounselling = findViewById(R.id.tvPendingCounselling);
        tvCompletedCounselling = findViewById(R.id.tvCompletedCounselling);
        btnMyMentees = findViewById(R.id.btnMyMentees);
        btnCounsellingPage = findViewById(R.id.btnCounsellingPage);
        progressBar = findViewById(R.id.progressBar);
        iconMenu = findViewById(R.id.iconMenu);
        iconSettings = findViewById(R.id.iconSettings);
        iconBell = findViewById(R.id.iconBell);

        // Set welcome message
        tvWelcome.setText("Welcome, " + sessionManager.getName());
    }

    private void setupListeners() {
        // Menu - navigate to role selector
        iconMenu.setOnClickListener(v -> {
            Intent intent = new Intent(this, RoleSelectorActivity.class);
            startActivity(intent);
        });

        // Settings
        iconSettings.setOnClickListener(v -> {
            Intent intent = new Intent(this, FacultySettingsActivity.class);
            startActivity(intent);
        });

        // Notifications - open new counselling requests
        iconBell.setOnClickListener(v -> {
            Intent intent = new Intent(this, MentorCounsellingActivity.class);
            intent.putExtra("filter", "requested");
            startActivity(intent);
        });

        // My Mentees button
        btnMyMentees.setOnClickListener(v -> {
            Intent intent = new Intent(this, MentorMenteesActivity.class);
            startActivity(intent);
        });

        // Counselling Page button
        btnCounsellingPage.setOnClickListener(v -> {
            Intent intent = new Intent(this, MentorCounsellingActivity.class);
            startActivity(intent);
        });
    }

    private void loadDashboardData() {
        progressBar.setVisibility(View.VISIBLE);

        String url = ApiConfig.MENTOR_DASHBOARD + "?user_id=" + sessionManager.getUserId();

        StringRequest request = new StringRequest(Request.Method.GET, url,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");

                            // Update welcome message with name from server if available
                            String userName = data.optString("user_name", sessionManager.getName());
                            tvWelcome.setText("Welcome, " + userName);

                            // Update stat cards
                            tvTotalMentees.setText(String.valueOf(data.optInt("total_mentees", 0)));
                            tvNewRequests.setText(String.valueOf(data.optInt("new_requests", 0)));
                            tvPendingCounselling.setText(String.valueOf(data.optInt("pending_counselling", 0)));
                            tvCompletedCounselling.setText(String.valueOf(data.optInt("completed_counselling", 0)));

                        } else {
                            String message = json.optString("message", "Failed to load data");
                            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error parsing data", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + (error.getMessage() != null ? error.getMessage() : "Network error"));
                    Toast.makeText(this, "Failed to load dashboard data", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}
