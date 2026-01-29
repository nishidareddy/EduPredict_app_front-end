package com.SIMATS.myapplication;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;


import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Course Detail Activity - View course details, students, risk summary
 */
public class CourseDetailActivity extends AppCompatActivity {

    private static final String TAG = "CourseDetail";

    private ImageView btnBack;
    private ImageView btnExecuteAction;
    private android.widget.Spinner spinnerFilter, spinnerAction, spinnerCounsellingFilter;
    private TextView tvCourseCode, tvCourseName, tvDuration, tvTotalStudents;
    private TextView tvSafeCount, tvLowRiskCount, tvHighRiskCount;
    private TextView tabOverview, tabStudents, tabUpload, tabCounselling;
    private ScrollView overviewContent, studentsContent, counsellingContent, reportsContent, uploadContent;
    private LinearLayout allStudentsList, highRiskStudentsList;
    private EditText etSearchStudents;
    private ProgressBar progressOverview, progressStudents, progressCounselling;
    private TextView tvNoCounselling;
    private LinearLayout btnCourseSummary, btnAtRiskReport, btnCounsellingReport;
    // Counselling tab UI elements
    private EditText etCounsellingSearch;
    private ImageView btnCounsellingMenu;
    private LinearLayout layoutCounsellingSelectionActions;
    private Button btnCancelSelection, btnDeleteSelected;
    private boolean counsellingSelectionMode = false;
    private List<String> selectedCounsellingSessions = new ArrayList<>();
    private List<JSONObject> allCounsellingSessions = new ArrayList<>();
    private Button btnCreateGroups;
    
    // Upload UI
    private Button btnUploadStudents, btnUploadAttendance, btnUploadMarks, btnUploadAttempts, btnUploadFee;
    private Button btnProcess;
    private TextView tvStudentsStatus, tvAttendanceStatus, tvMarksStatus, tvAttemptsStatus, tvFeeStatus;
    private ProgressBar progressUpload;
    private String currentUploadType = "";
    private Uri studentsUri, attendanceUri, marksUri, attemptsUri, feeUri;
    private ActivityResultLauncher<Intent> filePickerLauncher;
    
    // Trend views
    private TextView tabTrendAttendance, tabTrendMarks;
    private LinearLayout trendAttendanceContent, trendMarksContent;
    private TextView tvAvgAttendance, tvAttendanceTrend, tvAttendanceDetail;
    private TextView tvAvgMarks, tvMarksTrend, tvMarksDetail;
    private TextView tvAlertCount, tvNoAlerts, tvNoTrends;
    private LinearLayout alertsContainer;
    
    // Students Tab Stats Card
    private TextView tvStudentsTabDuration, tvStudentsTabCount;
    private TextView tvStudentsTabSafe, tvStudentsTabLowRisk, tvStudentsTabHighRisk;

    private int courseId;
    private String courseCode, courseName, startDate, endDate;
    private List<JSONObject> allStudents = new ArrayList<>();
    private String currentFilter = "ALL"; // ALL, SAFE, LOW, MEDIUM, HIGH
    private SessionManager sessionManager;
    private List<JSONObject> currentDisplayedStudents = new ArrayList<>(); // Trace currently visible students for batch actions

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_course_detail);

        // Get course data from intent
        courseId = getIntent().getIntExtra("course_id", 0);
        courseCode = getIntent().getStringExtra("course_code");
        courseName = getIntent().getStringExtra("course_name");
        startDate = getIntent().getStringExtra("start_date");
        endDate = getIntent().getStringExtra("end_date");

        sessionManager = new SessionManager(this);

        initViews();
        setupHeader();
        setupTabs();
        setupSearch();
        setupFilePicker();
        setupUploadListeners();
        loadCourseStudents();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvCourseCode = findViewById(R.id.tvCourseCode);
        tvCourseName = findViewById(R.id.tvCourseName);
        tvDuration = findViewById(R.id.tvDuration);
        tvTotalStudents = findViewById(R.id.tvTotalStudents);
        tvSafeCount = findViewById(R.id.tvSafeCount);
        tvLowRiskCount = findViewById(R.id.tvLowRiskCount);
        tvHighRiskCount = findViewById(R.id.tvHighRiskCount);
        
        spinnerFilter = findViewById(R.id.spinnerFilter);
        spinnerAction = findViewById(R.id.spinnerAction);
        btnExecuteAction = findViewById(R.id.btnExecuteAction);
        tabOverview = findViewById(R.id.tabOverview);
        tabStudents = findViewById(R.id.tabStudents);
        tabUpload = findViewById(R.id.tabUpload);
        tabCounselling = findViewById(R.id.tabCounselling);
        overviewContent = findViewById(R.id.overviewContent);
        studentsContent = findViewById(R.id.studentsContent);
        uploadContent = findViewById(R.id.uploadContent);
        counsellingContent = findViewById(R.id.counsellingContent);
        reportsContent = findViewById(R.id.reportsContent);
        allStudentsList = findViewById(R.id.allStudentsList);
        highRiskStudentsList = findViewById(R.id.highRiskStudentsList);
        etSearchStudents = findViewById(R.id.etSearchStudents);
        progressOverview = findViewById(R.id.progressOverview);
        progressStudents = findViewById(R.id.progressStudents);
        progressCounselling = findViewById(R.id.progressCounselling);
        tvNoCounselling = findViewById(R.id.tvNoCounselling);
        btnCourseSummary = findViewById(R.id.btnCourseSummary);
        btnAtRiskReport = findViewById(R.id.btnAtRiskReport);
        btnCounsellingReport = findViewById(R.id.btnCounsellingReport);
        btnCreateGroups = findViewById(R.id.btnCreateGroups);
        
        // Upload UI
        btnUploadStudents = findViewById(R.id.btnUploadStudents);
        btnUploadAttendance = findViewById(R.id.btnUploadAttendance);
        btnUploadMarks = findViewById(R.id.btnUploadMarks);
        btnUploadAttempts = findViewById(R.id.btnUploadAttempts);
        btnUploadFee = findViewById(R.id.btnUploadFee);
        btnProcess = findViewById(R.id.btnProcess);
        tvStudentsStatus = findViewById(R.id.tvStudentsStatus);
        tvAttendanceStatus = findViewById(R.id.tvAttendanceStatus);
        tvMarksStatus = findViewById(R.id.tvMarksStatus);
        tvAttemptsStatus = findViewById(R.id.tvAttemptsStatus);
        tvFeeStatus = findViewById(R.id.tvFeeStatus);
        progressUpload = findViewById(R.id.progressUpload);
        
        // Trend views
        tabTrendAttendance = findViewById(R.id.tabTrendAttendance);
        tabTrendMarks = findViewById(R.id.tabTrendMarks);
        trendAttendanceContent = findViewById(R.id.trendAttendanceContent);
        trendMarksContent = findViewById(R.id.trendMarksContent);
        tvAvgAttendance = findViewById(R.id.tvAvgAttendance);
        tvAttendanceTrend = findViewById(R.id.tvAttendanceTrend);
        tvAttendanceDetail = findViewById(R.id.tvAttendanceDetail);
        tvAvgMarks = findViewById(R.id.tvAvgMarks);
        tvMarksTrend = findViewById(R.id.tvMarksTrend);
        tvMarksDetail = findViewById(R.id.tvMarksDetail);
        tvAlertCount = findViewById(R.id.tvAlertCount);
        tvNoAlerts = findViewById(R.id.tvNoAlerts);
        tvAlertCount = findViewById(R.id.tvAlertCount);
        tvNoAlerts = findViewById(R.id.tvNoAlerts);
        alertsContainer = findViewById(R.id.alertsContainer);
        
        tvNoTrends = findViewById(R.id.tvNoTrends); // Added binding
        
        // Students Tab Stats Card
        tvStudentsTabDuration = findViewById(R.id.tvStudentsTabDuration);
        tvStudentsTabCount = findViewById(R.id.tvStudentsTabCount);
        tvStudentsTabSafe = findViewById(R.id.tvStudentsTabSafe);
        tvStudentsTabLowRisk = findViewById(R.id.tvStudentsTabLowRisk);
        tvStudentsTabHighRisk = findViewById(R.id.tvStudentsTabHighRisk);
        
        // Counselling tab UI elements
        etCounsellingSearch = findViewById(R.id.etCounsellingSearch);
        btnCounsellingMenu = findViewById(R.id.btnCounsellingMenu);
        layoutCounsellingSelectionActions = findViewById(R.id.layoutCounsellingSelectionActions);
        btnCancelSelection = findViewById(R.id.btnCancelSelection);
        btnDeleteSelected = findViewById(R.id.btnDeleteSelected);
        spinnerCounsellingFilter = findViewById(R.id.spinnerCounsellingFilter);
        
        // Notification icon
        ImageView iconNotification = findViewById(R.id.iconNotification);
        TextView tvNotificationBadge = findViewById(R.id.tvNotificationBadge);
        
        // Trend toggle handlers
        if (tabTrendAttendance != null) {
            tabTrendAttendance.setOnClickListener(v -> showTrendTab(true));
        }
        if (tabTrendMarks != null) {
            tabTrendMarks.setOnClickListener(v -> showTrendTab(false));
        }

        btnBack.setOnClickListener(v -> finish());
        
        // Notification icon click - open NotificationsActivity with course filter
        if (iconNotification != null) {
            iconNotification.setOnClickListener(v -> {
                Intent intent = new Intent(this, NotificationsActivity.class);
                intent.putExtra("course_id", courseId);
                startActivity(intent);
            });
        }
        
        // Setup Counselling tab handlers
        setupCounsellingTab();
        setupCounsellingFilter();
        
        // Setup Spinners logic
        setupSpinners();
        
        // Reset filter when clicking counts in overview
        tvSafeCount.setOnClickListener(v -> {
            selectTab(1); // Switch to Students tab
            if (spinnerFilter != null) spinnerFilter.setSelection(1); // Index 1 = SAFE
        });
        tvLowRiskCount.setOnClickListener(v -> {
            selectTab(1);
            if (spinnerFilter != null) spinnerFilter.setSelection(2); // Index 2 = LOW
        });
        tvHighRiskCount.setOnClickListener(v -> {
            selectTab(1);
            if (spinnerFilter != null) spinnerFilter.setSelection(3); // Index 3 = HIGH
        });
        
        // Create Groups button
        if (btnCreateGroups != null) {
            btnCreateGroups.setOnClickListener(v -> showCreateGroupsDialog());
        }
    }

    private void setupSpinners() {
        // Setup Filter Spinner
        String[] filterOptions = {"All Students", "Safe", "Medium Risk", "High Risk"};
        android.widget.ArrayAdapter<String> filterAdapter = new android.widget.ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, filterOptions);
        filterAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spinnerFilter != null) {
            spinnerFilter.setAdapter(filterAdapter);

            spinnerFilter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                    switch (position) {
                        case 0: applyFilter("ALL"); break;
                        case 1: applyFilter("SAFE"); break;
                        case 2: applyFilter("MEDIUM"); break;
                        case 3: applyFilter("HIGH"); break;
                    }
                }
                @Override
                public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            });
        }

        // Setup Action Spinner
        String[] actionOptions = {"Select Action", "Send to Counselling", "Notify Parents"};
        android.widget.ArrayAdapter<String> actionAdapter = new android.widget.ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, actionOptions);
        actionAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spinnerAction != null) {
            spinnerAction.setAdapter(actionAdapter);
            spinnerAction.setEnabled(true);
            
            spinnerAction.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                    if (btnExecuteAction != null) {
                        btnExecuteAction.setEnabled(position > 0);
                        btnExecuteAction.setAlpha(position > 0 ? 1.0f : 0.5f);
                    }
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            });
        }
        
        // Execute Action Button
        if (btnExecuteAction != null) {
            btnExecuteAction.setOnClickListener(v -> {
                int position = spinnerAction.getSelectedItemPosition();
                if (position <= 0) return;
                
                String action = position == 1 ? "send_all_counselling" : "notify_all_parents";
                String actionName = position == 1 ? "Send Counselling" : "Notify Parents";
                
                if (currentDisplayedStudents.isEmpty()) {
                    Toast.makeText(this, "No students to process", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                new android.app.AlertDialog.Builder(this)
                    .setTitle(actionName)
                    .setMessage("Perform action for " + currentDisplayedStudents.size() + " visible students?")
                    .setPositiveButton("Yes", (d, w) -> {
                        List<String> ids = new ArrayList<>();
                        for (JSONObject s : currentDisplayedStudents) {
                            ids.add(String.valueOf(s.optInt("student_id")));
                        }
                        executeBatchAction(action, ids);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            });
        }
    }

    private void setupHeader() {
        tvCourseCode.setText(courseCode != null ? courseCode : "");
        tvCourseName.setText(courseName != null ? courseName : "");
        tvDuration.setText("Duration: " + (startDate != null ? startDate : "") + " to " + (endDate != null ? endDate : ""));
    }

    private void setupTabs() {
        tabOverview.setOnClickListener(v -> selectTab(0));
        tabStudents.setOnClickListener(v -> selectTab(1));
        tabUpload.setOnClickListener(v -> selectTab(2)); // Show inline upload content
        
        // Find Reports tab if exists
        TextView tabReports = findViewById(R.id.tabReports);
        if (tabReports != null) {
            tabReports.setOnClickListener(v -> selectTab(4));
        }
        
        tabCounselling.setOnClickListener(v -> selectTab(3));
        
        // Setup report buttons
        setupReportButtons();
        
        // Check if coming from CSV Upload with selected tab
        int selectedTab = getIntent().getIntExtra("selected_tab", 0);
        selectTab(selectedTab);
    }

    private void setupReportButtons() {
        if (btnCourseSummary != null) {
            btnCourseSummary.setOnClickListener(v -> {
                downloadReport("course_summary");
            });
        }
        if (btnAtRiskReport != null) {
            btnAtRiskReport.setOnClickListener(v -> {
                downloadReport("at_risk");
            });
        }
        if (btnCounsellingReport != null) {
            btnCounsellingReport.setOnClickListener(v -> {
                downloadReport("counselling");
            });
        }
    }

    private void downloadReport(String type) {
        String url = ApiConfig.REPORTS + "?format=csv&type=" + type + "&course_id=" + courseId;
        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(browserIntent);
            Toast.makeText(this, "Downloading Report...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not open browser to download report", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    private void navigateToCsvUpload() {
        Intent intent = new Intent(this, csv_upload.class);
        intent.putExtra("course_id", courseId);
        intent.putExtra("course_code", courseCode);
        intent.putExtra("course_name", courseName);
        intent.putExtra("start_date", startDate);
        intent.putExtra("end_date", endDate);
        startActivity(intent);
    }

    private void selectTab(int index) {
        // Reset all tabs
        tabOverview.setTextColor(getResources().getColor(android.R.color.darker_gray));
        tabStudents.setTextColor(getResources().getColor(android.R.color.darker_gray));
        tabUpload.setTextColor(getResources().getColor(android.R.color.darker_gray));
        tabCounselling.setTextColor(getResources().getColor(android.R.color.darker_gray));
        
        TextView tabReports = findViewById(R.id.tabReports);
        if (tabReports != null) {
            tabReports.setTextColor(getResources().getColor(android.R.color.darker_gray));
        }

        overviewContent.setVisibility(View.GONE);
        studentsContent.setVisibility(View.GONE);
        uploadContent.setVisibility(View.GONE);
        counsellingContent.setVisibility(View.GONE);
        if (reportsContent != null) reportsContent.setVisibility(View.GONE);

        switch (index) {
            case 0:
                tabOverview.setTextColor(0xFF1E88E5);
                overviewContent.setVisibility(View.VISIBLE);
                break;
            case 1:
                tabStudents.setTextColor(0xFF1E88E5);
                studentsContent.setVisibility(View.VISIBLE);
                break;
            case 2:
                tabUpload.setTextColor(0xFF1E88E5);
                uploadContent.setVisibility(View.VISIBLE);
                break;
            case 3:
                tabCounselling.setTextColor(0xFF1E88E5);
                counsellingContent.setVisibility(View.VISIBLE);
                loadCounsellingSessions();
                break;
            case 4:
                if (tabReports != null) tabReports.setTextColor(0xFF1E88E5);
                if (reportsContent != null) reportsContent.setVisibility(View.VISIBLE);
                break;
        }
    }

    private void loadCounsellingSessions() {
        if (progressCounselling != null) progressCounselling.setVisibility(View.VISIBLE);
        if (tvNoCounselling != null) tvNoCounselling.setVisibility(View.GONE);
        if (highRiskStudentsList != null) highRiskStudentsList.removeAllViews();

        String url = ApiConfig.FACULTY_COUNSELLING + "?course_id=" + courseId;

        StringRequest request = new StringRequest(Request.Method.GET, url,
                response -> {
                    if (progressCounselling != null) progressCounselling.setVisibility(View.GONE);
                    Log.d(TAG, "Counselling Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");
                            JSONArray sessions = data.optJSONArray("sessions");

                            if (sessions == null || sessions.length() == 0) {
                                allCounsellingSessions.clear();
                                if (tvNoCounselling != null) tvNoCounselling.setVisibility(View.VISIBLE);
                                return;
                            }

                            // Save all sessions for filtering
                            allCounsellingSessions.clear();
                            for (int i = 0; i < sessions.length(); i++) {
                                allCounsellingSessions.add(sessions.getJSONObject(i));
                            }

                            filterCounsellingSessions(etCounsellingSearch != null ? etCounsellingSearch.getText().toString() : "");
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                    }
                },
                error -> {
                    if (progressCounselling != null) progressCounselling.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to load counselling data", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void displayCounsellingSessions(JSONArray sessions) throws JSONException {
        if (highRiskStudentsList == null) return;
        highRiskStudentsList.removeAllViews();
        
        LayoutInflater inflater = LayoutInflater.from(this);
        
        for (int i = 0; i < sessions.length(); i++) {
            JSONObject session = sessions.getJSONObject(i);
            View item = inflater.inflate(R.layout.item_counselling_student, highRiskStudentsList, false);
            
            TextView tvName = item.findViewById(R.id.tvStudentName);
            TextView tvMentor = item.findViewById(R.id.tvMentorInfo);
            TextView tvStatus = item.findViewById(R.id.tvStatus);
            LinearLayout layoutDateTime = item.findViewById(R.id.layoutDateTime);
            TextView tvDate = item.findViewById(R.id.tvDate);
            TextView tvTime = item.findViewById(R.id.tvTime);
            TextView tvRejectionReason = item.findViewById(R.id.tvRejectionReason);
            


            tvName.setText(session.optString("student_name", "Unknown"));
            tvMentor.setText("Mentor: " + session.optString("mentor_name", "Not Assigned"));
            
            // Get display_status from API response (new format)
            String displayStatus = session.optString("display_status", "");
            String statusReason = session.optString("status_reason", "");
            String statusColor = session.optString("status_color", "gray");
            String scheduledDate = session.optString("scheduled_date", "");
            String scheduledTime = session.optString("scheduled_time", "");
            
            // Default visibility
            layoutDateTime.setVisibility(View.GONE);
            tvRejectionReason.setVisibility(View.GONE);
            
            // Handle different display statuses
            if (displayStatus.startsWith("Invalid mentor id-")) {
                // Invalid mentor ID case
                tvStatus.setText(displayStatus);
                tvStatus.setBackgroundResource(R.drawable.bg_status_rejected);
                tvRejectionReason.setVisibility(View.VISIBLE);
                tvRejectionReason.setText(statusReason);
            } else if ("Inactive".equals(displayStatus)) {
                // Inactive mentor case
                tvStatus.setText("Inactive");
                tvStatus.setBackgroundResource(R.drawable.bg_status_rejected);
                tvRejectionReason.setVisibility(View.VISIBLE);
                tvRejectionReason.setText(statusReason);
            } else if ("Not Sent".equals(displayStatus)) {
                // Not sent case
                tvStatus.setText("Not Sent");
                tvStatus.setBackgroundResource(R.drawable.bg_status_pending);
                if (!statusReason.isEmpty()) {
                    tvRejectionReason.setVisibility(View.VISIBLE);
                    tvRejectionReason.setText(statusReason);
                }
            } else if ("Sent".equals(displayStatus)) {
                // Sent but waiting for mentor response
                tvStatus.setText("Sent");
                tvStatus.setBackgroundResource(R.drawable.bg_status_blue);
                if (!statusReason.isEmpty()) {
                    tvRejectionReason.setVisibility(View.VISIBLE);
                    tvRejectionReason.setText(statusReason);
                }
            } else if ("Accepted".equals(displayStatus)) {
                // Mentor accepted and provided date/time
                tvStatus.setText("Accepted");
                tvStatus.setBackgroundResource(R.drawable.bg_status_approved);
                layoutDateTime.setVisibility(View.VISIBLE);
                tvDate.setText("Date: " + scheduledDate);
                tvTime.setText("Time: " + scheduledTime);
            } else if ("Completed".equals(displayStatus)) {
                // Counselling completed
                tvStatus.setText("Completed");
                tvStatus.setBackgroundResource(R.drawable.bg_status_approved);
                if (!scheduledDate.isEmpty()) {
                    layoutDateTime.setVisibility(View.VISIBLE);
                    tvDate.setText("Date: " + scheduledDate);
                    tvTime.setText("Time: " + scheduledTime);
                }
            } else if ("Rejected".equals(displayStatus)) {
                // Mentor rejected
                tvStatus.setText("Rejected");
                tvStatus.setBackgroundResource(R.drawable.bg_status_rejected);
                if (!statusReason.isEmpty()) {
                    tvRejectionReason.setVisibility(View.VISIBLE);
                    tvRejectionReason.setText("Reason: " + statusReason);
                }
            } else {
                // Fallback - use the display status as-is
                tvStatus.setText(displayStatus.isEmpty() ? "Unknown" : displayStatus);
                tvStatus.setBackgroundResource(R.drawable.bg_status_pending);
            }
            
            // 3-Dot Menu Logic
            ImageView btnAction = item.findViewById(R.id.btnCounsellingAction);
            if (btnAction != null) {
                if (!counsellingSelectionMode) {
                    btnAction.setVisibility(View.VISIBLE);
                    btnAction.setOnClickListener(v -> showCounsellingItemMenu(v, session));
                } else {
                    btnAction.setVisibility(View.GONE);
                }
            }
            
            // Selection Mode Logic
            CheckBox cbSelect = item.findViewById(R.id.cbSelect);
            if (counsellingSelectionMode) {
                cbSelect.setVisibility(View.VISIBLE);
                
                // Selection Logic via Student ID (Universal Key)
                // "Not Sent" items have no session_id, but have student_id.
                // We use student_id to track selection.
                String studentIdStr = String.valueOf(session.optInt("student_id", 0));
                
                // Only allow selecting valid students
                if (!studentIdStr.equals("0")) {
                     item.setOnClickListener(v -> {
                        if (selectedCounsellingSessions.contains(studentIdStr)) {
                            selectedCounsellingSessions.remove(studentIdStr);
                            cbSelect.setChecked(false);
                            item.setBackgroundColor(0xFFFFFFFF);
                        } else {
                            selectedCounsellingSessions.add(studentIdStr);
                            cbSelect.setChecked(true);
                            item.setBackgroundColor(0xFFE3F2FD);
                        }
                        updateSelectionButton();
                    });
                    
                    boolean isSelected = selectedCounsellingSessions.contains(studentIdStr);
                    cbSelect.setChecked(isSelected);
                    item.setBackgroundColor(isSelected ? 0xFFE3F2FD : 0xFFFFFFFF);
                } else {
                    item.setOnClickListener(v -> Toast.makeText(this, "Invalid student ID", Toast.LENGTH_SHORT).show());
                }
                
            } else {
                cbSelect.setVisibility(View.GONE);
                item.setBackgroundColor(0xFFFFFFFF);
                // Normal click listener (if any)? 
                // Previously 3-dot does actions.
                // Row click could open details?
                item.setOnClickListener(null); 
            }
            
            highRiskStudentsList.addView(item);
        }
    }

    private void showCounsellingItemMenu(View anchor, final JSONObject session) {
        PopupMenu popup = new PopupMenu(this, anchor);
        
        popup.getMenu().add(0, 1, 0, "View Details");
        
        // Add "Send to Counselling" if not already sent
        String displayStatus = session.optString("display_status", "");
        if ("Not Sent".equals(displayStatus) || displayStatus.isEmpty()) {
            popup.getMenu().add(0, 2, 1, "Send to Counselling");
        }

        // Add "Resend to Counselling" option
        popup.getMenu().add(0, 3, 2, "Resend to Counselling");
        
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 1) {
                showCounsellingDetails(session); 
                return true;
            } else if (id == 2) {
                int studentId = session.optInt("student_id", 0);
                String name = session.optString("student_name", "Unknown");
                if (studentId > 0) {
                    performStudentAction("send_counselling", studentId, name);
                }
                return true;
            } else if (id == 3) {
                int studentId = session.optInt("student_id", 0);
                String studentName = session.optString("student_name", "Unknown");
                showResendCounsellingDialog(studentId, studentName);
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showCounsellingDetails(JSONObject session) {
        String name = session.optString("student_name", "Unknown");
        String mentor = session.optString("mentor_name", "Not Assigned");
        
        // Try display_status first, then fall back to status field
        String status = session.optString("display_status", "");
        if (status.isEmpty()) {
            status = session.optString("status", "Unknown");
            // Capitalize first letter
            if (!status.isEmpty()) {
                status = status.substring(0, 1).toUpperCase() + status.substring(1);
            }
        }
        
        String reason = session.optString("status_reason", "");
        if (reason.isEmpty()) {
            reason = session.optString("request_reason", "");
        }
        if (reason.isEmpty()) {
            reason = session.optString("risk_reason", "None");
        }
        
        String sentAt = session.optString("sent_at", "-");
        String acceptedAt = session.optString("accepted_at", "-");
        String completedAt = session.optString("completed_at", "-");
        String createdAt = session.optString("created_at", "-");
        
        StringBuilder details = new StringBuilder();
        details.append("Student: ").append(name).append("\n");
        details.append("Mentor: ").append(mentor).append("\n");
        details.append("Status: ").append(status).append("\n");
        
        if (!reason.isEmpty() && !"None".equals(reason)) {
            details.append("Reason: ").append(reason).append("\n");
        }
        
        details.append("\nTimestamps:\n");
        details.append("Created: ").append(createdAt).append("\n");
        if (!"-".equals(sentAt)) details.append("Sent: ").append(sentAt).append("\n");
        if (!"-".equals(acceptedAt)) details.append("Accepted: ").append(acceptedAt).append("\n");
        if (!"-".equals(completedAt)) details.append("Completed: ").append(completedAt);
        
        new android.app.AlertDialog.Builder(this)
            .setTitle("Counselling Details")
            .setMessage(details.toString().trim())
            .setPositiveButton("Close", null)
            .show();
    }

    private void cancelCounsellingRequest(int studentId) {
        String url = ApiConfig.BASE_URL + "cancel_counselling.php";
        StringRequest request = new StringRequest(Request.Method.POST, url,
            response -> {
                Log.d(TAG, "Cancel Response: " + response);
                Toast.makeText(this, "Request Cancelled", Toast.LENGTH_SHORT).show();
                loadCounsellingSessions(); // Refresh list
            },
            error -> {
                Log.e(TAG, "Cancel Error: " + error.getMessage());
                Toast.makeText(this, "Failed to cancel request", Toast.LENGTH_SHORT).show();
            }
        ) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("student_id", String.valueOf(studentId));
                // Optional: pass faculty_id if needed by backend
                return params;
            }
        };
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void setupSearch() {
        TextWatcher studentsWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterAllStudents(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        if (etSearchStudents != null) {
            etSearchStudents.addTextChangedListener(studentsWatcher);
        }
    }

    private void setupCounsellingTab() {
        // Counselling search functionality
        if (etCounsellingSearch != null) {
            etCounsellingSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterCounsellingSessions(s.toString());
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        // 3-dot menu button
        if (btnCounsellingMenu != null) {
            btnCounsellingMenu.setOnClickListener(v -> showCounsellingMenu(v));
        }

        // Cancel selection button
        if (btnCancelSelection != null) {
            btnCancelSelection.setOnClickListener(v -> {
                counsellingSelectionMode = false;
                selectedCounsellingSessions.clear();
                if (layoutCounsellingSelectionActions != null) {
                    layoutCounsellingSelectionActions.setVisibility(View.GONE);
                }
                loadCounsellingSessions(); // Reload to remove selection UI
            });
        }

        // Delete selected button
        if (btnDeleteSelected != null) {
            btnDeleteSelected.setOnClickListener(v -> {
                if (selectedCounsellingSessions.isEmpty()) {
                    Toast.makeText(this, "No sessions selected", Toast.LENGTH_SHORT).show();
                    return;
                }
                new android.app.AlertDialog.Builder(this)
                    .setTitle("Delete Selected")
                    .setMessage("Delete " + selectedCounsellingSessions.size() + " counselling session(s)? This will remove them from the list.")
                    .setPositiveButton("Delete", (d, w) -> deleteSelectedSessions())
                    .setNegativeButton("Cancel", null)
                    .show();
            });
        }
    }

    private void showCounsellingMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Resend to Counselling");
        popup.getMenu().add(0, 2, 1, "Clear Completed Sessions");
        popup.getMenu().add(0, 3, 2, "Clear Rejected Sessions");
        
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: // Resend to Counselling
                    // This would need student context - implement where student cards have 3-dot menus
                    Toast.makeText(this, "Please use resend option on individual student cards", Toast.LENGTH_SHORT).show();
                    return true;
                case 2: // Clear Completed
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("Clear Completed Sessions")
                        .setMessage("Delete all completed counselling sessions from history? This cannot be undone.")
                        .setPositiveButton("Clear Completed Sessions", (d, w) -> clearAllCounsellingSessions("completed"))
                        .setNegativeButton("Cancel", null)
                        .show();
                    return true;
                case 3: // Clear Rejected
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("Clear Rejected Sessions")
                        .setMessage("Delete all rejected counselling sessions from history? This cannot be undone.")
                        .setPositiveButton("Clear Rejected Sessions", (d, w) -> clearAllCounsellingSessions("rejected"))
                        .setNegativeButton("Cancel", null)
                        .show();
                    return true;
            }
            return false;
        });
        popup.show();
    }

    private void filterCounsellingSessions(String query) {
        if (highRiskStudentsList == null) return;
        highRiskStudentsList.removeAllViews();

        String statusFilter = "All";
        if (spinnerCounsellingFilter != null) {
            statusFilter = spinnerCounsellingFilter.getSelectedItem().toString();
        }

        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject session : allCounsellingSessions) {
            String name = session.optString("student_name", "").toLowerCase();
            String regNo = session.optString("reg_no", "").toLowerCase();
            String status = session.optString("display_status", "");

            // 1. Search Query Check
            boolean matchesSearch = query.isEmpty() || 
                name.contains(query.toLowerCase()) || 
                regNo.contains(query.toLowerCase());

            // 2. Status Filter Check
            boolean matchesStatus = "All".equals(statusFilter) || 
                statusFilter.equalsIgnoreCase(status);
            
            // Special case: "Accepted" should also match "Scheduled" sessions
            if ("Accepted".equalsIgnoreCase(statusFilter) && "Scheduled".equalsIgnoreCase(status)) {
                matchesStatus = true;
            }

            if (matchesSearch && matchesStatus) {
                filtered.add(session);
            }
        }

        try {
            displayCounsellingSessions(new JSONArray(filtered.toString()));
            
            // Show/Hide No Results text
            if (filtered.isEmpty()) {
                if (tvNoCounselling != null) {
                    tvNoCounselling.setText(allCounsellingSessions.isEmpty() ? "No counselling sessions found" : "No results match your filters");
                    tvNoCounselling.setVisibility(View.VISIBLE);
                }
            } else {
                if (tvNoCounselling != null) tvNoCounselling.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error filtering", e);
        }
    }

    private void clearAllCounsellingSessions(String type) {
        String url = ApiConfig.BASE_URL + "clear_counselling.php";
        StringRequest request = new StringRequest(Request.Method.POST, url,
            response -> {
                // Clear UI selection state
                counsellingSelectionMode = false;
                selectedCounsellingSessions.clear();
                if (layoutCounsellingSelectionActions != null) {
                    layoutCounsellingSelectionActions.setVisibility(View.GONE);
                }
                
                String msg = "";
                if ("active".equals(type)) msg = "Active sessions cleared";
                else if ("completed".equals(type)) msg = "Completed sessions cleared";
                else if ("rejected".equals(type)) msg = "Rejected sessions cleared";
                else msg = "Sessions cleared";
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                loadCounsellingSessions(); // Reload to reflect changes
            },
            error -> Toast.makeText(this, "Failed to clear sessions", Toast.LENGTH_SHORT).show()
        ) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("course_id", String.valueOf(courseId));
                params.put("type", type);
                return params;
            }
        };
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void deleteSelectedSessions() {
        String url = ApiConfig.BASE_URL + "delete_counselling.php";
        StringRequest request = new StringRequest(Request.Method.POST, url,
            response -> {
                Toast.makeText(this, selectedCounsellingSessions.size() + " sessions deleted", Toast.LENGTH_SHORT).show();
                counsellingSelectionMode = false;
                selectedCounsellingSessions.clear();
                if (layoutCounsellingSelectionActions != null) {
                    layoutCounsellingSelectionActions.setVisibility(View.GONE);
                }
                loadCounsellingSessions();
            },
            error -> Toast.makeText(this, "Failed to delete sessions", Toast.LENGTH_SHORT).show()
        ) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                // Map student IDs back to Session IDs for deletion
                List<String> sessionIdsToDelete = new ArrayList<>();
                for (String studentId : selectedCounsellingSessions) {
                    for (JSONObject session : allCounsellingSessions) {
                        if (String.valueOf(session.optInt("student_id")).equals(studentId)) {
                            String sessId = session.optString("session_id", "");
                            if (!sessId.isEmpty() && !sessId.equals("0")) {
                                sessionIdsToDelete.add(sessId);
                            }
                            break;
                        }
                    }
                }
                params.put("session_ids", android.text.TextUtils.join(",", sessionIdsToDelete));
                return params;
            }
        };
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void loadCourseStudents() {
        progressOverview.setVisibility(View.VISIBLE);
        progressStudents.setVisibility(View.VISIBLE);

        String url = ApiConfig.COURSE_STUDENTS + "?course_id=" + courseId;

        StringRequest request = new StringRequest(Request.Method.GET, url,
                response -> {
                    progressOverview.setVisibility(View.GONE);
                    progressStudents.setVisibility(View.GONE);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");

                            // Update counts
                            int safeCount = data.optInt("safe_count", 0);
                            int lowCount = data.optInt("low_risk_count", 0);
                            int medCount = data.optInt("medium_risk_count", 0);
                            int highCount = data.optInt("high_risk_count", 0);
                            int total = data.optInt("total_students", 0);

                            tvTotalStudents.setText("Total Students: " + total);
                            tvSafeCount.setText(safeCount + " Safe");
                            tvLowRiskCount.setText((lowCount + medCount) + " Medium Risk");
                            tvHighRiskCount.setText(highCount + " High Risk");
                            
                            // Update Students Tab Stats Card
                            if (tvStudentsTabDuration != null) {
                                tvStudentsTabDuration.setText("Duration: " + (startDate != null ? startDate : "--") + " to " + (endDate != null ? endDate : "--"));
                            }
                            if (tvStudentsTabCount != null) {
                                tvStudentsTabCount.setText("Total Students: " + total);
                            }
                            if (tvStudentsTabSafe != null) {
                                tvStudentsTabSafe.setText(safeCount + " Safe");
                            }
                            if (tvStudentsTabLowRisk != null) {
                                tvStudentsTabLowRisk.setText((lowCount + medCount) + " Medium Risk");
                            }
                            if (tvStudentsTabHighRisk != null) {
                                tvStudentsTabHighRisk.setText(highCount + " High Risk");
                            }

                            // Parse students
                            JSONArray students = data.optJSONArray("students");
                            allStudents.clear();

                            if (students != null) {
                                // DEBUG: Check for duplicates in API response
                                java.util.Set<Integer> seenIds = new java.util.HashSet<>();
                                int duplicateCount = 0;
                                
                                for (int i = 0; i < students.length(); i++) {
                                    JSONObject student = students.getJSONObject(i);
                                    int studentId = student.optInt("student_id", -1);
                                    
                                    if (seenIds.contains(studentId)) {
                                        duplicateCount++;
                                        Log.w(TAG, "DUPLICATE in API response: student_id=" + studentId);
                                    } else {
                                        seenIds.add(studentId);
                                        allStudents.add(student);
                                    }
                                }
                                
                                if (duplicateCount > 0) {
                                    Log.w(TAG, "API returned " + duplicateCount + " duplicate students! Total: " + students.length() + ", Unique: " + allStudents.size());
                                    Toast.makeText(this, "Warning: " + duplicateCount + " duplicate students filtered", Toast.LENGTH_SHORT).show();
                                }
                            }

                            displayAllStudents(allStudents);
                            
                            // Update trends from API response
                            JSONObject trends = data.optJSONObject("trends");
                            if (trends != null) {
                                updateTrendsDisplay(trends);
                            }
                            
                            // Display alerts
                            JSONArray alerts = data.optJSONArray("alerts");
                            displayAlertsAsCards(alerts);
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                    }
                },
                error -> {
                    progressOverview.setVisibility(View.GONE);
                    progressStudents.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to load students", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void displayAllStudents(List<JSONObject> students) {
        allStudentsList.removeAllViews();
        currentDisplayedStudents = new ArrayList<>(students); // Update tracked list
        LayoutInflater inflater = LayoutInflater.from(this);

        for (JSONObject student : students) {
            View item = createStudentItem(inflater, student, allStudentsList);
            allStudentsList.addView(item);
        }
    }

    private View createStudentItem(LayoutInflater inflater, JSONObject student, LinearLayout parent) {
        View item = inflater.inflate(R.layout.item_student_risk, parent, false);

        TextView tvName = item.findViewById(R.id.tvStudentName);
        TextView tvId = item.findViewById(R.id.tvStudentId);
        TextView tvRisk = item.findViewById(R.id.tvRiskLevel);
        TextView tvCounselling = item.findViewById(R.id.tvCounsellingStatus);
        TextView tvAttendance = item.findViewById(R.id.tvAttendance);
        TextView tvMarks = item.findViewById(R.id.tvMarks);
        TextView tvAttendanceChange = item.findViewById(R.id.tvAttendanceChange);
        TextView tvMarksChange = item.findViewById(R.id.tvMarksChange);
        ImageView btnAction = item.findViewById(R.id.btnAction);

        String name = student.optString("name", "Unknown");
        String regNo = student.optString("reg_no", "");
        String riskLevel = student.optString("risk_level", "SAFE");
        String counsellingStatus = student.optString("counselling_status", "NOT_SENT");
        int attendance = student.optInt("attendance", 0);
        int marks = student.optInt("marks", 0);
        int studentId = student.optInt("student_id", 0);
        double attendanceChange = student.optDouble("attendance_change", 0);
        double marksChange = student.optDouble("marks_change", 0);
        String sentAt = student.optString("sent_at", "");
        String acceptedAt = student.optString("accepted_at", "");

        tvName.setText(name);
        tvId.setText("ID: " + regNo);
        
        if (tvAttendance != null) tvAttendance.setText("Att: " + attendance + "%");
        if (tvMarks != null) tvMarks.setText("Marks: " + marks + "%");
        
        // Display attendance change with arrow
        if (tvAttendanceChange != null) {
            if (attendanceChange > 0) {
                tvAttendanceChange.setText(" ↑" + String.format("%.0f", attendanceChange) + "%");
                tvAttendanceChange.setTextColor(0xFF2E7D32); // Green
            } else if (attendanceChange < 0) {
                tvAttendanceChange.setText(" ↓" + String.format("%.0f", Math.abs(attendanceChange)) + "%");
                tvAttendanceChange.setTextColor(0xFFC62828); // Red
            } else {
                tvAttendanceChange.setText("");
            }
        }
        
        // Display marks change with arrow
        if (tvMarksChange != null) {
            if (marksChange > 0) {
                tvMarksChange.setText(" ↑" + String.format("%.0f", marksChange) + "%");
                tvMarksChange.setTextColor(0xFF2E7D32); // Green
            } else if (marksChange < 0) {
                tvMarksChange.setText(" ↓" + String.format("%.0f", Math.abs(marksChange)) + "%");
                tvMarksChange.setTextColor(0xFFC62828); // Red
            } else {
                tvMarksChange.setText("");
            }
        }
        
        if (btnAction != null) {
            btnAction.setOnClickListener(v -> showStudentActionMenu(v, student));
        }
        switch (riskLevel) {
            case "HIGH":
                tvRisk.setText("High Risk");
                tvRisk.setTextColor(0xFFC62828);
                break;
            case "MEDIUM":
            case "LOW":
                tvRisk.setText("Medium Risk");
                tvRisk.setTextColor(0xFFF9A825); // Yellow/Orange
                break;
            default:
                tvRisk.setText("Safe");
                tvRisk.setTextColor(0xFF2E7D32);
        }

        // NEW Counselling Status Lifecycle (NOT_SENT → SENT → ACCEPTED → COMPLETED)
        tvCounselling.setVisibility(View.VISIBLE);
        switch (counsellingStatus.toUpperCase()) {
            case "NOT_SENT":
                tvCounselling.setText("Counselling: Not Sent");
                tvCounselling.setTextColor(0xFF757575); // Gray
                break;
            case "SENT":
                String sentInfo = sentAt.isEmpty() ? "" : " • " + sentAt;
                tvCounselling.setText("🟠 Counselling: Sent" + sentInfo);
                tvCounselling.setTextColor(0xFFE65100); // Orange
                break;
            case "ACCEPTED":
                String acceptInfo = acceptedAt.isEmpty() ? "" : " • " + acceptedAt;
                tvCounselling.setText("🔵 Counselling: Accepted" + acceptInfo);
                tvCounselling.setTextColor(0xFF1565C0); // Blue
                break;
            case "REJECTED":
                tvCounselling.setText("❌ Counselling: Rejected");
                tvCounselling.setTextColor(0xFFC62828); // Red
                break;
            case "COMPLETED":
                tvCounselling.setText("🟢 Counselling: Completed");
                tvCounselling.setTextColor(0xFF2E7D32); // Green
                break;
            case "FAILED":
            case "":
            case "NULL":
                // Map failed/null to Not Sent - never show "failed" to user
                tvCounselling.setText("Counselling: Not Sent");
                tvCounselling.setTextColor(0xFF757575); // Gray
                break;
            default:
                // For any unknown status, show as Not Sent
                tvCounselling.setText("Counselling: Not Sent");
                tvCounselling.setTextColor(0xFF757575); // Gray
        }

        return item;
    }

    private void filterAllStudents(String query) {
        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject student : allStudents) {
            String name = student.optString("name", "").toLowerCase();
            String regNo = student.optString("reg_no", "").toLowerCase();
            if (name.contains(query.toLowerCase()) || regNo.contains(query.toLowerCase())) {
                filtered.add(student);
            }
        }
        displayAllStudents(filtered);
    }

    private void showStudentActionMenu(View anchor, final JSONObject student) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "View Details");
        popup.getMenu().add(0, 2, 1, "Send to Counselling");
        popup.getMenu().add(0, 3, 2, "Notify Parent");

        popup.setOnMenuItemClickListener(item -> {
            int studentId = student.optInt("student_id", 0);
            String name = student.optString("name", "Unknown");
            
            switch (item.getItemId()) {
                case 1:
                    showStudentDetails(student);
                    return true;
                case 2:
                    performStudentAction("send_counselling", studentId, name);
                    return true;
                case 3:
                    performStudentAction("notify_parent", studentId, name);
                    return true;
            }
            return false;
        });

        popup.show();
    }

    private void showStudentDetails(JSONObject student) {
        StringBuilder details = new StringBuilder();
        details.append("Name: ").append(student.optString("name", "N/A")).append("\n");
        details.append("Reg No: ").append(student.optString("reg_no", "N/A")).append("\n");
        details.append("Risk Level: ").append(student.optString("risk_level", "SAFE")).append("\n");
        details.append("Attendance: ").append(student.optString("attendance", "0")).append("%\n");
        details.append("Marks: ").append(student.optString("marks", "0")).append("%\n");
        
        // Add more details if available in JSON
        if (student.has("email")) details.append("Email: ").append(student.optString("email")).append("\n");
        if (student.has("phone")) details.append("Phone: ").append(student.optString("phone")).append("\n");
        if (student.has("parent_name")) details.append("Parent: ").append(student.optString("parent_name")).append("\n");
        if (student.has("parent_phone")) details.append("Parent Phone: ").append(student.optString("parent_phone")).append("\n");

        new android.app.AlertDialog.Builder(this)
            .setTitle("Student Details")
            .setMessage(details.toString())
            .setPositiveButton("Close", null)
            .show();
    }

    private void performStudentAction(String action, int studentId, String studentName) {
        String url = ApiConfig.BASE_URL + "student_actions.php";

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    Log.d(TAG, "Action Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        String message = json.optString("message", "Action completed");
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                        
                        // Reload data if counselling was sent
                        if ("send_counselling".equals(action)) {
                            loadCourseStudents();
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Action completed", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    Log.e(TAG, "Action Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to perform action", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", action);
                params.put("student_id", String.valueOf(studentId));
                params.put("course_id", String.valueOf(courseId));
                params.put("faculty_id", String.valueOf(new com.SIMATS.myapplication.utils.SessionManager(CourseDetailActivity.this).getUserId()));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void applyFilter(String filter) {
        currentFilter = filter;
        
        List<JSONObject> filtered = new ArrayList<>();
        if ("ALL".equals(filter)) {
            filtered.addAll(allStudents);
        } else {
            for (JSONObject student : allStudents) {
                String riskLevel = student.optString("risk_level", "SAFE");
                if ("MEDIUM".equals(filter)) {
                    if ("MEDIUM".equals(riskLevel) || "LOW".equals(riskLevel)) {
                        filtered.add(student);
                    }
                } else if (filter.equals(riskLevel)) {
                    filtered.add(student);
                }
            }
        }
        
        displayAllStudents(filtered);
    }

    public void showBatchActionMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Notify All Parents (" + currentFilter + ")");
        popup.getMenu().add(0, 2, 1, "Send All to Counselling (" + currentFilter + ")");

        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    performBatchAction("notify_all_parents");
                    return true;
                case 2:
                    performBatchAction("send_all_counselling");
                    return true;
            }
            return false;
        });

        popup.show();
    }

    private void performBatchAction(String action) {
        String url = ApiConfig.BASE_URL + "batch_student_actions.php";

        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    Log.d(TAG, "Batch Action Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        String message = json.optString("message", "Action completed");
                        int sent = json.optJSONObject("data") != null ? json.getJSONObject("data").optInt("sent", 0) : 0;
                        int failed = json.optJSONObject("data") != null ? json.getJSONObject("data").optInt("failed", 0) : 0;
                        Toast.makeText(this, message + " (Sent: " + sent + ", Failed: " + failed + ")", Toast.LENGTH_LONG).show();
                        
                        loadCourseStudents();
                    } catch (Exception e) {
                        Toast.makeText(this, "Action completed", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    Log.e(TAG, "Batch Action Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to perform batch action", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", action);
                params.put("course_id", String.valueOf(courseId));
                params.put("faculty_id", String.valueOf(new com.SIMATS.myapplication.utils.SessionManager(CourseDetailActivity.this).getUserId()));
                if (!selectedCounsellingSessions.isEmpty()) {
                    params.put("student_ids", android.text.TextUtils.join(",", selectedCounsellingSessions));
                }
                params.put("filter", currentFilter.toLowerCase());
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }


    private void executeBatchAction(String action, List<String> ids) {
        String url = ApiConfig.BASE_URL + "batch_student_actions.php";
        
        StringRequest request = new StringRequest(Request.Method.POST, url,
                response -> {
                    Log.d(TAG, "Batch Action Response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        String message = json.optString("message", "Action completed");
                        int sent = json.optJSONObject("data") != null ? json.getJSONObject("data").optInt("sent", 0) : 0;
                        int failed = json.optJSONObject("data") != null ? json.getJSONObject("data").optInt("failed", 0) : 0;
                        Toast.makeText(this, message + " (Sent: " + sent + ", Failed: " + failed + ")", Toast.LENGTH_LONG).show();
                        loadCourseStudents();
                    } catch (Exception e) {
                        Toast.makeText(this, "Action completed", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> Toast.makeText(this, "Failed: " + error.getMessage(), Toast.LENGTH_SHORT).show()) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", action);
                params.put("course_id", String.valueOf(courseId));
                params.put("faculty_id", String.valueOf(new com.SIMATS.myapplication.utils.SessionManager(CourseDetailActivity.this).getUserId()));
                params.put("student_ids", android.text.TextUtils.join(",", ids));
                return params;
            }
        };
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void showTrendTab(boolean showAttendance) {
        if (trendAttendanceContent != null && trendMarksContent != null) {
            trendAttendanceContent.setVisibility(showAttendance ? View.VISIBLE : View.GONE);
            trendMarksContent.setVisibility(showAttendance ? View.GONE : View.VISIBLE);
        }
        
        if (tabTrendAttendance != null && tabTrendMarks != null) {
            tabTrendAttendance.setBackgroundColor(showAttendance ? 0xFF1E88E5 : 0x00000000);
            tabTrendAttendance.setTextColor(showAttendance ? 0xFFFFFFFF : 0xFF757575);
            tabTrendMarks.setBackgroundColor(showAttendance ? 0x00000000 : 0xFF1E88E5);
            tabTrendMarks.setTextColor(showAttendance ? 0xFF757575 : 0xFFFFFFFF);
        }
    }

    private void updateTrendsDisplay(JSONObject trends) {
        try {
            boolean hasAnalysis = trends.optBoolean("has_analysis", false);
            boolean hasComparison = trends.optBoolean("has_comparison", false);
            
            // Handle Empty State (No Analysis)
            if (!hasAnalysis) {
                if (tvNoTrends != null) {
                    tvNoTrends.setText("Class trends will be available after data is processed");
                    tvNoTrends.setVisibility(View.VISIBLE);
                }
                if (trendAttendanceContent != null) trendAttendanceContent.setVisibility(View.GONE);
                if (trendMarksContent != null) trendMarksContent.setVisibility(View.GONE);
                return;
            }
            
            // Has analysis - show trends
            if (tvNoTrends != null) tvNoTrends.setVisibility(View.GONE);
            if (tabTrendAttendance != null) tabTrendAttendance.setVisibility(View.VISIBLE);
            if (tabTrendMarks != null) tabTrendMarks.setVisibility(View.VISIBLE);
            
            // Show default tab content (Attendance first)
            boolean showingAttendance = tabTrendAttendance != null && tabTrendAttendance.getCurrentTextColor() == 0xFFFFFFFF;
            if (trendAttendanceContent != null) trendAttendanceContent.setVisibility(showingAttendance ? View.VISIBLE : View.GONE);
            if (trendMarksContent != null) trendMarksContent.setVisibility(showingAttendance ? View.GONE : View.VISIBLE);

            // ===== ATTENDANCE TRENDS =====
            double avgAttendance = trends.optDouble("avg_attendance", 0);
            double attendanceChange = trends.optDouble("attendance_change", 0);
            int belowAttThreshold = trends.optInt("below_attendance_threshold", 0);
            int attImproved = trends.optInt("attendance_improved_count", 0);
            int attDeclined = trends.optInt("attendance_declined_count", 0);
            
            if (tvAvgAttendance != null) {
                tvAvgAttendance.setText((int) avgAttendance + "%");
            }
            
            if (tvAttendanceDetail != null) {
                if (hasComparison) {
                    tvAttendanceDetail.setText("↑" + attImproved + " improved  ↓" + attDeclined + " declined");
                } else {
                    tvAttendanceDetail.setText(belowAttThreshold + " students below 75% threshold");
                }
            }
            
            if (tvAttendanceTrend != null) {
                String summary = avgAttendance >= 85 ? "Good" : (avgAttendance >= 75 ? "Warning" : "Critical");
                String displayText = summary;
                
                if (hasComparison && attendanceChange != 0) {
                    String arrow = attendanceChange > 0 ? "↑" : "↓";
                    displayText += " (" + arrow + " " + String.format("%.1f", Math.abs(attendanceChange)) + "%)";
                }
                
                tvAttendanceTrend.setText(displayText);
                
                // Color based on summary
                if ("Good".equals(summary)) {
                    tvAttendanceTrend.setTextColor(0xFF2E7D32); // Green
                } else if ("Warning".equals(summary)) {
                    tvAttendanceTrend.setTextColor(0xFFF9A825); // Yellow
                } else {
                    tvAttendanceTrend.setTextColor(0xFFC62828); // Red
                }
            }
            
            // ===== MARKS TRENDS =====
            double avgMarks = trends.optDouble("avg_marks", 0);
            double marksChange = trends.optDouble("marks_change", 0);
            int belowMarksThreshold = trends.optInt("below_marks_threshold", 0);
            int marksImproved = trends.optInt("marks_improved_count", 0);
            int marksDeclined = trends.optInt("marks_declined_count", 0);
            
            if (tvAvgMarks != null) {
                tvAvgMarks.setText((int) avgMarks + "%");
            }
            
            if (tvMarksDetail != null) {
                if (hasComparison) {
                    tvMarksDetail.setText("↑" + marksImproved + " improved  ↓" + marksDeclined + " declined");
                } else {
                    tvMarksDetail.setText(belowMarksThreshold + " students below 50% threshold");
                }
            }
            
            if (tvMarksTrend != null) {
                String summary = avgMarks >= 75 ? "Good" : (avgMarks >= 50 ? "Warning" : "Critical");
                String displayText = summary;
                
                if (hasComparison && marksChange != 0) {
                    String arrow = marksChange > 0 ? "↑" : "↓";
                    displayText += " (" + arrow + " " + String.format("%.1f", Math.abs(marksChange)) + "%)";
                }
                
                tvMarksTrend.setText(displayText);
                
                // Color based on summary
                if ("Good".equals(summary)) {
                    tvMarksTrend.setTextColor(0xFF2E7D32);
                } else if ("Warning".equals(summary)) {
                    tvMarksTrend.setTextColor(0xFFF9A825);
                } else {
                    tvMarksTrend.setTextColor(0xFFC62828);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating trends: " + e.getMessage());
        }
    }

    private void displayAlertsAsCards(JSONArray alerts) {
        if (alertsContainer == null) return;
        
        alertsContainer.removeAllViews();
        
        if (alerts == null || alerts.length() == 0) {
            if (tvNoAlerts != null) {
                tvNoAlerts.setText("No alerts at this time");
                tvNoAlerts.setVisibility(View.VISIBLE);
            }
            if (tvAlertCount != null) tvAlertCount.setVisibility(View.GONE);
            return;
        }
        
        if (tvNoAlerts != null) tvNoAlerts.setVisibility(View.GONE);
        if (tvAlertCount != null) {
            tvAlertCount.setText(String.valueOf(alerts.length()));
            tvAlertCount.setVisibility(View.VISIBLE);
        }
        
        for (int i = 0; i < alerts.length(); i++) {
            try {
                // Support both string alerts and object alerts
                String alertMessage = "";
                String alertType = "";
                String alertIcon = "";
                
                Object alertObj = alerts.get(i);
                if (alertObj instanceof JSONObject) {
                    JSONObject alertJson = (JSONObject) alertObj;
                    alertMessage = alertJson.optString("message", "");
                    alertType = alertJson.optString("type", "");
                    alertIcon = alertJson.optString("icon", "⚠️");
                } else {
                    alertMessage = alertObj.toString();
                }
                
                if (alertMessage.isEmpty()) continue;
                
                // Create alert card
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.HORIZONTAL);
                
                // Dynamic Color Logic based on type or message content
                int bgColor = 0xFFF5F5F5; // Default Gray
                int textColor = 0xFF212121;
                String iconText = alertIcon.isEmpty() ? "⚠️" : alertIcon;
                
                // Style based on type (from new API format)
                if ("danger".equals(alertType)) {
                    bgColor = 0xFFFFEBEE; // Light Red
                    textColor = 0xFFC62828;
                    if (alertIcon.isEmpty()) iconText = "🔴";
                } else if ("warning".equals(alertType)) {
                    bgColor = 0xFFFFF8E1; // Light Yellow
                    textColor = 0xFFE65100;
                    if (alertIcon.isEmpty()) iconText = "🟡";
                } else if ("success".equals(alertType)) {
                    bgColor = 0xFFE8F5E9; // Light Green
                    textColor = 0xFF2E7D32;
                    if (alertIcon.isEmpty()) iconText = "🟢";
                } else {
                    // Fallback to message-based detection for old format
                    String lower = alertMessage.toLowerCase();
                    if (lower.contains("higher risk") || lower.contains("critical") || lower.contains("dropped") || lower.contains("below")) {
                        bgColor = 0xFFFFEBEE;
                        textColor = 0xFFC62828;
                        iconText = "🔴";
                    } else if (lower.contains("declined") || lower.contains("warning")) {
                        bgColor = 0xFFFFF8E1;
                        textColor = 0xFFE65100;
                        iconText = "🟡";
                    } else if (lower.contains("improved") || lower.contains("lower risk")) {
                        bgColor = 0xFFE8F5E9;
                        textColor = 0xFF2E7D32;
                        iconText = "🟢";
                    }
                }
                
                card.setBackgroundColor(bgColor);
                card.setPadding(32, 24, 32, 24);
                
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                );
                params.setMargins(0, 16, 0, 0);
                card.setLayoutParams(params);
                
                // Alert icon
                TextView icon = new TextView(this);
                icon.setText(iconText);
                icon.setTextSize(16);
                icon.setPadding(0, 0, 16, 0);
                card.addView(icon);
                
                // Alert text
                TextView tvAlert = new TextView(this);
                tvAlert.setText(alertMessage);
                tvAlert.setTextSize(13);
                tvAlert.setTextColor(textColor);
                card.addView(tvAlert);
                
                alertsContainer.addView(card);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // ==========================================
    // Upload Functionality
    // ==========================================

    private void setupFilePicker() {
        filePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        handleFileSelected(uri);
                    }
                }
            }
        );
    }

    private void setupUploadListeners() {
        if (btnUploadStudents != null) btnUploadStudents.setOnClickListener(v -> openFilePicker("students"));
        if (btnUploadAttendance != null) btnUploadAttendance.setOnClickListener(v -> openFilePicker("attendance"));
        if (btnUploadMarks != null) btnUploadMarks.setOnClickListener(v -> openFilePicker("marks"));
        if (btnUploadAttempts != null) btnUploadAttempts.setOnClickListener(v -> openFilePicker("attempts"));
        if (btnUploadFee != null) btnUploadFee.setOnClickListener(v -> openFilePicker("fee"));
        if (btnProcess != null) btnProcess.setOnClickListener(v -> processAndAnalyse());
    }

    private void openFilePicker(String type) {
        currentUploadType = type;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        String[] mimeTypes = {"text/csv", "text/comma-separated-values", "application/csv"};
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        filePickerLauncher.launch(Intent.createChooser(intent, "Select CSV File"));
    }

    private void handleFileSelected(Uri uri) {
        String fileName = getFileName(uri);
        
        switch (currentUploadType) {
            case "students":
                studentsUri = uri;
                if (tvStudentsStatus != null) {
                    tvStudentsStatus.setText("Selected: " + fileName);
                    tvStudentsStatus.setTextColor(0xFF2E7D32);
                }
                break;
            case "attendance":
                attendanceUri = uri;
                if (tvAttendanceStatus != null) {
                    tvAttendanceStatus.setText("Selected: " + fileName);
                    tvAttendanceStatus.setTextColor(0xFF2E7D32);
                }
                break;
            case "marks":
                marksUri = uri;
                if (tvMarksStatus != null) {
                    tvMarksStatus.setText("Selected: " + fileName);
                    tvMarksStatus.setTextColor(0xFF2E7D32);
                }
                break;
            case "attempts":
                attemptsUri = uri;
                if (tvAttemptsStatus != null) {
                    tvAttemptsStatus.setText("Selected: " + fileName);
                    tvAttemptsStatus.setTextColor(0xFF2E7D32);
                }
                break;
            case "fee":
                feeUri = uri;
                if (tvFeeStatus != null) {
                    tvFeeStatus.setText("Selected: " + fileName);
                    tvFeeStatus.setTextColor(0xFF2E7D32);
                }
                break;
        }
    }

    private String getFileName(Uri uri) {
        String result = "file.csv";
        if (uri.getScheme().equals("content")) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) {
                        result = cursor.getString(index);
                    }
                }
            }
        }
        return result;
    }

    private void processAndAnalyse() {
        if (studentsUri == null) {
            Toast.makeText(this, "Please upload Student Details CSV", Toast.LENGTH_SHORT).show();
            return;
        }
        if (attendanceUri == null) {
            Toast.makeText(this, "Please upload Attendance CSV", Toast.LENGTH_SHORT).show();
            return;
        }
        if (marksUri == null) {
            Toast.makeText(this, "Please upload Marks CSV", Toast.LENGTH_SHORT).show();
            return;
        }

        if (progressUpload != null) progressUpload.setVisibility(View.VISIBLE);
        if (btnProcess != null) btnProcess.setEnabled(false);

        uploadFile(studentsUri, "students", () -> {
            uploadFile(attendanceUri, "attendance", () -> {
                uploadFile(marksUri, "marks", () -> {
                    if (attemptsUri != null) {
                        uploadFile(attemptsUri, "attempts", () -> {
                            if (feeUri != null) {
                                uploadFile(feeUri, "fee", this::triggerAnalysis);
                            } else {
                                triggerAnalysis();
                            }
                        });
                    } else if (feeUri != null) {
                        uploadFile(feeUri, "fee", this::triggerAnalysis);
                    } else {
                        triggerAnalysis();
                    }
                });
            });
        });
    }

    private void uploadFile(Uri fileUri, String type, Runnable onSuccess) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(fileUri);
            if (inputStream == null) {
                Toast.makeText(this, "Error reading file", Toast.LENGTH_SHORT).show();
                return;
            }

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            int nRead;
            byte[] data = new byte[16384];
            while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            inputStream.close();
            
            String fileContent = buffer.toString("UTF-8");
            
            StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.UPLOAD_CSV,
                response -> {
                    Log.d(TAG, "Upload " + type + " response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            onSuccess.run();
                        } else {
                            if (progressUpload != null) progressUpload.setVisibility(View.GONE);
                            if (btnProcess != null) btnProcess.setEnabled(true);
                            String msg = json.optString("message", "Upload failed");
                            Toast.makeText(this, type + ": " + msg, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON error: " + e.getMessage());
                        Toast.makeText(this, "Server response error for " + type, Toast.LENGTH_SHORT).show();
                        if (progressUpload != null) progressUpload.setVisibility(View.GONE);
                        if (btnProcess != null) btnProcess.setEnabled(true);
                    }
                },
                error -> {
                    if (progressUpload != null) progressUpload.setVisibility(View.GONE);
                    if (btnProcess != null) btnProcess.setEnabled(true);
                    Log.e(TAG, "Upload error: " + error.getMessage());
                    Toast.makeText(this, "Upload failed for " + type, Toast.LENGTH_SHORT).show();
                }) {
                @Override
                protected Map<String, String> getParams() {
                    Map<String, String> params = new HashMap<>();
                    params.put("course_id", String.valueOf(courseId));
                    params.put("type", type);
                    params.put("csv_data", fileContent);
                    return params;
                }
            };

            VolleySingleton.getInstance(this).addToRequestQueue(request);

        } catch (IOException e) {
            Log.e(TAG, "Error reading file: " + e.getMessage());
            Toast.makeText(this, "Error reading file", Toast.LENGTH_SHORT).show();
        }
    }

    private void triggerAnalysis() {
        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.RUN_ANALYSIS,
            response -> {
                if (progressUpload != null) progressUpload.setVisibility(View.GONE);
                if (btnProcess != null) btnProcess.setEnabled(true);
                Log.d(TAG, "Analysis response: " + response);

                try {
                    JSONObject json = new JSONObject(response);
                    if ("success".equals(json.getString("status"))) {
                        Toast.makeText(this, "Analysis complete!", Toast.LENGTH_SHORT).show();
                        selectTab(0); // Switch to Overview to see results
                        loadCourseStudents(); // Reload data
                    } else {
                        String msg = json.optString("message", "Analysis failed");
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    }
                } catch (JSONException e) {
                    Log.e(TAG, "JSON error: " + e.getMessage());
                    // Fallback: If JSON is invalid (e.g. PHP warnings), still redirect to see results
                    Toast.makeText(this, "Analysis finished. Redirecting to Overview...", Toast.LENGTH_SHORT).show();
                    selectTab(0);
                    loadCourseStudents();
                }
            },
            error -> {
                if (progressUpload != null) progressUpload.setVisibility(View.GONE);
                if (btnProcess != null) btnProcess.setEnabled(true);
                Log.e(TAG, "Analysis error: " + error.getMessage());
                // Still navigate to overview even if analysis returns error
                Toast.makeText(this, "Data uploaded. Navigate to Overview to see results.", Toast.LENGTH_SHORT).show();
                selectTab(0);
                loadCourseStudents();
            }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("course_id", String.valueOf(courseId));
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    // ==========================================
    // AI Grouping Functionality
    // ==========================================

    private void showCreateGroupsDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_groups, null);
        builder.setView(dialogView);
        
        android.app.AlertDialog dialog = builder.create();
        
        TextView tvGroupCount = dialogView.findViewById(R.id.tvGroupCount);
        Button btnMinus = dialogView.findViewById(R.id.btnMinus);
        Button btnPlus = dialogView.findViewById(R.id.btnPlus);
        android.widget.RadioGroup radioGroupMode = dialogView.findViewById(R.id.radioGroupMode);
        Button btnCancel = dialogView.findViewById(R.id.btnCancel);
        Button btnCreate = dialogView.findViewById(R.id.btnCreate);
        ProgressBar progressCreateGroups = dialogView.findViewById(R.id.progressCreateGroups);
        
        final int[] groupCount = {3};
        
        btnMinus.setOnClickListener(v -> {
            if (groupCount[0] > 2) {
                groupCount[0]--;
                tvGroupCount.setText(String.valueOf(groupCount[0]));
            }
        });
        
        btnPlus.setOnClickListener(v -> {
            if (groupCount[0] < 10) {
                groupCount[0]++;
                tvGroupCount.setText(String.valueOf(groupCount[0]));
            }
        });
        
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        
        btnCreate.setOnClickListener(v -> {
            // Get selected mode
            String mode = "balanced";
            int selectedId = radioGroupMode.getCheckedRadioButtonId();
            if (selectedId == R.id.radioPerformance) mode = "performance";
            else if (selectedId == R.id.radioAttendance) mode = "attendance";
            
            final String groupingMode = mode;
            
            progressCreateGroups.setVisibility(View.VISIBLE);
            btnCreate.setEnabled(false);
            
            // Get user_id from session
            int userId = getSharedPreferences("EduPredict", MODE_PRIVATE).getInt("user_id", 0);
            
            StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.CREATE_GROUPS,
                response -> {
                    progressCreateGroups.setVisibility(View.GONE);
                    btnCreate.setEnabled(true);
                    dialog.dismiss();
                    
                    Log.d(TAG, "Create groups response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONArray groups = json.getJSONArray("groups");
                            showGroupsResultDialog(groups);
                        } else {
                            String msg = json.optString("message", "Failed to create groups");
                            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON error: " + e.getMessage());
                        Toast.makeText(this, "Error parsing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressCreateGroups.setVisibility(View.GONE);
                    btnCreate.setEnabled(true);
                    Log.e(TAG, "Create groups error: " + error.getMessage());
                    Toast.makeText(this, "Failed to create groups", Toast.LENGTH_SHORT).show();
                }) {
                @Override
                protected Map<String, String> getParams() {
                    Map<String, String> params = new HashMap<>();
                    params.put("course_id", String.valueOf(courseId));
                    params.put("groups_count", String.valueOf(groupCount[0]));
                    params.put("grouping_mode", groupingMode);
                    params.put("user_id", String.valueOf(userId));
                    return params;
                }
            };
            
            VolleySingleton.getInstance(this).addToRequestQueue(request);
        });
        
        dialog.show();
    }
    
    private void showGroupsResultDialog(JSONArray groups) {
        StringBuilder sb = new StringBuilder();
        
        try {
            for (int i = 0; i < groups.length(); i++) {
                JSONObject group = groups.getJSONObject(i);
                String groupName = group.getString("group_name");
                int studentCount = group.getInt("student_count");
                double avgPerformance = group.optDouble("avg_performance_score", 0);
                JSONArray students = group.getJSONArray("students");
                
                sb.append("📁 ").append(groupName).append(" (").append(studentCount).append(" students)\n");
                sb.append("   Avg Performance: ").append(String.format("%.1f", avgPerformance)).append("%\n");
                
                for (int j = 0; j < Math.min(students.length(), 5); j++) {
                    JSONObject student = students.getJSONObject(j);
                    String regNo = student.getString("reg_no");
                    String name = student.getString("name");
                    String riskLevel = student.optString("risk_level", "SAFE");
                    sb.append("   • ").append(regNo).append(" - ").append(name);
                    sb.append(" [").append(riskLevel).append("]\n");
                }
                if (students.length() > 5) {
                    sb.append("   ... and ").append(students.length() - 5).append(" more\n");
                }
                sb.append("\n");
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        
        new android.app.AlertDialog.Builder(this)
            .setTitle("🤖 Balanced AI Groups Created")
            .setMessage(sb.toString())
            .setPositiveButton("OK", null)
            .show();
    }
    private void updateSelectionButton() {
        if (btnDeleteSelected != null) {
            int count = selectedCounsellingSessions.size();
            btnDeleteSelected.setText(count > 0 ? "Delete Selected (" + count + ")" : "Delete Selected");
            btnDeleteSelected.setEnabled(count > 0);
        }
    }
    private void setupCounsellingFilter() {
        if (spinnerCounsellingFilter == null) return;

        String[] options = {"All", "Not Sent", "Sent", "Accepted", "Rejected", "Completed"};
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCounsellingFilter.setAdapter(adapter);

        spinnerCounsellingFilter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                filterCounsellingSessions(etCounsellingSearch != null ? etCounsellingSearch.getText().toString() : "");
            }
            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    }


    private void showResendCounsellingDialog(int studentId, String studentName) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_resend_counselling, null);
        
        EditText etMentorId = dialogView.findViewById(R.id.etMentorId);
        EditText etParentEmail = dialogView.findViewById(R.id.etParentEmail);
        EditText etParentPhone = dialogView.findViewById(R.id.etParentPhone);
        
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setView(dialogView)
                .create();
        
        dialogView.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        
        dialogView.findViewById(R.id.btnOk).setOnClickListener(v -> {
            String mentorId = etMentorId.getText().toString().trim();
            String parentEmail = etParentEmail.getText().toString().trim();
            String parentPhone = etParentPhone.getText().toString().trim();
            
            if (mentorId.isEmpty()) {
                Toast.makeText(this, "Mentor ID is required", Toast.LENGTH_SHORT).show();
                return;
            }
            
            dialog.dismiss();
            resendCounselling(studentId, mentorId, parentEmail, parentPhone);
        });
        
        dialog.show();
    }

    private void resendCounselling(int studentId, String mentorId, String parentEmail, String parentPhone) {
        android.app.ProgressDialog progressDialog = new android.app.ProgressDialog(this);
        progressDialog.setMessage("Sending...");
        progressDialog.show();
        
        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.STUDENT_ACTIONS,
                response -> {
                    progressDialog.dismiss();
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "Counselling request resent successfully", Toast.LENGTH_SHORT).show();
                            // Refresh counselling list
                            loadCounsellingSessions();
                        } else {
                            Toast.makeText(this, json.optString("message", "Failed to resend"), Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Toast.makeText(this, "Error processing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressDialog.dismiss();
                    Toast.makeText(this, "Network error", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "resend_counselling");
                params.put("student_id", String.valueOf(studentId));
                params.put("course_id", String.valueOf(courseId));
                params.put("faculty_id", String.valueOf(sessionManager.getUserId()));
                params.put("mentor_id", mentorId);
                params.put("parent_email", parentEmail);
                params.put("parent_phone", parentPhone);
                return params;
            }
        };
        
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

}