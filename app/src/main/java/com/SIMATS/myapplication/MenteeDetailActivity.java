package com.SIMATS.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.SIMATS.myapplication.network.ApiConfig;
import com.SIMATS.myapplication.network.VolleySingleton;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class MenteeDetailActivity extends AppCompatActivity {

    private TextView tvStudentName, tvRegId;
    private View rowDept, rowYear, rowCounselling, rowPhone, rowEmail, rowParentPhone, rowParentEmail;
    
    private int studentId;
    private String regNo, name, dept, phone, email, pPhone, pEmail;
    private int year, counsellingCount;

    private final ActivityResultLauncher<Intent> editLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    setResult(RESULT_OK); // Propagate update
                    finish(); // Close detail to refresh list or reload
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_details);
        
        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(true);
        }

        initViews();
        getDataAndPopulate();
    }

    private void initViews() {
        tvStudentName = findViewById(R.id.tvStudentName);
        tvRegId = findViewById(R.id.tvRegId);
        
        rowDept = findViewById(R.id.rowDept);
        rowYear = findViewById(R.id.rowYear);
        rowCounselling = findViewById(R.id.rowCounselling);
        rowPhone = findViewById(R.id.rowPhone);
        rowEmail = findViewById(R.id.rowEmail);
        rowParentPhone = findViewById(R.id.rowParentPhone);
        rowParentEmail = findViewById(R.id.rowParentEmail);
    }

    private void getDataAndPopulate() {
        Intent intent = getIntent();
        studentId = intent.getIntExtra("student_id", 0);
        regNo = intent.getStringExtra("reg_no");
        name = intent.getStringExtra("name");
        dept = intent.getStringExtra("department");
        year = intent.getIntExtra("year", 0);
        counsellingCount = intent.getIntExtra("counselling_count", 0);
        phone = intent.getStringExtra("phone");
        email = intent.getStringExtra("email");
        pPhone = intent.getStringExtra("parent_phone");
        pEmail = intent.getStringExtra("parent_email");

        tvStudentName.setText(name);
        tvRegId.setText("ID: " + regNo);

        setRow(rowDept, "Department", dept);
        setRow(rowYear, "Year", String.valueOf(year));
        setRow(rowCounselling, "Counselling Sessions", String.valueOf(counsellingCount));
        setRow(rowPhone, "Phone", phone);
        setRow(rowEmail, "Email", email);
        setRow(rowParentPhone, "Parent Phone", pPhone);
        setRow(rowParentEmail, "Parent Email", pEmail);
    }

    private void setRow(View row, String label, String value) {
        TextView tvLabel = row.findViewById(R.id.tvLabel);
        TextView tvValue = row.findViewById(R.id.tvValue);
        tvLabel.setText(label);
        tvValue.setText(value != null && !value.isEmpty() ? value : "N/A");
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_mentee_detail, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            finish();
            return true;
        } else if (id == R.id.action_edit) {
            editMentee();
            return true;
        } else if (id == R.id.action_delete) {
            confirmDelete();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
    
    private void editMentee() {
        Intent intent = new Intent(this, AddEditMenteeActivity.class);
        intent.putExtra("is_edit", true);
        intent.putExtra("student_id", studentId);
        intent.putExtra("reg_no", regNo);
        intent.putExtra("name", name);
        intent.putExtra("department", dept);
        intent.putExtra("year", year);
        intent.putExtra("phone", phone);
        intent.putExtra("email", email);
        intent.putExtra("parent_phone", pPhone);
        intent.putExtra("parent_email", pEmail);
        editLauncher.launch(intent);
    }

    private void confirmDelete() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Delete Mentee")
                .setMessage("Are you sure you want to delete " + name + "? This will remove all their records.")
                .setPositiveButton("Delete", (dialog, which) -> deleteMentee())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteMentee() {
        String url = ApiConfig.MENTOR_MENTEES + "?student_id=" + studentId;
        
        StringRequest request = new StringRequest(Request.Method.DELETE, url,
                response -> {
                    try {
                        JSONObject json = new JSONObject(response);
                        if ("success".equals(json.getString("status"))) {
                            Toast.makeText(this, "Mentee deleted successfully", Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        } else {
                            Toast.makeText(this, json.optString("message", "Failed to delete"), Toast.LENGTH_SHORT).show();
                        }
                    } catch (JSONException e) {
                        Toast.makeText(this, "Error parsing response", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> Toast.makeText(this, "Network error", Toast.LENGTH_SHORT).show()
        );
        VolleySingleton.getInstance(this).addToRequestQueue(request);
    }
}
