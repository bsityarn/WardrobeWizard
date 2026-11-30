package com.example.wardrobewizard;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;

import android.graphics.Matrix;
import androidx.exifinterface.media.ExifInterface;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {

    private static final String[] GENDER_OPTIONS = {"Male", "Female", "Other", "Prefer not to say"};

    private ImageView ivProfilePic;
    private EditText editTextFirstName;
    private EditText editTextLastName;
    private EditText editTextBirthday;
    private Spinner spinnerGender;
    private Button buttonSave;
    private Button buttonChangePassword;
    private Button buttonSignOut;

    private String userId;
    private String localProfilePicPath = "";

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    saveProfilePictureLocally(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        userId = new SessionManager(this).getUserId();
        if (userId == null || userId.isEmpty()) {
            redirectToLogin();
            return;
        }

        ivProfilePic = findViewById(R.id.ivProfilePic);
        editTextFirstName = findViewById(R.id.editTextFirstName);
        editTextLastName = findViewById(R.id.editTextLastName);
        editTextBirthday = findViewById(R.id.editTextBirthday);
        spinnerGender = findViewById(R.id.spinnerGender);
        buttonSave = findViewById(R.id.buttonSave);
        buttonChangePassword = findViewById(R.id.buttonChangePassword);
        buttonSignOut = findViewById(R.id.buttonSignOut);

        setupGenderSpinner();
        setupBirthdayPicker();
        loadUserProfile();

        ivProfilePic.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        buttonChangePassword.setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));

        buttonSave.setOnClickListener(v -> saveProfileChanges());

        buttonSignOut.setOnClickListener(v -> confirmSignOut());
    }

    private void setupGenderSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                GENDER_OPTIONS
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGender.setAdapter(adapter);
    }

    private void setupBirthdayPicker() {
        editTextBirthday.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (view, year, month, dayOfMonth) -> {
                        String formatted = String.format(
                                Locale.US, "%02d/%02d/%04d", month + 1, dayOfMonth, year
                        );
                        editTextBirthday.setText(formatted);
                    },
                    cal.get(Calendar.YEAR) - 20,
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            );
            dialog.show();
        });
    }

    private void loadUserProfile() {
        FirestoreRepository.getInstance().getUser(
                userId,
                doc -> {
                    if (doc.exists()) {
                        User user = doc.toObject(User.class);
                        if (user != null) {
                            editTextFirstName.setText(user.getFirstname());
                            editTextLastName.setText(user.getLastname());
                            editTextBirthday.setText(user.getBirthday());

                            if (user.getGender() != null) {
                                for (int i = 0; i < GENDER_OPTIONS.length; i++) {
                                    if (GENDER_OPTIONS[i].equalsIgnoreCase(user.getGender())) {
                                        spinnerGender.setSelection(i);
                                        break;
                                    }
                                }
                            }

                            if (user.getProfilePicture() != null && !user.getProfilePicture().isEmpty()) {
                                localProfilePicPath = user.getProfilePicture();
                                File imgFile = new File(localProfilePicPath);
                                if (imgFile.exists()) {
                                    ivProfilePic.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
                                }
                            }
                        }
                    }
                },
                e -> Toast.makeText(this, "Failed to load profile: " + e.getMessage(), Toast.LENGTH_SHORT).show()
        );
    }



    private void saveProfilePictureLocally(Uri sourceUri) {
        try (InputStream in = getContentResolver().openInputStream(sourceUri)) {
            Bitmap rawBitmap = BitmapFactory.decodeStream(in);
            if (rawBitmap == null) return;

            // Rotate upright using EXIF metadata from the gallery Uri
            Bitmap bitmap = fixProfileImageOrientation(sourceUri, rawBitmap);

            File profileDir = new File(getFilesDir(), "profile");
            if (!profileDir.exists()) {
                profileDir.mkdirs();
            }

            File destFile = new File(profileDir, userId + "_avatar.png");
            try (FileOutputStream fos = new FileOutputStream(destFile)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, fos);
            }

            localProfilePicPath = destFile.getAbsolutePath();
            ivProfilePic.setImageBitmap(bitmap);
            Toast.makeText(this, "Photo selected. Tap Save to apply.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not load image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap fixProfileImageOrientation(Uri sourceUri, Bitmap bitmap) {
        try (InputStream exifStream = getContentResolver().openInputStream(sourceUri)) {
            if (exifStream == null) return bitmap;

            ExifInterface exif = new ExifInterface(exifStream);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
            );

            int rotationDegrees = 0;
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) {
                rotationDegrees = 90;
            } else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) {
                rotationDegrees = 180;
            } else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) {
                rotationDegrees = 270;
            }

            if (rotationDegrees == 0) {
                return bitmap;
            }

            Matrix matrix = new Matrix();
            matrix.postRotate(rotationDegrees);
            return Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true
            );
        } catch (Exception e) {
            return bitmap;
        }
    }

    private void saveProfileChanges() {
        String firstName = editTextFirstName.getText().toString().trim();
        String lastName = editTextLastName.getText().toString().trim();
        String birthday = editTextBirthday.getText().toString().trim();
        String gender = spinnerGender.getSelectedItem() != null
                ? spinnerGender.getSelectedItem().toString() : "";

        if (firstName.isEmpty()) {
            editTextFirstName.setError("First name is required");
            return;
        }
        if (lastName.isEmpty()) {
            editTextLastName.setError("Last name is required");
            return;
        }

        buttonSave.setEnabled(false);

        Map<String, Object> updates = new HashMap<>();
        updates.put(FirestoreReferences.FIRSTNAME_FIELD, firstName);
        updates.put(FirestoreReferences.LASTNAME_FIELD, lastName);
        updates.put(FirestoreReferences.BIRTHDAY_FIELD, birthday);
        updates.put(FirestoreReferences.GENDER_FIELD, gender);
        updates.put(FirestoreReferences.PROFILE_PICTURE_FIELD, localProfilePicPath);

        FirestoreRepository.getInstance().updateUser(
                userId,
                updates,
                aVoid -> {
                    buttonSave.setEnabled(true);
                    new SessionManager(this).saveSession(userId, firstName);
                    Toast.makeText(this, "Profile updated!", Toast.LENGTH_SHORT).show();
                },
                e -> {
                    buttonSave.setEnabled(true);
                    Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
        );
    }

    private void confirmSignOut() {
        new AlertDialog.Builder(this)
                .setTitle("Sign Out")
                .setMessage("Are you sure you want to sign out?")
                .setPositiveButton("Sign Out", (dialog, which) -> {
                    new SessionManager(ProfileActivity.this).clearSession();
                    Toast.makeText(ProfileActivity.this, "Signed out.", Toast.LENGTH_SHORT).show();
                    redirectToLogin();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void redirectToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}