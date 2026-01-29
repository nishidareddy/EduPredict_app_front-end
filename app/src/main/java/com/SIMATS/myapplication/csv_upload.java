package com.SIMATS.myapplication;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * CSV Upload Activity - Upload CSV files for course data
 */
public class csv_upload extends AppCompatActivity {

    private static final String TAG = "CsvUpload";

    private ImageView btnBack;
    private TextView tvCourseCode, tvCourseName;
    private TextView tabOverview, tabStudents, tabUpload, tabReports, tabCounselling;
    private Button btnUploadStudents, btnUploadAttendance, btnUploadMarks, btnUploadAttempts, btnUploadFee;
    private Button btnProcess;
    private TextView tvStudentsStatus, tvAttendanceStatus, tvMarksStatus, tvAttemptsStatus, tvFeeStatus;
    private ProgressBar progressBar;

    private int courseId;
    private String courseCode, courseName, startDate, endDate;
    private String currentUploadType = "";

    // File URIs
    private Uri studentsUri, attendanceUri, marksUri, attemptsUri, feeUri;

    // File picker launcher
    private ActivityResultLauncher<Intent> filePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_csv_upload);

        // Get course data from intent
        courseId = getIntent().getIntExtra("course_id", 0);
        courseCode = getIntent().getStringExtra("course_code");
        courseName = getIntent().getStringExtra("course_name");
        startDate = getIntent().getStringExtra("start_date");
        endDate = getIntent().getStringExtra("end_date");

        initViews();
        setupFilePicker();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvCourseCode = findViewById(R.id.tvCourseCode);
        tvCourseName = findViewById(R.id.tvCourseName);
        tabOverview = findViewById(R.id.tabOverview);
        tabStudents = findViewById(R.id.tabStudents);
        tabUpload = findViewById(R.id.tabUpload);
        tabReports = findViewById(R.id.tabReports);
        tabCounselling = findViewById(R.id.tabCounselling);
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
        progressBar = findViewById(R.id.progressBar);

        // Set course info
        tvCourseCode.setText(courseCode != null ? courseCode : "");
        tvCourseName.setText(courseName != null ? courseName : "");
    }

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

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        // Tab navigation
        tabOverview.setOnClickListener(v -> navigateToCourseDetail(0));
        tabStudents.setOnClickListener(v -> navigateToCourseDetail(1));
        tabReports.setOnClickListener(v -> navigateToCourseDetail(4)); // Navigate to Reports
        tabCounselling.setOnClickListener(v -> navigateToCourseDetail(3)); // Navigate to Counselling

        // Upload buttons
        btnUploadStudents.setOnClickListener(v -> openFilePicker("students"));
        btnUploadAttendance.setOnClickListener(v -> openFilePicker("attendance"));
        btnUploadMarks.setOnClickListener(v -> openFilePicker("marks"));
        btnUploadAttempts.setOnClickListener(v -> openFilePicker("attempts"));
        btnUploadFee.setOnClickListener(v -> openFilePicker("fee"));

        // Process & Analyse button
        btnProcess.setOnClickListener(v -> processAndAnalyse());
    }

    private void navigateToCourseDetail(int tab) {
        Intent intent = new Intent(this, CourseDetailActivity.class);
        intent.putExtra("course_id", courseId);
        intent.putExtra("course_code", courseCode);
        intent.putExtra("course_name", courseName);
        intent.putExtra("start_date", startDate);
        intent.putExtra("end_date", endDate);
        intent.putExtra("selected_tab", tab);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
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
                tvStudentsStatus.setText("Selected: " + fileName);
                tvStudentsStatus.setTextColor(0xFF2E7D32);
                break;
            case "attendance":
                attendanceUri = uri;
                tvAttendanceStatus.setText("Selected: " + fileName);
                tvAttendanceStatus.setTextColor(0xFF2E7D32);
                break;
            case "marks":
                marksUri = uri;
                tvMarksStatus.setText("Selected: " + fileName);
                tvMarksStatus.setTextColor(0xFF2E7D32);
                break;
            case "attempts":
                attemptsUri = uri;
                tvAttemptsStatus.setText("Selected: " + fileName);
                tvAttemptsStatus.setTextColor(0xFF2E7D32);
                break;
            case "fee":
                feeUri = uri;
                tvFeeStatus.setText("Selected: " + fileName);
                tvFeeStatus.setTextColor(0xFF2E7D32);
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
        // Check if mandatory files are selected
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

        progressBar.setVisibility(View.VISIBLE);
        btnProcess.setEnabled(false);

        // Upload files sequentially
        uploadFile(studentsUri, "students", () -> {
            uploadFile(attendanceUri, "attendance", () -> {
                uploadFile(marksUri, "marks", () -> {
                    // Upload optional files if selected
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
            
            // Send to backend
            StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.UPLOAD_CSV,
                response -> {
                    Log.d(TAG, "Upload " + type + " response: " + response);
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            onSuccess.run();
                        } else {
                            progressBar.setVisibility(View.GONE);
                            btnProcess.setEnabled(true);
                            String msg = json.optString("message", "Upload failed");
                            Toast.makeText(this, type + ": " + msg, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "JSON error: " + e.getMessage());
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnProcess.setEnabled(true);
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
        // Call backend to run risk analysis
        StringRequest request = new StringRequest(Request.Method.POST, ApiConfig.RUN_ANALYSIS,
            response -> {
                progressBar.setVisibility(View.GONE);
                btnProcess.setEnabled(true);
                Log.d(TAG, "Analysis response: " + response);

                try {
                    JSONObject json = new JSONObject(response);
                    if ("success".equals(json.getString("status"))) {
                        Toast.makeText(this, "Analysis complete!", Toast.LENGTH_SHORT).show();
                        // Navigate to Overview tab
                        navigateToCourseDetail(0);
                    } else {
                        String msg = json.optString("message", "Analysis failed");
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    }
                } catch (JSONException e) {
                    Log.e(TAG, "JSON error: " + e.getMessage());
                    // Fallback: If JSON fails (e.g. PHP warnings), we still navigate
                    progressBar.setVisibility(View.GONE);
                    btnProcess.setEnabled(true);
                    Toast.makeText(this, "Analysis Completed. Checking results...", Toast.LENGTH_SHORT).show();
                    navigateToCourseDetail(0);
                }
            },
            error -> {
                progressBar.setVisibility(View.GONE);
                btnProcess.setEnabled(true);
                Log.e(TAG, "Analysis error: " + error.getMessage());
                // Still navigate to overview even if analysis fails
                Toast.makeText(this, "Data uploaded. Navigate to Overview to see results.", Toast.LENGTH_SHORT).show();
                navigateToCourseDetail(0);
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
}