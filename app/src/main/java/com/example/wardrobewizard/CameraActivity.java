package com.example.wardrobewizard;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.util.UUID;

public class CameraActivity extends AppCompatActivity {

    private String selectedCategory;
    private String selectedItem;
    private File photoFile;
    private Uri photoUri;

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && photoFile != null) {
                    goToProcessingScreen(photoFile.getAbsolutePath());
                } else {
                    Toast.makeText(this, "Photo capture cancelled", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_camera);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        selectedCategory = getIntent().getStringExtra("selectedCategory");
        selectedItem = getIntent().getStringExtra("selectedItem");

        TextView header = findViewById(R.id.header);
        if (header != null && selectedItem != null) {
            header.setText("Capture: " + selectedItem);
        }

        Button next = findViewById(R.id.next);
        next.setText("Take Photo");
        next.setOnClickListener(v -> launchCamera());

        // Automatically open camera on launch
        launchCamera();
    }

    private void launchCamera() {
        try {
            File clothesDir = new File(getFilesDir(), "clothes");
            if (!clothesDir.exists()) {
                clothesDir.mkdirs();
            }

            photoFile = new File(clothesDir, UUID.randomUUID().toString() + ".png");
            photoUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );
            takePictureLauncher.launch(photoUri);
        } catch (Exception e) {
            Toast.makeText(this, "Camera error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            // Fallback for emulator testing without a camera
            goToProcessingScreen("");
        }
    }

    private void goToProcessingScreen(String imagePath) {
        Intent intent = new Intent(CameraActivity.this, ItemProcessingActivity.class);
        intent.putExtra("selectedCategory", selectedCategory);
        intent.putExtra("selectedItem", selectedItem);
        intent.putExtra("localImagePath", imagePath);
        startActivity(intent);
        finish();
    }
}