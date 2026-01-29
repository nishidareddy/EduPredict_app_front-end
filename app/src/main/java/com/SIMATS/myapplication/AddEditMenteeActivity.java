package com.SIMATS.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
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

import java.util.HashMap;
import java.util.Map;

/**
 * Add/Edit Mentee Activity - Add new mentee or edit existing mentee details
 */
public class AddEditMenteeActivity extends AppCompatActivity {

    private static final String TAG = "AddEditMentee";

    private ImageView iconBack;
    private TextView tvTitle;
    private EditText etRegId, etName, etDepartment, etPhone, etEmail, etParentPhone, etParentEmail;
    private Spinner spinnerYear;
    private Button btnSave;
    private ProgressBar progressBar;
    private SessionManager sessionManager;

    private boolean isEditMode = false;
    private int studentId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_edit_mentee);

        sessionManager = new SessionManager(this);

        // Check if editing existing mentee
        isEditMode = getIntent().getBooleanExtra("is_edit", false);
        studentId = getIntent().getIntExtra("student_id", 0);

        initViews();
        setupListeners();

        if (isEditMode) {
            populateExistingData();
        }
    }

    private void initViews() {
        iconBack = findViewById(R.id.iconBack);
        tvTitle = findViewById(R.id.tvTitle);
        etRegId = findViewById(R.id.etRegId);
        etName = findViewById(R.id.etName);
        etDepartment = findViewById(R.id.etDepartment);
        spinnerYear = findViewById(R.id.spinnerYear);
        etPhone = findViewById(R.id.etPhone);
        etEmail = findViewById(R.id.etEmail);
        etParentPhone = findViewById(R.id.etParentPhone);
        etParentEmail = findViewById(R.id.etParentEmail);
        btnSave = findViewById(R.id.btnSave);
        progressBar = findViewById(R.id.progressBar);

        // Setup year spinner
        String[] years = {"Select", "1st Year", "2nd Year", "3rd Year", "4th Year", "5th Year"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
                android.R.layout.simple_spinner_item, years);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerYear.setAdapter(adapter);

        // Set title and button text based on mode
        if (isEditMode) {
            tvTitle.setText("Edit Mentee Details");
            btnSave.setText("UPDATE");
            etRegId.setEnabled(false); // Can't change reg ID in edit mode
            etRegId.setAlpha(0.6f);
        } else {
            tvTitle.setText("Add Mentee");
            btnSave.setText("SAVE");
        }
    }

    private void populateExistingData() {
        // Get data from intent
        etRegId.setText(getIntent().getStringExtra("reg_no"));
        etName.setText(getIntent().getStringExtra("name"));
        etDepartment.setText(getIntent().getStringExtra("department"));
        etPhone.setText(getIntent().getStringExtra("phone"));
        etEmail.setText(getIntent().getStringExtra("email"));
        etParentPhone.setText(getIntent().getStringExtra("parent_phone"));
        etParentEmail.setText(getIntent().getStringExtra("parent_email"));

        // Set year spinner
        int year = getIntent().getIntExtra("year", 0);
        if (year > 0 && year <= 5) {
            spinnerYear.setSelection(year);
        }
    }

    private void setupListeners() {
        iconBack.setOnClickListener(v -> finish());

        btnSave.setOnClickListener(v -> saveMentee());
    }

    private void saveMentee() {
        String regId = etRegId.getText().toString().trim();
        String name = etName.getText().toString().trim();
        String department = etDepartment.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String parentPhone = etParentPhone.getText().toString().trim();
        String parentEmail = etParentEmail.getText().toString().trim();

        // Get year from spinner
        int yearPos = spinnerYear.getSelectedItemPosition();
        int year = yearPos > 0 ? yearPos : 0;

        // Validation
        if (regId.isEmpty()) {
            etRegId.setError("Registration ID is required");
            etRegId.requestFocus();
            return;
        }
        if (name.isEmpty()) {
            etName.setError("Name is required");
            etName.requestFocus();
            return;
        }
        if (!name.matches("^[a-zA-Z\\s]+$")) {
            etName.setError("Name should only contain alphabetic characters");
            etName.requestFocus();
            return;
        }

        if (department.isEmpty()) {
            etDepartment.setError("Department is required");
            etDepartment.requestFocus();
            return;
        }
        if (year == 0) {
            Toast.makeText(this, "Please select a year", Toast.LENGTH_SHORT).show();
            return;
        }

        // Phone validation
        if (phone.isEmpty()) {
            etPhone.setError("Phone number is required");
            etPhone.requestFocus();
            return;
        }
        if (!phone.matches("^[0-9]{10}$")) {
            etPhone.setError("Phone number must be exactly 10 digits");
            etPhone.requestFocus();
            return;
        }

        // Email validation
        if (email.isEmpty()) {
            etEmail.setError("Email is required");
            etEmail.requestFocus();
            return;
        }
        if (!email.toLowerCase().endsWith("@gmail.com")) {
            etEmail.setError("Email must end with @gmail.com");
            etEmail.requestFocus();
            return;
        }

        // Parent Phone validation
        if (parentPhone.isEmpty()) {
            etParentPhone.setError("Parent phone number is required");
            etParentPhone.requestFocus();
            return;
        }
        if (!parentPhone.matches("^[0-9]{10}$")) {
            etParentPhone.setError("Parent phone number must be exactly 10 digits");
            etParentPhone.requestFocus();
            return;
        }

        // Parent Email validation
        if (parentEmail.isEmpty()) {
            etParentEmail.setError("Parent email is required");
            etParentEmail.requestFocus();
            return;
        }
        if (!parentEmail.toLowerCase().endsWith("@gmail.com")) {
            etParentEmail.setError("Parent email must end with @gmail.com");
            etParentEmail.requestFocus();
            return;
        }

        // Uniqueness checks
        if (phone.equals(parentPhone)) {
            etParentPhone.setError("Parent phone cannot be same as student phone");
            etParentPhone.requestFocus();
            return;
        }
        if (email.equalsIgnoreCase(parentEmail)) {
            etParentEmail.setError("Parent email cannot be same as student email");
            etParentEmail.requestFocus();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);

        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.MENTOR_MENTEES,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            String message = isEditMode ? "Mentee updated successfully" : "Mentee added successfully";
                            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        } else {
                            String message = json.optString("message", "Failed to save mentee");
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                            Log.e(TAG, "Server error: " + message);
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON parse error: " + e.getMessage() + ", Response: " + response);
                        Toast.makeText(this, "Error parsing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    
                    String errorMsg = "Network error";
                    if (error.networkResponse != null) {
                        errorMsg = "Server error: " + error.networkResponse.statusCode;
                        try {
                            String body = new String(error.networkResponse.data, "UTF-8");
                            Log.e(TAG, "Error body: " + body);
                            errorMsg += " - " + body;
                        } catch (Exception e) {
                            Log.e(TAG, "Error reading body: " + e.getMessage());
                        }
                    } else if (error.getMessage() != null) {
                        errorMsg = error.getMessage();
                    }
                    
                    Log.e(TAG, "Request error: " + errorMsg);
                    Toast.makeText(this, "Failed to save: " + errorMsg, Toast.LENGTH_LONG).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("mentor_id", String.valueOf(sessionManager.getUserId()));
                params.put("reg_no", regId);
                params.put("name", name);
                params.put("department", department);
                params.put("year", String.valueOf(year));
                params.put("phone", phone);
                params.put("email", email);
                params.put("parent_phone", parentPhone);
                params.put("parent_email", parentEmail);
                if (isEditMode) {
                    params.put("student_id", String.valueOf(studentId));
                }
                Log.d(TAG, "Sending params: " + params.toString());
                return params;
            }
        };

        // Set timeout
        request.setRetryPolicy(new com.android.volley.DefaultRetryPolicy(
                30000, // 30 seconds timeout
                0, // no retries
                com.android.volley.DefaultRetryPolicy.DEFAULT_BACKOFF_MULT
        ));

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}

