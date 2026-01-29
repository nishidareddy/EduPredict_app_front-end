package com.SIMATS.myapplication;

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
import com.SIMATS.myapplication.adapters.MenteeAdapter;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * My Mentees Activity - Displays list of mentees assigned to this mentor
 */
public class MentorMenteesActivity extends AppCompatActivity {

    private static final String TAG = "MentorMentees";

    private ImageView iconBack;
    private Button btnAddMentee;
    private EditText etSearch;
    private TextView tvEmpty, tvShowMore;
    private RecyclerView rvMentees;
    private ProgressBar progressBar;
    private SessionManager sessionManager;
    private MenteeAdapter adapter;
    private JSONArray allMentees = new JSONArray();

    private ActivityResultLauncher<Intent> addEditLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mentor_mentees);

        sessionManager = new SessionManager(this);

        // Setup activity result launcher
        addEditLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        loadMentees("");
                    }
                });

        initViews();
        setupListeners();
        loadMentees("");
    }

    private void initViews() {
        iconBack = findViewById(R.id.iconBack);
        btnAddMentee = findViewById(R.id.btnAddMentee);
        etSearch = findViewById(R.id.etSearch);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvShowMore = findViewById(R.id.tvShowMore);
        rvMentees = findViewById(R.id.rvMentees);
        progressBar = findViewById(R.id.progressBar);

        // Setup RecyclerView
        rvMentees.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MenteeAdapter(new JSONArray(), this::onMenteeClick);
        rvMentees.setAdapter(adapter);
    }

    private void setupListeners() {
        iconBack.setOnClickListener(v -> finish());

        // Add Mentee button
        btnAddMentee.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddEditMenteeActivity.class);
            intent.putExtra("is_edit", false);
            addEditLauncher.launch(intent);
        });

        // Search functionality
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterMentees(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Show More (placeholder)
        tvShowMore.setOnClickListener(v -> {
            Toast.makeText(this, "Loading more...", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadMentees(String search) {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        String url = ApiConfig.MENTOR_MENTEES + "?user_id=" + sessionManager.getUserId();
        if (!search.isEmpty()) {
            url += "&search=" + search;
        }

        StringRequest request = new StringRequest(Request.Method.GET, url,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");
                            allMentees = data.optJSONArray("mentees");
                            if (allMentees == null) {
                                allMentees = new JSONArray();
                            }

                            if (allMentees.length() > 0) {
                                adapter.updateData(allMentees);
                                rvMentees.setVisibility(View.VISIBLE);
                                tvEmpty.setVisibility(View.GONE);
                                
                                // Show "Show More" if there are many mentees
                                if (allMentees.length() > 10) {
                                    tvShowMore.setVisibility(View.VISIBLE);
                                } else {
                                    tvShowMore.setVisibility(View.GONE);
                                }
                            } else {
                                rvMentees.setVisibility(View.GONE);
                                tvEmpty.setVisibility(View.VISIBLE);
                                tvShowMore.setVisibility(View.GONE);
                            }
                        } else {
                            String message = json.optString("message", "Failed to load mentees");
                            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                            tvEmpty.setVisibility(View.VISIBLE);
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error parsing data", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + (error.getMessage() != null ? error.getMessage() : "Network error"));
                    Toast.makeText(this, "Failed to load mentees", Toast.LENGTH_SHORT).show();
                    tvEmpty.setVisibility(View.VISIBLE);
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void filterMentees(String query) {
        if (query.isEmpty()) {
            adapter.updateData(allMentees);
            return;
        }

        JSONArray filtered = new JSONArray();
        String lowerQuery = query.toLowerCase();

        for (int i = 0; i < allMentees.length(); i++) {
            try {
                JSONObject mentee = allMentees.getJSONObject(i);
                String name = mentee.optString("name", "").toLowerCase();
                String regNo = mentee.optString("reg_no", "").toLowerCase();

                if (name.contains(lowerQuery) || regNo.contains(lowerQuery)) {
                    filtered.put(mentee);
                }
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }

        adapter.updateData(filtered);

        if (filtered.length() == 0) {
            tvEmpty.setText("No mentees match your search");
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
    }

    private void onMenteeClick(JSONObject mentee) {
        // Navigate to Mentee Detail Page
        Intent intent = new Intent(this, MenteeDetailActivity.class);
        intent.putExtra("student_id", mentee.optInt("student_id", 0));
        intent.putExtra("reg_no", mentee.optString("reg_no", ""));
        intent.putExtra("name", mentee.optString("name", ""));
        intent.putExtra("department", mentee.optString("department", ""));
        intent.putExtra("year", mentee.optInt("year", 0));
        intent.putExtra("counselling_count", mentee.optInt("counselling_count", 0));
        intent.putExtra("phone", mentee.optString("phone", ""));
        intent.putExtra("email", mentee.optString("email", ""));
        intent.putExtra("parent_phone", mentee.optString("parent_phone", ""));
        intent.putExtra("parent_email", mentee.optString("parent_email", ""));
        addEditLauncher.launch(intent);
    }
}
