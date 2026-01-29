package com.SIMATS.myapplication;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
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

public class LoginPage extends AppCompatActivity {

    private static final String TAG = "LoginPage";

    private EditText etRegistrationId;
    private EditText etPassword;
    private Button btnLogin;
    private ProgressDialog progressDialog;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login_page);

        // Initialize session manager
        sessionManager = new SessionManager(this);

        // Check if already logged in
        if (sessionManager.isLoggedIn()) {
            navigateToAppropriateScreen();
            return;
        }

        // Initialize views
        etRegistrationId = findViewById(R.id.etRegistrationId);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);

        // Initialize progress dialog
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Logging in...");
        progressDialog.setCancelable(false);

        // Set login button click listener
        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    private void attemptLogin() {
        String registrationId = etRegistrationId.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        // Validation
        if (registrationId.isEmpty()) {
            etRegistrationId.setError("Registration ID is required");
            etRegistrationId.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        // Show progress
        progressDialog.show();

        // Make API request
        Log.d(TAG, "Making login request to: " + ApiConfig.LOGIN);
        StringRequest stringRequest = new StringRequest(Request.Method.POST, ApiConfig.LOGIN,
                response -> {
                    progressDialog.dismiss();
                    Log.d(TAG, "Response: " + response);
                    handleLoginResponse(response);
                },
                error -> {
                    progressDialog.dismiss();
                    String errorMsg = "Connection error";
                    if (error.networkResponse != null) {
                        errorMsg = "Server error: " + error.networkResponse.statusCode;
                        Log.e(TAG, "Status Code: " + error.networkResponse.statusCode);
                        try {
                            String responseBody = new String(error.networkResponse.data, "UTF-8");
                            Log.e(TAG, "Response: " + responseBody);
                            errorMsg = responseBody;
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing response: " + e.getMessage());
                        }
                    } else if (error.getMessage() != null) {
                        errorMsg = error.getMessage();
                        Log.e(TAG, "Error: " + error.getMessage());
                    } else {
                        Log.e(TAG, "Unknown error: " + error.toString());
                        errorMsg = "Network unavailable. Check your connection.";
                    }
                    Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("reg_id", registrationId);
                params.put("password", password);
                Log.d(TAG, "Sending params: reg_id=" + registrationId);
                return params;
            }
            
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("Content-Type", "application/x-www-form-urlencoded");
                return headers;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(stringRequest);
    }

    private void handleLoginResponse(String response) {
        try {
            JSONObject jsonResponse = new JSONObject(response);
            String status = jsonResponse.getString("status");

            if ("success".equals(status)) {
                JSONObject userData = jsonResponse.getJSONObject("data").getJSONObject("user");

                int userId = userData.getInt("user_id");
                String regId = userData.getString("reg_id");
                String name = userData.getString("name");
                String email = userData.getString("email");
                String role = userData.getString("role");
                String userStatus = userData.getString("status");
                boolean forcePasswordChange = userData.optBoolean("force_password_change", false);
                boolean autoCounselling = userData.optBoolean("auto_counselling", false);

                // Create session
                sessionManager.createLoginSession(userId, regId, name, email, role, userStatus, forcePasswordChange);
                sessionManager.setAutoCounselling(autoCounselling);

                Toast.makeText(this, "Welcome, " + name + "!", Toast.LENGTH_SHORT).show();

                // Navigate based on role
                navigateToAppropriateScreen();

            } else {
                String message = jsonResponse.optString("message", "Login failed");
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }

        } catch (JSONException e) {
            Log.e(TAG, "JSON parsing error: " + e.getMessage());
            Toast.makeText(this, "Error processing response", Toast.LENGTH_SHORT).show();
        }
    }

    private void navigateToAppropriateScreen() {
        Intent intent;

        if (sessionManager.isAdmin()) {
            // Admin goes directly to Admin Dashboard
            intent = new Intent(this, AdminDashboardActivity.class);
        } else {
            // Faculty goes to Role Selector (Faculty/Mentor choice)
            intent = new Intent(this, RoleSelectorActivity.class);
        }

        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
    }
}