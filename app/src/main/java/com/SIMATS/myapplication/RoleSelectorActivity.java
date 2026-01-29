package com.SIMATS.myapplication;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.SIMATS.myapplication.utils.SessionManager;

/**
 * RoleSelectorActivity - Faculty users choose between Faculty Mode and Mentor Mode
 */
public class RoleSelectorActivity extends AppCompatActivity {

    private CardView cardFacultyMode;
    private CardView cardMentorMode;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_role_selector);

        sessionManager = new SessionManager(this);

        // Initialize views
        cardFacultyMode = findViewById(R.id.cardFacultyMode);
        cardMentorMode = findViewById(R.id.cardMentorMode);

        // Faculty Mode click
        cardFacultyMode.setOnClickListener(v -> {
            sessionManager.switchMode("faculty");
            navigateToFacultyDashboard();
        });

        // Mentor Mode click
        cardMentorMode.setOnClickListener(v -> {
            sessionManager.switchMode("mentor");
            navigateToMentorDashboard();
        });
    }

    private void navigateToFacultyDashboard() {
        Intent intent = new Intent(this, FacultyDashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void navigateToMentorDashboard() {
        Intent intent = new Intent(this, MentorDashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
