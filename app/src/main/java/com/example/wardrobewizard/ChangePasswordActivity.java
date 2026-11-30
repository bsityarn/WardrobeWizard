package com.example.wardrobewizard;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.HashMap;
import java.util.Map;

public class ChangePasswordActivity extends AppCompatActivity {

    private EditText editTextOldPassword;
    private EditText editTextNewPassword;
    private EditText editTextConfirmPassword;
    private Button buttonDiscard;
    private Button buttonSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_change_password);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        editTextOldPassword = findViewById(R.id.editTextOldPassword);
        editTextNewPassword = findViewById(R.id.editTextNewPassword);
        editTextConfirmPassword = findViewById(R.id.editTextConfirmPassword);
        buttonDiscard = findViewById(R.id.buttonDiscard);
        buttonSave = findViewById(R.id.buttonSave);

        buttonDiscard.setOnClickListener(v -> returnToProfile());

        buttonSave.setOnClickListener(v -> validateAndUpdatePassword());
    }

    private void validateAndUpdatePassword() {
        String userId = new SessionManager(this).getUserId();
        if (userId == null || userId.isEmpty()) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
            return;
        }

        String oldPass = editTextOldPassword.getText().toString();
        String newPass = editTextNewPassword.getText().toString();
        String confirmPass = editTextConfirmPassword.getText().toString();

        if (oldPass.isEmpty()) {
            editTextOldPassword.setError("Enter your current password");
            return;
        }
        if (newPass.length() < 6) {
            editTextNewPassword.setError("New password must be at least 6 characters");
            return;
        }
        if (!newPass.equals(confirmPass)) {
            editTextConfirmPassword.setError("Passwords do not match");
            return;
        }
        if (oldPass.equals(newPass)) {
            editTextNewPassword.setError("New password must be different from old password");
            return;
        }

        buttonSave.setEnabled(false);

        // 1. Verify old password against Firestore user document
        FirestoreRepository.getInstance().getUser(
                userId,
                doc -> {
                    if (!doc.exists()) {
                        buttonSave.setEnabled(true);
                        Toast.makeText(this, "User record not found.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String currentSavedPassword = doc.getString(FirestoreReferences.PASSWORD_FIELD);
                    if (currentSavedPassword == null || !currentSavedPassword.equals(oldPass)) {
                        buttonSave.setEnabled(true);
                        editTextOldPassword.setError("Incorrect old password");
                        return;
                    }

                    // 2. Old password matches — update to new password
                    Map<String, Object> updates = new HashMap<>();
                    updates.put(FirestoreReferences.PASSWORD_FIELD, newPass);

                    FirestoreRepository.getInstance().updateUser(
                            userId,
                            updates,
                            aVoid -> {
                                Toast.makeText(this, "Password changed successfully!", Toast.LENGTH_SHORT).show();
                                returnToProfile();
                            },
                            e -> {
                                buttonSave.setEnabled(true);
                                Toast.makeText(this, "Failed to update password: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                    );
                },
                e -> {
                    buttonSave.setEnabled(true);
                    Toast.makeText(this, "Error verifying password: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
        );
    }

    private void returnToProfile() {
        Intent intent = new Intent(this, ProfileActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}