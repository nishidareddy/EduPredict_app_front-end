package com.SIMATS.myapplication;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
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

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Faculty Course Creation Activity - Create new course/academic cycle
 */
public class faculty_course_creation extends AppCompatActivity {

    private static final String TAG = "CourseCreation";

    private EditText etCourseCode, etCourseName, etSlot, etStartDate, etEndDate;
    private Spinner spinnerStudentType;
    private Button btnCreate;
    private TextView btnCancel;
    private ProgressBar progressBar;
    private SessionManager sessionManager;

    private String[] studentTypes = {"Dayscholar", "Hostellers", "Mixed"};
    private Calendar startCalendar = Calendar.getInstance();
    private Calendar endCalendar = Calendar.getInstance();
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private SimpleDateFormat displayFormat = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_faculty_course_creation);

        sessionManager = new SessionManager(this);

        initViews();
        setupSpinner();
        setupDatePickers();
        setupListeners();
    }

    private void initViews() {
        etCourseCode = findViewById(R.id.etCourseCode);
        etCourseName = findViewById(R.id.etCourseName);
        etSlot = findViewById(R.id.etSlot);
        etStartDate = findViewById(R.id.etStartDate);
        etEndDate = findViewById(R.id.etEndDate);
        spinnerStudentType = findViewById(R.id.spinnerStudentType);
        btnCreate = findViewById(R.id.btnCreate);
        btnCancel = findViewById(R.id.btnCancel);
        progressBar = findViewById(R.id.progressBar);
    }

    private void setupSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                studentTypes
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStudentType.setAdapter(adapter);
    }

    private void setupDatePickers() {
        etStartDate.setOnClickListener(v -> {
            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (view, year, month, dayOfMonth) -> {
                        startCalendar.set(year, month, dayOfMonth);
                        etStartDate.setText(displayFormat.format(startCalendar.getTime()));
                    },
                    startCalendar.get(Calendar.YEAR),
                    startCalendar.get(Calendar.MONTH),
                    startCalendar.get(Calendar.DAY_OF_MONTH)
            );
            dialog.show();
        });

        etEndDate.setOnClickListener(v -> {
            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (view, year, month, dayOfMonth) -> {
                        endCalendar.set(year, month, dayOfMonth);
                        etEndDate.setText(displayFormat.format(endCalendar.getTime()));
                    },
                    endCalendar.get(Calendar.YEAR),
                    endCalendar.get(Calendar.MONTH),
                    endCalendar.get(Calendar.DAY_OF_MONTH)
            );
            dialog.show();
        });
    }

    private void setupListeners() {
        btnCancel.setOnClickListener(v -> finish());

        btnCreate.setOnClickListener(v -> validateAndCreate());
    }

    private void validateAndCreate() {
        String courseCode = etCourseCode.getText().toString().trim();
        String courseName = etCourseName.getText().toString().trim();
        String slot = etSlot.getText().toString().trim().toUpperCase();
        String startDate = etStartDate.getText().toString().trim();
        String endDate = etEndDate.getText().toString().trim();
        String studentType = spinnerStudentType.getSelectedItem().toString().toLowerCase();

        // Validation
        if (courseCode.isEmpty()) {
            etCourseCode.setError("Course code is required");
            etCourseCode.requestFocus();
            return;
        }

        if (courseName.isEmpty()) {
            etCourseName.setError("Course name is required");
            etCourseName.requestFocus();
            return;
        }

        // Slot validation: single alphabet
        if (!slot.isEmpty() && !slot.matches("^[a-zA-Z]$")) {
            etSlot.setError("Slot must be a single alphabetic character");
            etSlot.requestFocus();
            return;
        }

        if (startDate.isEmpty()) {
            Toast.makeText(this, "Please select start date", Toast.LENGTH_SHORT).show();
            return;
        }

        if (endDate.isEmpty()) {
            Toast.makeText(this, "Please select end date", Toast.LENGTH_SHORT).show();
            return;
        }

        // Date validations
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        Calendar endCal = (Calendar) endCalendar.clone();
        endCal.set(Calendar.HOUR_OF_DAY, 0);
        endCal.set(Calendar.MINUTE, 0);
        endCal.set(Calendar.SECOND, 0);
        endCal.set(Calendar.MILLISECOND, 0);

        if (endCal.before(today)) {
            Toast.makeText(this, "End date cannot be before today", Toast.LENGTH_SHORT).show();
            return;
        }

        if (startCalendar.after(endCalendar)) {
            Toast.makeText(this, "Start date must be before or same as end date", Toast.LENGTH_SHORT).show();
            return;
        }

        // Format dates for API (yyyy-MM-dd)
        String apiStartDate = dateFormat.format(startCalendar.getTime());
        String apiEndDate = dateFormat.format(endCalendar.getTime());

        createCourse(courseCode, courseName, slot, apiStartDate, apiEndDate, studentType);
    }

    private void createCourse(String courseCode, String courseName, String slot, 
                              String startDate, String endDate, String studentType) {
        progressBar.setVisibility(View.VISIBLE);
        btnCreate.setEnabled(false);

        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.FACULTY_COURSES,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    btnCreate.setEnabled(true);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "Course created successfully!", Toast.LENGTH_SHORT).show();
                            
                            // Return to Faculty Dashboard with result
                            Intent resultIntent = new Intent();
                            resultIntent.putExtra("course_created", true);
                            setResult(RESULT_OK, resultIntent);
                            finish();
                        } else {
                            String message = json.optString("message", "Failed to create course");
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON Error: " + e.getMessage());
                        Toast.makeText(this, "Error processing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnCreate.setEnabled(true);
                    Log.e(TAG, "Error: " + error.getMessage());
                    Toast.makeText(this, "Failed to create course. Check connection.", Toast.LENGTH_LONG).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("faculty_id", String.valueOf(sessionManager.getUserId()));
                params.put("course_code", courseCode);
                params.put("course_name", courseName);
                params.put("slot", slot);
                params.put("start_date", startDate);
                params.put("end_date", endDate);
                params.put("student_type", studentType);
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}