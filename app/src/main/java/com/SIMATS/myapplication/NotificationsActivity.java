package com.SIMATS.myapplication;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.google.android.material.tabs.TabLayout;
import com.SIMATS.myapplication.adapters.NotificationAdapter;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class NotificationsActivity extends AppCompatActivity implements NotificationAdapter.OnSelectionChangeListener {

    private RecyclerView rvNotifications;
    private NotificationAdapter adapter;
    private SessionManager sessionManager;
    private TextView tvEmpty, tvTitle;
    private ImageView iconMenu;
    private LinearLayout bottomActionBar;
    private Button btnCancel, btnDeleteSelected;
    private TabLayout tabLayout;
    private String currentFilter = "all";
    private int courseId = 0; // Optional course filter

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        sessionManager = new SessionManager(this);
        
        // Get optional course_id filter from intent
        courseId = getIntent().getIntExtra("course_id", 0);
        
        if ("faculty".equalsIgnoreCase(sessionManager.getRole())) {
            setContentView(R.layout.activity_faculty_notifications);
            initFacultyViews();
        } else {
            setContentView(R.layout.activity_notifications);
        }

        rvNotifications = findViewById(R.id.rvNotifications);
        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        
        adapter = new NotificationAdapter(new JSONArray());
        adapter.setSelectionListener(this);
        adapter.setOnNotificationClickListener((notificationId, isRead) -> {
            if (!adapter.isSelectionMode() && !isRead) {
                markAsRead(notificationId);
            }
        });
        rvNotifications.setAdapter(adapter);

        findViewById(R.id.iconBack).setOnClickListener(v -> {
            if (adapter.isSelectionMode()) {
                exitSelectionMode();
            } else {
                finish();
            }
        });

        loadNotifications();
    }

    private void initFacultyViews() {
        tvEmpty = findViewById(R.id.tvEmpty);
        tvTitle = findViewById(R.id.tvTitle);
        iconMenu = findViewById(R.id.iconMenu);
        bottomActionBar = findViewById(R.id.bottomActionBar);
        btnCancel = findViewById(R.id.btnCancel);
        btnDeleteSelected = findViewById(R.id.btnDeleteSelected);
        tabLayout = findViewById(R.id.tabLayout);

        // Setup tabs
        tabLayout.addTab(tabLayout.newTab().setText("New"));
        tabLayout.addTab(tabLayout.newTab().setText("All"));
        
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    currentFilter = "unread";
                } else {
                    currentFilter = "all";
                }
                loadNotifications();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                loadNotifications();
            }
        });

        iconMenu.setOnClickListener(v -> showOptionsMenu(v));
        
        btnCancel.setOnClickListener(v -> exitSelectionMode());
        
        btnDeleteSelected.setOnClickListener(v -> deleteSelected());
    }

    private void showOptionsMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Read All");
        popup.getMenu().add(0, 2, 1, "Clear All");
        popup.getMenu().add(0, 3, 2, "Select");

        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    markAllAsRead();
                    return true;
                case 2:
                    clearAllNotifications();
                    return true;
                case 3:
                    enterSelectionMode();
                    return true;
            }
            return false;
        });

        popup.show();
    }

    private void enterSelectionMode() {
        adapter.setSelectionMode(true);
        bottomActionBar.setVisibility(View.VISIBLE);
        tvTitle.setText("Select Notifications");
    }

    private void exitSelectionMode() {
        adapter.setSelectionMode(false);
        bottomActionBar.setVisibility(View.GONE);
        tvTitle.setText("Notifications");
    }

    @Override
    public void onSelectionChanged(int count) {
        btnDeleteSelected.setText("Delete Selected (" + count + ")");
    }

    private void loadNotifications() {
        String url = ApiConfig.BASE_URL + "notifications.php?user_id=" + sessionManager.getUserId() 
                + "&filter=" + currentFilter;
        
        // Add course filter if viewing from within a course
        if (courseId > 0) {
            url += "&course_id=" + courseId;
        }

        StringRequest request = new StringRequest(Request.Method.GET, url,
                response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONArray data = json.getJSONArray("data");
                            adapter.updateData(data);
                            if (tvEmpty != null) {
                                tvEmpty.setVisibility(data.length() == 0 ? View.VISIBLE : View.GONE);
                                rvNotifications.setVisibility(data.length() == 0 ? View.GONE : View.VISIBLE);
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                },
                error -> Toast.makeText(this, "Failed to load notifications", Toast.LENGTH_SHORT).show()
        );

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void markAsRead(int notificationId) {
        String url = ApiConfig.BASE_URL + "notifications.php";

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    // Reload if in "New" tab
                    if (currentFilter.equals("unread")) {
                        loadNotifications();
                    }
                },
                error -> {}
        ) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "mark_read");
                params.put("user_id", String.valueOf(sessionManager.getUserId()));
                params.put("notification_id", String.valueOf(notificationId));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void markAllAsRead() {
        String url = ApiConfig.BASE_URL + "notifications.php";

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        Toast.makeText(this, json.optString("message", "Done"), Toast.LENGTH_SHORT).show();
                        loadNotifications();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                },
                error -> Toast.makeText(this, "Failed", Toast.LENGTH_SHORT).show()
        ) {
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

    private void clearAllNotifications() {
        String url = ApiConfig.BASE_URL + "notifications.php";

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        Toast.makeText(this, json.optString("message", "Cleared"), Toast.LENGTH_SHORT).show();
                        loadNotifications();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                },
                error -> Toast.makeText(this, "Failed", Toast.LENGTH_SHORT).show()
        ) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "clear_all");
                params.put("user_id", String.valueOf(sessionManager.getUserId()));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void deleteSelected() {
        String ids = adapter.getSelectedIdsAsString();
        if (ids.isEmpty()) {
            Toast.makeText(this, "No notifications selected", Toast.LENGTH_SHORT).show();
            return;
        }

        String url = ApiConfig.BASE_URL + "notifications.php";

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        Toast.makeText(this, json.optString("message", "Deleted"), Toast.LENGTH_SHORT).show();
                        exitSelectionMode();
                        loadNotifications();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                },
                error -> Toast.makeText(this, "Failed to delete", Toast.LENGTH_SHORT).show()
        ) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "delete_selected");
                params.put("user_id", String.valueOf(sessionManager.getUserId()));
                params.put("ids", ids);
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}
