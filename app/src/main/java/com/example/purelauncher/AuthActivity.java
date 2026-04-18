package com.example.purelauncher; // CHANGE THIS TO YOUR PACKAGE

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class AuthActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private boolean isLoginMode = true; // Default to login
    private String savedRole = "child"; // Fallback

    private TextView tvTitle, tvToggleMode;
    private EditText etEmail, etPassword;
    private Button btnAction;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Retrieve the role they selected on the previous screen
        SharedPreferences prefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);
        savedRole = prefs.getString("USER_ROLE", "child");

        // Map Views
        tvTitle = findViewById(R.id.auth_title);
        tvToggleMode = findViewById(R.id.tv_toggle_auth_mode);
        etEmail = findViewById(R.id.auth_email);
        etPassword = findViewById(R.id.auth_password);
        btnAction = findViewById(R.id.btn_auth_action);
        ImageView btnBack = findViewById(R.id.btn_back);

        // --- Listeners ---

        // The Back Button (Allows them to change their role selection)
        btnBack.setOnClickListener(v -> finish());

        // Toggle between Login and Sign Up
        tvToggleMode.setOnClickListener(v -> {
            isLoginMode = !isLoginMode;
            updateUI();
        });

        // Submit Button
        btnAction.setOnClickListener(v -> processAuth());
    }

    private void updateUI() {
        if (isLoginMode) {
            tvTitle.setText("Welcome Back.");
            btnAction.setText("Log In");
            tvToggleMode.setText("Don't have an account? Sign Up");
        } else {
            tvTitle.setText("Create Account.");
            btnAction.setText("Sign Up");
            tvToggleMode.setText("Already have an account? Log In");
        }
    }

    private void processAuth() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields.", Toast.LENGTH_SHORT).show();
            return;
        }

        btnAction.setEnabled(false); // Prevent double-clicking
        btnAction.setText("Processing...");

        if (isLoginMode) {
            // LOGIN FLOW
            mAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            routeUser();
                        } else {
                            resetButton("Log In");
                            Toast.makeText(AuthActivity.this, "Login Failed.", Toast.LENGTH_SHORT).show();
                        }
                    });
        } else {
            // SIGN UP FLOW
            mAuth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            // Save their selected role to Firestore on creation!
                            String uid = mAuth.getCurrentUser().getUid();
                            Map<String, Object> userData = new HashMap<>();
                            userData.put("role", savedRole);
                            userData.put("email", email);

                            db.collection("users").document(uid).set(userData)
                                    .addOnSuccessListener(aVoid -> routeUser());
                        } else {
                            resetButton("Sign Up");
                            Toast.makeText(AuthActivity.this, "Sign Up Failed.", Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }

    private void routeUser() {
        String uid = mAuth.getCurrentUser().getUid();

        // Always fetch the true role from Firebase to prevent security bypasses
        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    String trueRole = documentSnapshot.getString("role");
                    // Inside AuthActivity.java routeUser()
                    if ("parent".equals(trueRole)) {
                        startActivity(new Intent(AuthActivity.this, ParentDashboardActivity.class));
                    } else {
                        // Check if they already did setup, otherwise send to Onboarding
                        SharedPreferences prefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);
                        if (prefs.getBoolean("CHILD_SETUP_COMPLETE", false)) {
                            startActivity(new Intent(AuthActivity.this, MainActivity.class));
                        } else {
                            startActivity(new Intent(AuthActivity.this, ChildSetupActivity.class));
                        }
                    }
                    finish();
                })
                .addOnFailureListener(e -> {
                    resetButton("Try Again");
                    Toast.makeText(AuthActivity.this, "Error fetching user data.", Toast.LENGTH_SHORT).show();
                });
    }

    private void resetButton(String text) {
        btnAction.setEnabled(true);
        btnAction.setText(text);
    }
}