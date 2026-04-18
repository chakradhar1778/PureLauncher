package com.example.purelauncher; // CHANGE THIS

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;

public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);

        Button btnChild = findViewById(R.id.btn_role_child);
        Button btnParent = findViewById(R.id.btn_role_parent);

        btnChild.setOnClickListener(v -> proceedToAuth("child"));
        btnParent.setOnClickListener(v -> proceedToAuth("parent"));
    }

    private void proceedToAuth(String role) {
        // 1. Save role instantly to local storage
        SharedPreferences prefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);
        prefs.edit().putString("USER_ROLE", role).apply();

        // 2. Move to Login/Signup Screen
        Intent intent = new Intent(WelcomeActivity.this, LoginActivity.class);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); // Smooth transition
    }
}