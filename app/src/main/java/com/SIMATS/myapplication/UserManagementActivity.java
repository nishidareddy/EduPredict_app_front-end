package com.SIMATS.myapplication;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.adapters.UserAdapter;
import com.SIMATS.myapplication.models.User;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * User Management Activity - Admin can view, enable/disable, reset passwords, and delete users
 */
public class UserManagementActivity extends AppCompatActivity implements UserAdapter.OnUserActionListener {

    private static final String TAG = "UserManagement";

    private ImageView btnBack;
    private Button btnAddUser;
    private TextView tabFaculty, tabAdmins;
    private EditText etSearch;
    private RecyclerView rvUsers;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    private UserAdapter userAdapter;
    private List<User> allUsers = new ArrayList<>();
    private List<User> filteredUsers = new ArrayList<>();
    private String currentTab = "faculty"; // "faculty" or "admin"
    private com.SIMATS.myapplication.utils.SessionManager sessionManager;

    // Activity result launcher for Add User
    private ActivityResultLauncher<Intent> addUserLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_management);

        // Register activity result launcher
        addUserLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        // User was created, reload the list
                        loadUsers();
                    }
                }
        );

        sessionManager = new com.SIMATS.myapplication.utils.SessionManager(this);
        initViews();
        setupListeners();
        setupRecyclerView();
        loadUsers();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnAddUser = findViewById(R.id.btnAddUser);
        tabFaculty = findViewById(R.id.tabFaculty);
        tabAdmins = findViewById(R.id.tabAdmins);
        etSearch = findViewById(R.id.etSearch);
        rvUsers = findViewById(R.id.rvUsers);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);
    }

    private void setupListeners() {
        // Back button - go to Admin Dashboard
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(this, AdminDashboardActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        });

        // Add User button - navigate to Add User screen
        btnAddUser.setOnClickListener(v -> {
            Intent intent = new Intent(this, admin_addUser.class);
            addUserLauncher.launch(intent);
        });

        // Tab clicks
        tabFaculty.setOnClickListener(v -> {
            currentTab = "faculty";
            updateTabStyles();
            filterUsers();
        });

        tabAdmins.setOnClickListener(v -> {
            currentTab = "admin";
            updateTabStyles();
            filterUsers();
        });

        // Search functionality
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterUsers();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void updateTabStyles() {
        if ("faculty".equals(currentTab)) {
            tabFaculty.setTextColor(getResources().getColor(android.R.color.black));
            tabFaculty.setTypeface(null, android.graphics.Typeface.BOLD);
            tabAdmins.setTextColor(getResources().getColor(android.R.color.darker_gray));
            tabAdmins.setTypeface(null, android.graphics.Typeface.NORMAL);
        } else {
            tabAdmins.setTextColor(getResources().getColor(android.R.color.black));
            tabAdmins.setTypeface(null, android.graphics.Typeface.BOLD);
            tabFaculty.setTextColor(getResources().getColor(android.R.color.darker_gray));
            tabFaculty.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
    }

    private void setupRecyclerView() {
        userAdapter = new UserAdapter(filteredUsers, sessionManager.getUserId(), this);
        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        rvUsers.setAdapter(userAdapter);
    }

    private void loadUsers() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        // Load all users
        StringRequest request = new StringRequest(Request.Method.GET, 
                ApiConfig.ADMIN_LIST_USERS + "?role=all",
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONArray usersArray = json.getJSONObject("data").getJSONArray("users");
                            allUsers.clear();
                            
                            for (int i = 0; i < usersArray.length(); i++) {
                                JSONObject userJson = usersArray.getJSONObject(i);
                                User user = new User(
                                    userJson.getInt("user_id"),
                                    userJson.getString("reg_id"),
                                    userJson.getString("name"),
                                    userJson.getString("email"),
                                    userJson.getString("role"),
                                    userJson.getString("status")
                                );
                                allUsers.add(user);
                            }
                            
                            filterUsers();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error parsing data", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to load users", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void filterUsers() {
        String searchQuery = etSearch.getText().toString().toLowerCase().trim();
        
        filteredUsers.clear();
        
        for (User user : allUsers) {
            // Filter by current tab
            if (!user.getRole().equals(currentTab)) continue;
            
            // Filter by search query
            if (!searchQuery.isEmpty()) {
                if (!user.getName().toLowerCase().contains(searchQuery) &&
                    !user.getRegId().toLowerCase().contains(searchQuery) &&
                    !user.getEmail().toLowerCase().contains(searchQuery)) {
                    continue;
                }
            }
            
            filteredUsers.add(user);
        }
        
        userAdapter.notifyDataSetChanged();
        
        // Show empty state if no users found
        if (filteredUsers.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText("No " + currentTab + " users found");
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
    }

    @Override
    public void onToggleStatus(User user, int position) {
        String action = "active".equals(user.getStatus()) ? "disable" : "enable";
        
        new AlertDialog.Builder(this)
            .setTitle("Confirm Action")
            .setMessage("Are you sure you want to " + action + " " + user.getName() + "?")
            .setPositiveButton("Yes", (dialog, which) -> toggleUserStatus(user, position))
            .setNegativeButton("No", null)
            .show();
    }

    private void toggleUserStatus(User user, int position) {
        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.ADMIN_TOGGLE_USER,
                response -> {
                    Log.d(TAG, "Toggle Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            String newStatus = json.getJSONObject("data").getString("new_status");
                            user.setStatus(newStatus);
                            userAdapter.notifyItemChanged(position);
                            Toast.makeText(this, "User " + ("active".equals(newStatus) ? "enabled" : "disabled"), Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, json.optString("message", "Failed to update"), Toast.LENGTH_SHORT).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                    }
                },
                error -> {
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to update user status", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("user_id", String.valueOf(user.getUserId()));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    @Override
    public void onResetPassword(User user) {
        new AlertDialog.Builder(this)
            .setTitle("Reset Password")
            .setMessage("Are you sure you want to reset password for " + user.getName() + "?")
            .setPositiveButton("Yes", (dialog, which) -> resetPassword(user))
            .setNegativeButton("No", null)
            .show();
    }

    private void resetPassword(User user) {
        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.ADMIN_RESET_PASSWORD,
                response -> {
                    Log.d(TAG, "Reset Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            String tempPassword = json.getJSONObject("data").getString("temp_password");
                            
                            new AlertDialog.Builder(this)
                                .setTitle("Password Reset Successful")
                                .setMessage("Temporary password for " + user.getName() + ":\n\n" + tempPassword + "\n\nPlease share this with the user securely.")
                                .setPositiveButton("OK", null)
                                .show();
                        } else {
                            Toast.makeText(this, json.optString("message", "Failed to reset password"), Toast.LENGTH_SHORT).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                    }
                },
                error -> {
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to reset password", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("user_id", String.valueOf(user.getUserId()));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    @Override
    public void onDeleteUser(User user, int position) {
        new AlertDialog.Builder(this)
            .setTitle("Delete User")
            .setMessage("Are you sure you want to PERMANENTLY delete " + user.getName() + "?\n\nThis action cannot be undone!")
            .setPositiveButton("Delete", (dialog, which) -> deleteUser(user, position))
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void deleteUser(User user, int position) {
        progressBar.setVisibility(View.VISIBLE);
        
        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.ADMIN_DELETE_USER,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Delete Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            // Remove from lists and update adapter
                            allUsers.remove(user);
                            filteredUsers.remove(position);
                            userAdapter.notifyItemRemoved(position);
                            
                            Toast.makeText(this, "User deleted successfully", Toast.LENGTH_SHORT).show();
                            
                            // Check if list is empty
                            if (filteredUsers.isEmpty()) {
                                tvEmpty.setVisibility(View.VISIBLE);
                                tvEmpty.setText("No " + currentTab + " users found");
                            }
                        } else {
                            Toast.makeText(this, json.optString("message", "Failed to delete user"), Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error processing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to delete user", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("user_id", String.valueOf(user.getUserId()));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        Intent intent = new Intent(this, AdminDashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }
}
