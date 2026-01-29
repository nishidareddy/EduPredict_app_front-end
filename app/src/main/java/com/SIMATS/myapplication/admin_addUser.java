package com.SIMATS.myapplication;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * Add User Activity - Admin can create new Faculty or Admin users
 */
public class admin_addUser extends AppCompatActivity {

    private static final String TAG = "AddUser";

    private ImageView btnBack;
    private EditText etRegId, etName, etEmail, etPassword;
    private Spinner spinnerRole;
    private SwitchCompat switchStatus;
    private Button btnCreateUser;
    private ProgressBar progressBar;

    private String[] roles = {"Faculty", "Admin"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_add_user);

        initViews();
        setupSpinner();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        etRegId = findViewById(R.id.etRegId);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        spinnerRole = findViewById(R.id.spinnerRole);
        switchStatus = findViewById(R.id.switchStatus);
        btnCreateUser = findViewById(R.id.btnCreateUser);
        progressBar = findViewById(R.id.progressBar);
    }

    private void setupSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                roles
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRole.setAdapter(adapter);
    }

    private void setupListeners() {
        // Back button
        btnBack.setOnClickListener(v -> finish());

        // Create User button
        btnCreateUser.setOnClickListener(v -> validateAndCreateUser());
    }

    private void validateAndCreateUser() {
        String regId = etRegId.getText().toString().trim();
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String role = spinnerRole.getSelectedItem().toString().toLowerCase();
        String status = switchStatus.isChecked() ? "active" : "inactive";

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

        if (email.isEmpty()) {
            etEmail.setError("Email is required");
            etEmail.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email");
            etEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            etPassword.requestFocus();
            return;
        }

        // Create user
        createUser(regId, name, email, password, role, status);
    }

    private void createUser(String regId, String name, String email, String password, String role, String status) {
        progressBar.setVisibility(View.VISIBLE);
        btnCreateUser.setEnabled(false);

        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.ADMIN_ADD_USER,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    btnCreateUser.setEnabled(true);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "User created successfully!", Toast.LENGTH_SHORT).show();
                            
                            // Return to User Management with result
                            Intent resultIntent = new Intent();
                            resultIntent.putExtra("user_created", true);
                            setResult(RESULT_OK, resultIntent);
                            finish();
                        } else {
                            String message = json.optString("message", "Failed to create user");
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error processing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnCreateUser.setEnabled(true);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to create user. Check connection.", Toast.LENGTH_LONG).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("reg_id", regId);
                params.put("name", name);
                params.put("email", email);
                params.put("password", password);
                params.put("role", role);
                params.put("status", status);
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}