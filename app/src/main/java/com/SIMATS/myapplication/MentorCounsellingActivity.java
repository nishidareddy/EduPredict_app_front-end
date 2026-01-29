package com.SIMATS.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.adapters.CounsellingAdapter;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * Mentor Counselling Activity - Displays and manages counselling sessions
 */
public class MentorCounsellingActivity extends AppCompatActivity {

    private static final String TAG = "MentorCounselling";

    private ImageView iconBack, iconMenu;
    private Button btnAll, btnRequested, btnPending, btnCompleted, btnRejected;
    private TextView tvEmpty, tvTitle;
    private ProgressBar progressBar;
    private SessionManager sessionManager;

    private Map<String, TabWidgets> tabs = new HashMap<>();
    private String currentFilter = "all";

    private ActivityResultLauncher<Intent> scheduleLauncher;

    private static class TabWidgets {
        LinearLayout container;
        RecyclerView rv;
        EditText etSearch;
        TextView tvCount;
        CounsellingAdapter adapter;
        JSONArray allSessions = new JSONArray();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mentor_counselling);

        sessionManager = new SessionManager(this);

        // Setup activity result launcher for schedule page
        scheduleLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        // Reload sessions after scheduling
                        loadSessions(currentFilter);
                    }
                });

        initViews();
        setupListeners();

        // Check if there's a filter from intent (e.g., from notifications)
        String intentFilter = getIntent().getStringExtra("filter");
        if (intentFilter != null && !intentFilter.isEmpty()) {
            currentFilter = intentFilter;
            setActiveFilter(currentFilter);
            
            // Update title if showing new requests
            if (intentFilter.equals("requested")) {
                tvTitle.setText("Counselling");
            }
        }

        loadSessions(currentFilter);
    }

    private void initViews() {
        iconBack = findViewById(R.id.iconBack);
        iconMenu = findViewById(R.id.iconMenu);
        tvTitle = findViewById(R.id.title);
        btnAll = findViewById(R.id.btnAll);
        btnRequested = findViewById(R.id.btnRequested);
        btnPending = findViewById(R.id.btnPending);
        btnCompleted = findViewById(R.id.btnCompleted);
        btnRejected = findViewById(R.id.btnRejected);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);

        // Setup individual tabs
        setupTab("all", R.id.containerAll, R.id.rvSessionsAll, R.id.etSearchAll, R.id.tvCountAll);
        setupTab("requested", R.id.containerRequested, R.id.rvSessionsRequested, R.id.etSearchRequested, R.id.tvCountRequested);
        setupTab("pending", R.id.containerPending, R.id.rvSessionsPending, R.id.etSearchPending, R.id.tvCountPending);
        setupTab("completed", R.id.containerCompleted, R.id.rvSessionsCompleted, R.id.etSearchCompleted, R.id.tvCountCompleted);
        setupTab("rejected", R.id.containerRejected, R.id.rvSessionsRejected, R.id.etSearchRejected, R.id.tvCountRejected);
    }

    private void setupTab(String filter, int containerId, int rvId, int searchId, int countId) {
        TabWidgets tw = new TabWidgets();
        tw.container = findViewById(containerId);
        tw.rv = findViewById(rvId);
        tw.etSearch = findViewById(searchId);
        tw.tvCount = findViewById(countId);
        
        tw.rv.setLayoutManager(new LinearLayoutManager(this));
        tw.adapter = new CounsellingAdapter(new JSONArray(), new CounsellingAdapter.OnSessionActionListener() {
            @Override
            public void onApprove(JSONObject session) { navigateToSchedulePage(session); }
            @Override
            public void onReject(JSONObject session) { showRejectDialog(session); }
            @Override
            public void onComplete(JSONObject session) { completeSession(session); }
        });
        tw.rv.setAdapter(tw.adapter);

        // Add search listener
        tw.etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                filterSessions(filter, s.toString());
            }
        });

        tabs.put(filter, tw);
    }

    private void filterSessions(String filter, String query) {
        TabWidgets tw = tabs.get(filter);
        if (tw == null) return;

        JSONArray original = tw.allSessions;
        JSONArray filtered = new JSONArray();
        String q = query.toLowerCase().trim();

        for (int i = 0; i < original.length(); i++) {
            JSONObject s = original.optJSONObject(i);
            if (s == null) continue;

            String name = s.optString("student_name", "").toLowerCase();
            String regNo = s.optString("reg_no", "").toLowerCase();

            if (q.isEmpty() || name.contains(q) || regNo.contains(q)) {
                filtered.put(s);
            }
        }

        tw.adapter.updateData(filtered);
        tw.tvCount.setText(filter.equals("requested") ? "NEW REQUESTS" : "Total: " + filtered.length() + " sessions");
        
        tw.rv.setVisibility(filtered.length() > 0 ? View.VISIBLE : View.GONE);
        // We only show tvEmpty if ALL filters result in 0? No, per tab.
        // But tvEmpty is shared. I'll handle it in loadSessions mostly.
    }

    private void setupListeners() {
        iconBack.setOnClickListener(v -> finish());

        btnAll.setOnClickListener(v -> {
            setActiveFilter("all");
            loadSessions("all");
        });
        btnRequested.setOnClickListener(v -> {
            setActiveFilter("requested");
            loadSessions("requested");
        });
        btnPending.setOnClickListener(v -> {
            setActiveFilter("pending");
            loadSessions("pending");
        });
        btnCompleted.setOnClickListener(v -> {
            setActiveFilter("completed");
            loadSessions("completed");
        });
        btnRejected.setOnClickListener(v -> {
            setActiveFilter("rejected");
            loadSessions("rejected");
        });
        
        // 3-dot menu
        iconMenu.setOnClickListener(v -> showOptionsMenu(v));
    }
    
    private void showOptionsMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Clear Completed Sessions");
        popup.getMenu().add(0, 2, 1, "Clear Rejected Sessions");

        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    // Clear completed sessions
                    new AlertDialog.Builder(this)
                            .setTitle("Clear Completed Sessions")
                            .setMessage("Are you sure you want to remove all completed sessions from this list?")
                            .setPositiveButton("Clear Completed Sessions", (d, w) -> clearCompletedSessions())
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
                case 2:
                    // Clear rejected sessions
                    new AlertDialog.Builder(this)
                            .setTitle("Clear Rejected Sessions")
                            .setMessage("Are you sure you want to remove all rejected sessions from this list?")
                            .setPositiveButton("Clear Rejected Sessions", (d, w) -> clearRejectedSessions())
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
            }
            return false;
        });

        popup.show();
    }
    
    private void markAllNotificationsAsRead() {
        String url = ApiConfig.NOTIFICATIONS;
        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    Toast.makeText(this, "All marked as read", Toast.LENGTH_SHORT).show();
                },
                error -> {
                    Toast.makeText(this, "Failed to mark as read", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "read_all");
                params.put("user_id", String.valueOf(sessionManager.getUserId()));
                return params;
            }
        };
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
    
    private void clearCompletedSessions() {
        String url = ApiConfig.COUNSELLING;
        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    Toast.makeText(this, "Completed sessions cleared", Toast.LENGTH_SHORT).show();
                    loadSessions(currentFilter);
                },
                error -> {
                    Toast.makeText(this, "Failed to clear sessions", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "clear_completed");
                params.put("mentor_id", String.valueOf(sessionManager.getUserId()));
                return params;
            }
        };
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void clearRejectedSessions() {
        String url = ApiConfig.COUNSELLING;
        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    Toast.makeText(this, "Rejected sessions cleared", Toast.LENGTH_SHORT).show();
                    loadSessions(currentFilter);
                },
                error -> {
                    Toast.makeText(this, "Failed to clear sessions", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "clear_rejected");
                params.put("mentor_id", String.valueOf(sessionManager.getUserId()));
                return params;
            }
        };
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void setActiveFilter(String filter) {
        currentFilter = filter;

        // Reset all buttons to outline style
        btnAll.setBackgroundResource(R.drawable.bg_outline_button_blue);
        btnAll.setTextColor(0xFF1E88E5);
        btnRequested.setBackgroundResource(R.drawable.bg_outline_button_blue);
        btnRequested.setTextColor(0xFF1E88E5);
        btnPending.setBackgroundResource(R.drawable.bg_outline_button_blue);
        btnPending.setTextColor(0xFF1E88E5);
        btnCompleted.setBackgroundResource(R.drawable.bg_outline_button_blue);
        btnCompleted.setTextColor(0xFF1E88E5);
        btnRejected.setBackgroundResource(R.drawable.bg_outline_button_blue);
        btnRejected.setTextColor(0xFF1E88E5);

        // Hide all containers
        for (TabWidgets tw : tabs.values()) {
            tw.container.setVisibility(View.GONE);
        }

        // Show active container and button
        TabWidgets activeTab = tabs.get(filter);
        if (activeTab != null) {
            activeTab.container.setVisibility(View.VISIBLE);
        }

        Button activeBtn;
        switch (filter) {
            case "requested": activeBtn = btnRequested; break;
            case "pending": activeBtn = btnPending; break;
            case "completed": activeBtn = btnCompleted; break;
            case "rejected": activeBtn = btnRejected; break;
            default: activeBtn = btnAll;
        }
        activeBtn.setBackgroundResource(R.drawable.bg_primary_button);
        activeBtn.setTextColor(0xFFFFFFFF);
    }

    private void loadSessions(String status) {
        TabWidgets tw = tabs.get(status);
        if (tw == null) return;

        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        String url = ApiConfig.COUNSELLING + "?mentor_id=" + sessionManager.getUserId();
        if (!status.equals("all")) {
            url += "&status=" + status;
        }

        StringRequest request = new StringRequest(Request.Method.GET, url,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");
                            JSONArray sessions = data.optJSONArray("sessions");
                            if (sessions == null) sessions = new JSONArray();

                            tw.allSessions = sessions;
                            // Apply existing search if any
                            String query = tw.etSearch.getText().toString();
                            filterSessions(status, query);

                            if (sessions.length() == 0) {
                                tvEmpty.setVisibility(View.VISIBLE);
                            }
                        }
                    } catch (JSONException e) {
                        tvEmpty.setVisibility(View.VISIBLE);
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    tvEmpty.setVisibility(View.VISIBLE);
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void navigateToSchedulePage(JSONObject session) {
        // First accept the session, then navigate to schedule page
        int sessionId = session.optInt("session_id", 0);
        if (sessionId == 0) return;

        progressBar.setVisibility(View.VISIBLE);

        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.COUNSELLING,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Accept Response: " + response);

                    // Navigate to schedule page
                    Intent intent = new Intent(this, SetCounsellingScheduleActivity.class);
                    intent.putExtra("session_id", sessionId);
                    intent.putExtra("student_name", session.optString("student_name", "Unknown"));
                    intent.putExtra("reg_no", session.optString("reg_no", ""));
                    intent.putExtra("course", session.optString("department", ""));
                    scheduleLauncher.launch(intent);
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Failed to accept request", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "accept");
                params.put("session_id", String.valueOf(sessionId));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void showRejectDialog(JSONObject session) {
        int sessionId = session.optInt("session_id", 0);
        if (sessionId == 0) return;

        // Create dialog with reason input
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Reject Counselling Request");
        builder.setMessage("Please provide a reason for rejection:");

        // Add input field
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setHint("Enter reason for rejection");
        input.setMinLines(2);
        input.setMaxLines(4);
        input.setPadding(48, 32, 48, 32);
        builder.setView(input);

        builder.setPositiveButton("Reject", null); // Set to null initially
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        AlertDialog dialog = builder.create();
        dialog.show();

        // Override positive button to add confirmation
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String reason = input.getText().toString().trim();
            if (reason.isEmpty()) {
                input.setError("Please enter a reason");
                return;
            }

            // Show confirmation dialog
            new AlertDialog.Builder(this)
                    .setTitle("Confirm Rejection")
                    .setMessage("Are you sure you want to reject this counselling request?\n\nReason: " + reason)
                    .setPositiveButton("Confirm Rejection", (confirmDialog, which) -> {
                        dialog.dismiss();
                        rejectSession(sessionId, reason);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void rejectSession(int sessionId, String reason) {
        progressBar.setVisibility(View.VISIBLE);

        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.COUNSELLING,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Reject Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        String message = json.optString("message", "Request rejected");
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    } catch (JSONException e) {
                        Toast.makeText(this, "Request rejected", Toast.LENGTH_SHORT).show();
                    }

                    // Reload sessions
                    loadSessions(currentFilter);
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Failed to reject request", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "reject");
                params.put("session_id", String.valueOf(sessionId));
                params.put("reason", reason);
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void completeSession(JSONObject session) {
        int sessionId = session.optInt("session_id", 0);
        if (sessionId == 0) return;

        new AlertDialog.Builder(this)
                .setTitle("Complete Session")
                .setMessage("Mark this counselling session as completed?")
                .setPositiveButton("Complete", (dialog, which) -> {
                    progressBar.setVisibility(View.VISIBLE);

                    StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.COUNSELLING,
                            response -> {
                                progressBar.setVisibility(View.GONE);
                                Toast.makeText(this, "Session completed", Toast.LENGTH_SHORT).show();
                                loadSessions(currentFilter);
                            },
                            error -> {
                                progressBar.setVisibility(View.GONE);
                                Toast.makeText(this, "Failed to complete session", Toast.LENGTH_SHORT).show();
                            }) {
                        @Override
                        protected Map<String, String> getParams() {
                            Map<String, String> params = new HashMap<>();
                            params.put("action", "complete");
                            params.put("session_id", String.valueOf(sessionId));
                            params.put("notes", "Session completed");
                            return params;
                        }
                    };

                    VolleySingleton.getInstance(this).addToRequestQueue(request);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
