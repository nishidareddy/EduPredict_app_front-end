package com.SIMATS.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class ManageRiskRulesActivity extends AppCompatActivity {

    private static final String TAG = "ManageRiskRules";

    private ImageView btnBack;
    private ProgressBar progressBar;
    private Button btnConfirm;

    // Attendance fields
    private EditText etAttSafeMin, etAttLowMin, etAttLowMax, etAttMedMin, etAttMedMax;

    // Marks fields
    private EditText etMarksSafeMin, etMarksLowMin, etMarksLowMax, etMarksMedMin, etMarksMedMax;

    // Attempts fields
    private EditText etAttemptsSafe, etAttemptsLow, etAttemptsMed;

    // Weightages fields
    private EditText etWeightAllAtt, etWeightAllMarks, etWeightAllAttempts, etWeightAllFee;

    // Score boundaries
    private EditText etScoreSafeMax, etScoreHighMin;

    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_risk_rules);

        sessionManager = new SessionManager(this);

        initViews();
        setupListeners();
        loadCurrentRules();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        progressBar = findViewById(R.id.progressBar);
        btnConfirm = findViewById(R.id.btnConfirm);

        // Attendance
        etAttSafeMin = findViewById(R.id.etAttSafeMin);
        etAttLowMin = findViewById(R.id.etAttLowMin);
        etAttLowMax = findViewById(R.id.etAttLowMax);
        etAttMedMin = findViewById(R.id.etAttMedMin);
        etAttMedMax = findViewById(R.id.etAttMedMax);

        // Marks
        etMarksSafeMin = findViewById(R.id.etMarksSafeMin);
        etMarksLowMin = findViewById(R.id.etMarksLowMin);
        etMarksLowMax = findViewById(R.id.etMarksLowMax);
        etMarksMedMin = findViewById(R.id.etMarksMedMin);
        etMarksMedMax = findViewById(R.id.etMarksMedMax);

        // Attempts
        etAttemptsSafe = findViewById(R.id.etAttemptsSafe);
        etAttemptsLow = findViewById(R.id.etAttemptsLow);
        etAttemptsMed = findViewById(R.id.etAttemptsMed);

        // Weightages
        etWeightAllAtt = findViewById(R.id.etWeightAllAtt);
        etWeightAllMarks = findViewById(R.id.etWeightAllMarks);
        etWeightAllAttempts = findViewById(R.id.etWeightAllAttempts);
        etWeightAllFee = findViewById(R.id.etWeightAllFee);

        // Score boundaries
        etScoreSafeMax = findViewById(R.id.etScoreSafeMax);
        etScoreHighMin = findViewById(R.id.etScoreHighMin);
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        btnConfirm.setOnClickListener(v -> {
            if (validateInputs()) {
                showConfirmationDialog();
            }
        });
    }

    private void loadCurrentRules() {
        progressBar.setVisibility(View.VISIBLE);
        btnConfirm.setEnabled(false);

        StringRequest request = new StringRequest(Request.Method.GET, ApiConfig.RISK_RULES,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    btnConfirm.setEnabled(true);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");
                            populateFields(data);
                        } else {
                            Toast.makeText(this, "Failed to load rules", Toast.LENGTH_SHORT).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error parsing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnConfirm.setEnabled(true);
                    Toast.makeText(this, "Network error", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void populateFields(JSONObject data) throws JSONException {
        // Attendance
        etAttSafeMin.setText(data.getString("att_safe_min"));
        etAttLowMin.setText(data.getString("att_low_min"));
        etAttLowMax.setText(data.getString("att_low_max"));
        etAttMedMin.setText(data.getString("att_med_min"));
        etAttMedMax.setText(data.getString("att_med_max"));

        // Marks
        etMarksSafeMin.setText(data.getString("marks_safe_min"));
        etMarksLowMin.setText(data.getString("marks_low_min"));
        etMarksLowMax.setText(data.getString("marks_low_max"));
        etMarksMedMin.setText(data.getString("marks_med_min"));
        etMarksMedMax.setText(data.getString("marks_med_max"));

        // Attempts
        etAttemptsSafe.setText(data.getString("attempts_safe"));
        etAttemptsLow.setText(data.getString("attempts_low"));
        etAttemptsMed.setText(data.getString("attempts_med"));

        // Weightages
        etWeightAllAtt.setText(data.getString("weight_all_att"));
        etWeightAllMarks.setText(data.getString("weight_all_marks"));
        etWeightAllAttempts.setText(data.getString("weight_all_attempts"));
        etWeightAllFee.setText(data.getString("weight_all_fee"));

        // Score boundaries
        etScoreSafeMax.setText(data.getString("score_safe_max"));
        etScoreHighMin.setText(data.getString("score_high_min"));
    }

    private boolean validateInputs() {
        // Check all fields are filled
        if (etAttSafeMin.getText().toString().isEmpty() ||
            etWeightAllAtt.getText().toString().isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return false;
        }

        // Validate weightages sum to 100
        try {
            int totalWeight = Integer.parseInt(etWeightAllAtt.getText().toString()) +
                    Integer.parseInt(etWeightAllMarks.getText().toString()) +
                    Integer.parseInt(etWeightAllAttempts.getText().toString()) +
                    Integer.parseInt(etWeightAllFee.getText().toString());

            if (totalWeight != 100) {
                Toast.makeText(this, "All data weightages must sum to 100. Current: " + totalWeight, Toast.LENGTH_LONG).show();
                return false;
            }
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Invalid number format", Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }

    private void showConfirmationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Confirm Changes")
                .setMessage("Are you sure you want to update the risk analysis rules? This will affect all future risk calculations.")
                .setPositiveButton("Confirm", (dialog, which) -> saveRules())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveRules() {
        progressBar.setVisibility(View.VISIBLE);
        btnConfirm.setEnabled(false);

        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.RISK_RULES,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    btnConfirm.setEnabled(true);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "Risk rules updated successfully", Toast.LENGTH_SHORT).show();
                            finish();
                        } else {
                            String message = json.optString("message", "Failed to update rules");
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Toast.makeText(this, "Error parsing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnConfirm.setEnabled(true);
                    Toast.makeText(this, "Failed to save rules", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("user_id", String.valueOf(sessionManager.getUserId()));

                // Attendance
                params.put("att_safe_min", etAttSafeMin.getText().toString());
                params.put("att_low_min", etAttLowMin.getText().toString());
                params.put("att_low_max", etAttLowMax.getText().toString());
                params.put("att_med_min", etAttMedMin.getText().toString());
                params.put("att_med_max", etAttMedMax.getText().toString());

                // Marks
                params.put("marks_safe_min", etMarksSafeMin.getText().toString());
                params.put("marks_low_min", etMarksLowMin.getText().toString());
                params.put("marks_low_max", etMarksLowMax.getText().toString());
                params.put("marks_med_min", etMarksMedMin.getText().toString());
                params.put("marks_med_max", etMarksMedMax.getText().toString());

                // Attempts
                params.put("attempts_safe", etAttemptsSafe.getText().toString());
                params.put("attempts_low", etAttemptsLow.getText().toString());
                params.put("attempts_med", etAttemptsMed.getText().toString());

                // Fee scores
                params.put("fee_paid_score", "0.00");
                params.put("fee_unpaid_score", "2.00");

                // Weightages
                params.put("weight_all_att", etWeightAllAtt.getText().toString());
                params.put("weight_all_marks", etWeightAllMarks.getText().toString());
                params.put("weight_all_attempts", etWeightAllAttempts.getText().toString());
                params.put("weight_all_fee", etWeightAllFee.getText().toString());

                // Other weightage scenarios (use defaults for now)
                params.put("weight_am_att", "50");
                params.put("weight_am_marks", "50");
                params.put("weight_aa_att", "80");
                params.put("weight_aa_attempts", "20");
                params.put("weight_att_only", "100");
                params.put("weight_marks_only", "100");

                // Score boundaries
                params.put("score_safe_max", etScoreSafeMax.getText().toString());
                params.put("score_low_min", "1.00");
                params.put("score_low_max", "1.99");
                params.put("score_med_min", "2.00");
                params.put("score_med_max", "2.49");
                params.put("score_high_min", etScoreHighMin.getText().toString());

                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}
