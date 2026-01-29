package com.SIMATS.myapplication;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;
import com.SIMATS.myapplication.utils.SessionManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Faculty Dashboard Activity - Shows courses and risk summary
 */
public class FacultyDashboardActivity extends AppCompatActivity {

    private static final String TAG = "FacultyDashboard";

    private TextView tvWelcome, tvSafeCount, tvMediumCount, tvHighCount, tvEmpty;
    private Button btnCreateCourse;
    private LinearLayout coursesContainer;
    private ProgressBar progressBar;
    private ImageView iconSettings, iconBell, iconMenu;
    private SessionManager sessionManager;
    
    // Flag to prevent duplicate loading
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_faculty_dashboard);

        sessionManager = new SessionManager(this);

        initViews();
        setupListeners();
        loadDashboardData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Only reload if not already loading (prevents duplicate)
        if (!isLoading) {
            loadDashboardData();
        }
    }

    private void initViews() {
        tvWelcome = findViewById(R.id.tvWelcome);
        tvSafeCount = findViewById(R.id.tvSafeCount);
        tvMediumCount = findViewById(R.id.tvMediumCount);
        tvHighCount = findViewById(R.id.tvHighCount);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnCreateCourse = findViewById(R.id.btnCreateCourse);
        coursesContainer = findViewById(R.id.coursesContainer);
        progressBar = findViewById(R.id.progressBar);
        iconSettings = findViewById(R.id.iconSettings);
        iconBell = findViewById(R.id.iconBell);
        iconMenu = findViewById(R.id.iconMenu);

        // Set welcome message
        tvWelcome.setText("Welcome, " + sessionManager.getName());
    }

    private void setupListeners() {
        // Settings
        iconSettings.setOnClickListener(v -> {
            Intent intent = new Intent(this, FacultySettingsActivity.class);
            startActivity(intent);
        });

        // Notifications (placeholder)
        // Notifications
        iconBell.setOnClickListener(v -> {
            Intent intent = new Intent(this, NotificationsActivity.class);
            startActivity(intent);
        });

        // Menu - navigate to role selector
        iconMenu.setOnClickListener(v -> {
            Intent intent = new Intent(this, RoleSelectorActivity.class);
            startActivity(intent);
        });

        // Create Course
        btnCreateCourse.setOnClickListener(v -> {
            Intent intent = new Intent(this, faculty_course_creation.class);
            startActivity(intent);
        });
    }

    private void loadDashboardData() {
        // Prevent duplicate loading
        if (isLoading) return;
        isLoading = true;
        
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        coursesContainer.removeAllViews();

        String url = ApiConfig.FACULTY_DASHBOARD + "?user_id=" + sessionManager.getUserId();

        StringRequest request = new StringRequest(Request.Method.GET, url,
                response -> {
                    isLoading = false;
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            JSONObject data = json.getJSONObject("data");

                            // Update risk summary
                            int safeCount = data.optInt("safe_count", 0);
                            int mediumCount = data.optInt("medium_risk_count", 0) + data.optInt("low_risk_count", 0);
                            int highCount = data.optInt("high_risk_count", 0);

                            tvSafeCount.setText(String.valueOf(safeCount));
                            tvMediumCount.setText(String.valueOf(mediumCount));
                            tvHighCount.setText(String.valueOf(highCount));

                            // Clear and display courses
                            coursesContainer.removeAllViews();
                            JSONArray courses = data.optJSONArray("courses");
                            if (courses != null && courses.length() > 0) {
                                displayCourses(courses);
                            } else {
                                tvEmpty.setVisibility(View.VISIBLE);
                            }
                        } else {
                            String message = json.optString("message", "Failed to load data");
                            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error parsing data", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    isLoading = false;
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to load dashboard data", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void displayCourses(JSONArray courses) {
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < courses.length(); i++) {
            try {
                JSONObject course = courses.getJSONObject(i);
                View courseCard = createCourseCard(inflater, course);
                coursesContainer.addView(courseCard);
            } catch (JSONException e) {
                Log.e(TAG, "Error parsing course: " + e.getMessage());
            }
        }
    }

    private View createCourseCard(LayoutInflater inflater, JSONObject course) throws JSONException {
        View card = inflater.inflate(R.layout.item_course_faculty, coursesContainer, false);

        TextView tvSlot = card.findViewById(R.id.tvSlot);
        TextView tvCourseCode = card.findViewById(R.id.tvCourseCode);
        TextView tvCourseName = card.findViewById(R.id.tvCourseName);
        TextView tvDateRange = card.findViewById(R.id.tvDateRange);
        TextView tvStats = card.findViewById(R.id.tvStats);
        TextView tvStatus = card.findViewById(R.id.tvStatus);
        ImageView iconMenu = card.findViewById(R.id.iconMenu);

        int courseId = course.getInt("course_id");
        String courseCode = course.optString("course_code", "");
        String courseName = course.optString("course_name", "");
        String slot = course.optString("slot", "");
        String startDate = course.optString("start_date", "");
        String endDate = course.optString("end_date", "");
        String studentType = course.optString("student_type", "");
        int studentCount = course.optInt("student_count", 0);

        // Set slot
        if (slot != null && !slot.isEmpty()) {
            tvSlot.setText("Slot - " + slot);
            tvSlot.setVisibility(View.VISIBLE);
        } else {
            tvSlot.setVisibility(View.GONE);
        }

        tvCourseCode.setText(courseCode);
        tvCourseName.setText(courseName);
        
        // Format duration properly
        String durationText = "Duration: " + formatDate(startDate) + " to " + formatDate(endDate);
        tvDateRange.setText(durationText);

        // Risk summary from course
        JSONObject riskSummary = course.optJSONObject("risk_summary");
        int safe = 0, low = 0, med = 0, high = 0;
        if (riskSummary != null) {
            safe = riskSummary.optInt("SAFE", 0);
            low = riskSummary.optInt("LOW", 0);
            med = riskSummary.optInt("MEDIUM", 0);
            high = riskSummary.optInt("HIGH", 0);
        }

        tvStats.setText("Students: " + studentCount + "   🟢" + safe + "   🟡" + (low + med) + "   🔴" + high);
        tvStatus.setText("Active");

        // 3-dot menu click listener
        iconMenu.setOnClickListener(v -> showCourseMenu(v, courseId, courseCode, courseName, slot, startDate, endDate, studentType));

        // Click listener to open course details (on card body, not menu)
        card.setOnClickListener(v -> {
            Intent intent = new Intent(this, CourseDetailActivity.class);
            intent.putExtra("course_id", courseId);
            intent.putExtra("course_code", courseCode);
            intent.putExtra("course_name", courseName);
            intent.putExtra("start_date", startDate);
            intent.putExtra("end_date", endDate);
            startActivity(intent);
        });

        return card;
    }

    private String formatDate(String date) {
        if (date == null || date.isEmpty()) return "";
        try {
            // Parse yyyy-MM-dd and format to dd-MM-yyyy
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            SimpleDateFormat outputFormat = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault());
            return outputFormat.format(inputFormat.parse(date));
        } catch (Exception e) {
            return date; // Return as-is if parsing fails
        }
    }

    private void showCourseMenu(View anchor, int courseId, String courseCode, String courseName, 
                                 String slot, String startDate, String endDate, String studentType) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Edit Course");
        popup.getMenu().add(0, 2, 1, "Delete Course");

        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    showEditCourseDialog(courseId, courseCode, courseName, slot, startDate, endDate, studentType);
                    return true;
                case 2:
                    showDeleteConfirmation(courseId, courseName);
                    return true;
            }
            return false;
        });

        popup.show();
    }

    private void showEditCourseDialog(int courseId, String courseCode, String courseName, 
                                       String slot, String startDate, String endDate, String studentType) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_course, null);
        builder.setView(dialogView);
        builder.setTitle("Edit Course");

        EditText etCourseCode = dialogView.findViewById(R.id.etCourseCode);
        EditText etCourseName = dialogView.findViewById(R.id.etCourseName);
        EditText etSlot = dialogView.findViewById(R.id.etSlot);
        EditText etStartDate = dialogView.findViewById(R.id.etStartDate);
        EditText etEndDate = dialogView.findViewById(R.id.etEndDate);

        // Pre-fill values
        etCourseCode.setText(courseCode);
        etCourseName.setText(courseName);
        etSlot.setText(slot);
        etStartDate.setText(formatDate(startDate));
        etEndDate.setText(formatDate(endDate));

        // Date pickers
        final Calendar startCal = Calendar.getInstance();
        final Calendar endCal = Calendar.getInstance();
        SimpleDateFormat displayFormat = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault());
        SimpleDateFormat apiFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

        // Parse existing dates
        try {
            startCal.setTime(apiFormat.parse(startDate));
            endCal.setTime(apiFormat.parse(endDate));
        } catch (Exception e) {
            // Use current date if parsing fails
        }

        etStartDate.setOnClickListener(v -> {
            new DatePickerDialog(this, (view, year, month, day) -> {
                startCal.set(year, month, day);
                etStartDate.setText(displayFormat.format(startCal.getTime()));
            }, startCal.get(Calendar.YEAR), startCal.get(Calendar.MONTH), startCal.get(Calendar.DAY_OF_MONTH)).show();
        });

        etEndDate.setOnClickListener(v -> {
            new DatePickerDialog(this, (view, year, month, day) -> {
                endCal.set(year, month, day);
                etEndDate.setText(displayFormat.format(endCal.getTime()));
            }, endCal.get(Calendar.YEAR), endCal.get(Calendar.MONTH), endCal.get(Calendar.DAY_OF_MONTH)).show();
        });

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newCode = etCourseCode.getText().toString().trim();
            String newName = etCourseName.getText().toString().trim();
            String newSlot = etSlot.getText().toString().trim().toUpperCase();
            
            // Validations
            if (newCode.isEmpty()) {
                Toast.makeText(this, "Course code is required", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!newSlot.isEmpty() && !newSlot.matches("^[a-zA-Z]$")) {
                Toast.makeText(this, "Slot must be a single alphabetic character", Toast.LENGTH_SHORT).show();
                return;
            }

            // Date validations
            Calendar today = Calendar.getInstance();
            today.set(Calendar.HOUR_OF_DAY, 0);
            today.set(Calendar.MINUTE, 0);
            today.set(Calendar.SECOND, 0);
            today.set(Calendar.MILLISECOND, 0);

            Calendar endCheck = (Calendar) endCal.clone();
            endCheck.set(Calendar.HOUR_OF_DAY, 0);
            endCheck.set(Calendar.MINUTE, 0);
            endCheck.set(Calendar.SECOND, 0);
            endCheck.set(Calendar.MILLISECOND, 0);

            if (endCheck.before(today)) {
                Toast.makeText(this, "End date cannot be before today", Toast.LENGTH_SHORT).show();
                return;
            }

            if (startCal.after(endCal)) {
                Toast.makeText(this, "Start date must be before or same as end date", Toast.LENGTH_SHORT).show();
                return;
            }

            String newStartDate = apiFormat.format(startCal.getTime());
            String newEndDate = apiFormat.format(endCal.getTime());

            updateCourse(courseId, newCode, newName, newSlot, newStartDate, newEndDate, studentType);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void updateCourse(int courseId, String courseCode, String courseName, 
                               String slot, String startDate, String endDate, String studentType) {
        progressBar.setVisibility(View.VISIBLE);

        StringRequest request = new StringRequest(Request.Method.PUT, ApiConfig.FACULTY_COURSES,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Update Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "Course updated successfully!", Toast.LENGTH_SHORT).show();
                            loadDashboardData();
                        } else {
                            String message = json.optString("message", "Failed to update course");
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Toast.makeText(this, "Course updated", Toast.LENGTH_SHORT).show();
                        loadDashboardData();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to update course", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            public byte[] getBody() {
                String body = "course_id=" + courseId +
                        "&course_code=" + courseCode +
                        "&course_name=" + courseName +
                        "&slot=" + slot +
                        "&start_date=" + startDate +
                        "&end_date=" + endDate +
                        "&student_type=" + studentType;
                return body.getBytes();
            }

            @Override
            public String getBodyContentType() {
                return "application/x-www-form-urlencoded; charset=UTF-8";
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }

    private void showDeleteConfirmation(int courseId, String courseName) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Course")
                .setMessage("Are you sure you want to delete \"" + courseName + "\"?\n\nThis will also delete all student data, risk analysis, and counselling records associated with this course.")
                .setPositiveButton("Delete", (dialog, which) -> deleteCourse(courseId))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteCourse(int courseId) {
        progressBar.setVisibility(View.VISIBLE);

        String url = ApiConfig.FACULTY_COURSES + "?course_id=" + courseId;

        StringRequest request = new StringRequest(Request.Method.DELETE, url,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    Log.d(TAG, "Delete Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "Course deleted successfully!", Toast.LENGTH_SHORT).show();
                            loadDashboardData();
                        } else {
                            String message = json.optString("message", "Failed to delete course");
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Toast.makeText(this, "Course deleted", Toast.LENGTH_SHORT).show();
                        loadDashboardData();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to delete course", Toast.LENGTH_SHORT).show();
                });

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}
