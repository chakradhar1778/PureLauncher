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
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private EditText emailInput, passwordInput, confirmPasswordInput;
    private String savedRole = "child";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        SharedPreferences prefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);
        savedRole = prefs.getString("USER_ROLE", "child");

        emailInput = findViewById(R.id.reg_email_input);
        passwordInput = findViewById(R.id.reg_password_input);
        confirmPasswordInput = findViewById(R.id.reg_confirm_password_input);

        Button btnRegister = findViewById(R.id.btn_register_submit);
        TextView btnBackToLogin = findViewById(R.id.btn_back_to_login);
        ImageView btnBack = findViewById(R.id.btn_back_register);

        btnBack.setOnClickListener(v -> finish());
        btnBackToLogin.setOnClickListener(v -> finish());

        btnRegister.setOnClickListener(v -> validateAndRegister());
    }

    private void validateAndRegister() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();
        String confirmPass = confirmPasswordInput.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty() || confirmPass.isEmpty()) {
            Toast.makeText(this, "Please fill all required fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!password.equals(confirmPass)) {
            Toast.makeText(this, "Passwords do not match!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        // Create the account
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();

                        if (user != null) {
                            // SEND THE OFFICIAL VERIFICATION EMAIL
                            user.sendEmailVerification().addOnCompleteListener(emailTask -> {
                                if (emailTask.isSuccessful()) {
                                    Toast.makeText(this, "Verification link sent! Please check your email before logging in.", Toast.LENGTH_LONG).show();
                                }
                            });
                        }
                        saveUserRole(mAuth.getCurrentUser().getUid(), email);
                    } else {
                        Toast.makeText(this, "Registration failed: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveUserRole(String uid, String email){
        Map<String, Object> userData = new HashMap<>();
        userData.put("role", savedRole);
        userData.put("email", email);

        db.collection("users").document(uid).set(userData).addOnSuccessListener(aVoid -> {
            mAuth.signOut(); // Log them out so they can't bypass verification
            startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
            finishAffinity();
        });
    }
}