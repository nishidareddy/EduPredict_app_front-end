package com.SIMATS.myapplication;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Help & FAQ Activity - Displays app information and frequently asked questions
 */
public class HelpFaqActivity extends AppCompatActivity {

    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help_faq);

        sessionManager = new SessionManager(this);

        ImageView btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());
        
        // Show FAQs based on current role/mode
        LinearLayout adminFaq = findViewById(R.id.adminFaqContainer);
        LinearLayout facultyFaq = findViewById(R.id.facultyFaqContainer);
        LinearLayout mentorFaq = findViewById(R.id.mentorFaqContainer);
        
        String role = sessionManager.getUserRole();
        String mode = sessionManager.getCurrentMode();
        
        if ("admin".equals(role)) {
            adminFaq.setVisibility(View.VISIBLE);
            facultyFaq.setVisibility(View.GONE);
            mentorFaq.setVisibility(View.GONE);
        } else if ("mentor".equals(mode)) {
            adminFaq.setVisibility(View.GONE);
            facultyFaq.setVisibility(View.GONE);
            mentorFaq.setVisibility(View.VISIBLE);
        } else {
            adminFaq.setVisibility(View.GONE);
            facultyFaq.setVisibility(View.VISIBLE);
            mentorFaq.setVisibility(View.GONE);
            
            // Load dynamic risk rules for faculty
            loadRiskRules();
        }
    }

    private void loadRiskRules() {
        StringRequest request = new StringRequest(Request.Method.GET, ApiConfig.RISK_RULES,
                response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");
                            updateRiskRulesText(data);
                        }
                    } catch (JSONException e) {
                        // Silently fail - will show default values
                    }
                },
                error -> {
                    // Silently fail - will show default values
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void updateRiskRulesText(JSONObject rules) {
        try {
            // Find the risk calculation TextView
            TextView tvRiskCalc = findViewById(R.id.tvRiskCalculation);
            if (tvRiskCalc != null) {
                int attWeight = rules.getInt("weight_all_att");
                int marksWeight = rules.getInt("weight_all_marks");
                int attemptsWeight = rules.getInt("weight_all_attempts");
                int feeWeight = rules.getInt("weight_all_fee");
                
                double scoreSafeMax = rules.getDouble("score_safe_max");
                double scoreLowMin = rules.getDouble("score_low_min");
                double scoreLowMax = rules.getDouble("score_low_max");
                double scoreMedMin = rules.getDouble("score_med_min");
                double scoreMedMax = rules.getDouble("score_med_max");
                double scoreHighMin = rules.getDouble("score_high_min");
                
                String riskText = "A: Risk calculation is based on weighted scores:\n" +
                        "• Attendance: " + attWeight + "% weight (when all data available)\n" +
                        "• Marks: " + marksWeight + "% weight\n" +
                        "• Attempts: " + attemptsWeight + "% weight\n" +
                        "• Fee Status: " + feeWeight + "% weight\n\n" +
                        "Weights adjust automatically based on available data. Admins can customize these rules via 'Manage Risk Rules' in settings.\n\n" +
                        "Final categorization:\n" +
                        "• Safe: Score < " + scoreSafeMax + "\n" +
                        "• Low Risk: Score " + scoreLowMin + " - " + scoreLowMax + "\n" +
                        "• Medium Risk: Score " + scoreMedMin + " - " + scoreMedMax + "\n" +
                        "• High Risk: Score ≥ " + scoreHighMin;
                
                tvRiskCalc.setText(riskText);
            }
        } catch (JSONException e) {
            // Keep default text
        }
    }
}
