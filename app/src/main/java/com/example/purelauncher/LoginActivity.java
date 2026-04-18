package com.example.purelauncher; // CHANGE THIS TO YOUR PACKAGE

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private EditText etEmail, etPassword;

    private ProgressBar progressBar;
    private Button btnLogin;
    private String selectedRole; // The role they clicked on the Welcome Screen

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Get the role they selected on the Welcome Screen
        SharedPreferences prefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);
        selectedRole = prefs.getString("USER_ROLE", "child");

        // Map Views
        etEmail = findViewById(R.id.login_email);
        etPassword = findViewById(R.id.login_password);
        btnLogin = findViewById(R.id.btn_login_action);
        progressBar = findViewById(R.id.login_progress);
        TextView btnGoToRegister = findViewById(R.id.tv_go_to_register);
        ImageView btnBack = findViewById(R.id.btn_back_login);

        // --- Event Listeners ---
        btnBack.setOnClickListener(v -> finish());

        btnGoToRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });

        btnLogin.setOnClickListener(v -> processLogin());
    }

    private void processLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show loading state
        btnLogin.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();

                        // Check 1: Did they verify their email?
                        if (user != null && user.isEmailVerified()) {
                            routeUser();
                        } else {
                            mAuth.signOut();
                            btnLogin.setVisibility(View.VISIBLE);
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(LoginActivity.this, "Please click the verification link sent to your email first!", Toast.LENGTH_LONG).show();
                        }
                    } else {
                        btnLogin.setVisibility(View.VISIBLE);
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(LoginActivity.this, "Login Failed. Check credentials.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void routeUser() {
        String uid = mAuth.getCurrentUser().getUid();

        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    String trueRole = documentSnapshot.getString("role");

                    // --- NEW SECURITY CHECK: ROLE MISMATCH ---
                    if (trueRole != null && !trueRole.equals(selectedRole)) {
                        mAuth.signOut(); // Kick them out instantly
                        btnLogin.setVisibility(View.VISIBLE);
                        progressBar.setVisibility(View.GONE);

                        // Capitalize the first letter for a pretty error message
                        String prettyRole = trueRole.substring(0, 1).toUpperCase() + trueRole.substring(1);
                        Toast.makeText(LoginActivity.this, "Security Block: This account belongs to a " + prettyRole + ". Please go back and select the correct role.", Toast.LENGTH_LONG).show();
                        return;
                    }

                    // If roles match perfectly, let them in!
                    if ("parent".equals(trueRole)) {
                        startActivity(new Intent(LoginActivity.this, ParentDashboardActivity.class));
                    } else {
                        startActivity(new Intent(LoginActivity.this, MainActivity.class));
                    }
                    finish();
                })
                .addOnFailureListener(e -> {
                    btnLogin.setVisibility(View.VISIBLE);
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(LoginActivity.this, "Error fetching user data.", Toast.LENGTH_SHORT).show();
                });
    }
}