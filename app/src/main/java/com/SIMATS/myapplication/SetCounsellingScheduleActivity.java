package com.SIMATS.myapplication;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/**
 * Set Counselling Schedule Activity - Schedule a counselling session with date, time, and mode
 */
public class SetCounsellingScheduleActivity extends AppCompatActivity {

    private static final String TAG = "SetCounsellingSchedule";

    private ImageView iconBack;
    private TextView tvStudentName, tvStudentId, tvCourse;
    private EditText etDate, etTime;
    private Spinner spinnerMode;
    private Button btnConfirm;
    private ProgressBar progressBar;
    private SessionManager sessionManager;

    private int sessionId;
    private String studentName, regNo, course;
    private String selectedDate = "";
    private String selectedTime = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_set_counselling_schedule);

        sessionManager = new SessionManager(this);

        // Get data from intent
        sessionId = getIntent().getIntExtra("session_id", 0);
        studentName = getIntent().getStringExtra("student_name");
        regNo = getIntent().getStringExtra("reg_no");
        course = getIntent().getStringExtra("course");

        initViews();
        setupListeners();
        populateData();
    }

    private void initViews() {
        iconBack = findViewById(R.id.iconBack);
        tvStudentName = findViewById(R.id.tvStudentName);
        tvStudentId = findViewById(R.id.tvStudentId);
        tvCourse = findViewById(R.id.tvCourse);
        etDate = findViewById(R.id.etDate);
        etTime = findViewById(R.id.etTime);
        spinnerMode = findViewById(R.id.spinnerMode);
        btnConfirm = findViewById(R.id.btnConfirm);
        progressBar = findViewById(R.id.progressBar);

        // Setup mode spinner
        String[] modes = {"Inperson/Online", "In-Person", "Online"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
                android.R.layout.simple_spinner_item, modes);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMode.setAdapter(adapter);
    }

    private void populateData() {
        tvStudentName.setText("Name: " + (studentName != null ? studentName : "Unknown"));
        tvStudentId.setText("ID: " + (regNo != null ? regNo : "N/A"));
        tvCourse.setText("Course: " + (course != null ? course : "N/A"));
    }

    private void setupListeners() {
        iconBack.setOnClickListener(v -> finish());

        // Date picker
        etDate.setOnClickListener(v -> showDatePicker());

        // Time picker
        etTime.setOnClickListener(v -> showTimePicker());

        // Confirm button
        btnConfirm.setOnClickListener(v -> confirmCounselling());
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog datePicker = new DatePickerDialog(this, 
                (view, year, month, dayOfMonth) -> {
                    selectedDate = String.format("%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    etDate.setText(String.format("%02d-%02d-%04d", dayOfMonth, month + 1, year));
                }, 
                calendar.get(Calendar.YEAR), 
                calendar.get(Calendar.MONTH), 
                calendar.get(Calendar.DAY_OF_MONTH));
        datePicker.getDatePicker().setMinDate(System.currentTimeMillis());
        datePicker.show();
    }

    private void showTimePicker() {
        Calendar calendar = Calendar.getInstance();
        TimePickerDialog timePicker = new TimePickerDialog(this, 
                (view, hourOfDay, minute) -> {
                    selectedTime = String.format("%02d:%02d:00", hourOfDay, minute);
                    String amPm = hourOfDay >= 12 ? "PM" : "AM";
                    int hour12 = hourOfDay > 12 ? hourOfDay - 12 : (hourOfDay == 0 ? 12 : hourOfDay);
                    etTime.setText(String.format("%02d:%02d %s", hour12, minute, amPm));
                }, 
                calendar.get(Calendar.HOUR_OF_DAY), 
                calendar.get(Calendar.MINUTE), 
                false);
        timePicker.show();
    }

    private void confirmCounselling() {
        if (selectedDate.isEmpty()) {
            Toast.makeText(this, "Please select a date", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedTime.isEmpty()) {
            Toast.makeText(this, "Please select a time", Toast.LENGTH_SHORT).show();
            return;
        }

        String mode = spinnerMode.getSelectedItem().toString();
        if (mode.equals("Inperson/Online")) {
            mode = "in-person";
        } else {
            mode = mode.toLowerCase();
        }

        progressBar.setVisibility(View.VISIBLE);
        btnConfirm.setEnabled(false);

        String finalMode = mode;
        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.COUNSELLING,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    btnConfirm.setEnabled(true);
                    Log.d(TAG, "Response: " + response);

                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "Counselling scheduled successfully", Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        } else {
                            String message = json.optString("message", "Failed to schedule counselling");
                            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                        }
                    } catch (JSONException e) {
                        Toast.makeText(this, "Counselling scheduled", Toast.LENGTH_SHORT).show();
                        setResult(RESULT_OK);
                        finish();
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnConfirm.setEnabled(true);
                    Log.e(TAG, "Error: " + (error.getMessage() != null ? error.getMessage() : "Network error"));
                    Toast.makeText(this, "Failed to schedule counselling", Toast.LENGTH_SHORT).show();
                }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();
                params.put("action", "schedule");
                params.put("session_id", String.valueOf(sessionId));
                params.put("date", selectedDate);
                params.put("time", selectedTime);
                params.put("mode", finalMode);
                return params;
            }
        };

        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}
