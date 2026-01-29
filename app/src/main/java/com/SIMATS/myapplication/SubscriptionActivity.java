package com.SIMATS.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;

public class SubscriptionActivity extends AppCompatActivity {

    private MaterialButton btnSubscribe;
    private MaterialButton btnSkipForNow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subscription);

        initViews();
        setupClickListeners();
    }

    private void initViews() {
        btnSubscribe = findViewById(R.id.btnSubscribe);
        btnSkipForNow = findViewById(R.id.btnSkipForNow);
    }

    private void setupClickListeners() {
        // Subscribe button - for now just show a toast and go to login
        btnSubscribe.setOnClickListener(v -> {
            Toast.makeText(this, "Subscription feature coming soon!", Toast.LENGTH_SHORT).show();
            navigateToLogin();
        });

        // Skip button - go directly to login
        btnSkipForNow.setOnClickListener(v -> {
            navigateToLogin();
        });
    }

    private void navigateToLogin() {
        Intent intent = new Intent(SubscriptionActivity.this, LoginPage.class);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        // Prevent going back to splash screen
        navigateToLogin();
    }
}
