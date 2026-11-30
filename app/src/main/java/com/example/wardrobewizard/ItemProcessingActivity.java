package com.example.wardrobewizard;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import android.graphics.Matrix;
import androidx.exifinterface.media.ExifInterface;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;
import java.util.concurrent.Executors;

public class ItemProcessingActivity extends AppCompatActivity {

    private static final String TAG = "ClipdropAPI";

    // Paste your Clipdrop API key here (make sure there are no extra spaces)
    private static final String CLIPDROP_API_KEY = "cf7c4026e0a513009a5861cf975a32acfbf49ecbcdea0505982759704320cb4b72cace0b69f024657884e1faf9231cff";

    private ImageView imageView;
    private EditText editTextBrand;
    private EditText editTextCategory;
    private EditText editTextDescription;
    private Button buttonSave;

    private String selectedCategory;
    private String selectedSubCategory;
    private String localImagePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_item_processing);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        imageView = findViewById(R.id.imageView);
        editTextBrand = findViewById(R.id.editTextBrand);
        editTextCategory = findViewById(R.id.editTextCategory);
        editTextDescription = findViewById(R.id.editTextDescription);
        buttonSave = findViewById(R.id.buttonSave);

        selectedCategory = getIntent().getStringExtra("selectedCategory");
        selectedSubCategory = getIntent().getStringExtra("selectedItem");
        localImagePath = getIntent().getStringExtra("localImagePath");

        if (selectedSubCategory != null) {
            editTextCategory.setText(selectedSubCategory);
        }

        if (localImagePath != null && !localImagePath.isEmpty()) {
            File imgFile = new File(localImagePath);
            if (imgFile.exists()) {
                String trimmedKey = CLIPDROP_API_KEY.trim();
                if (!trimmedKey.isEmpty() && !trimmedKey.equals("PASTE_YOUR_CLIPDROP_API_KEY_HERE")) {
                    // Hide raw photo until background removal finishes
                    imageView.setVisibility(View.INVISIBLE);
                    removeBackgroundWithClipdrop(imgFile, trimmedKey);
                } else {
                    imageView.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
                    Toast.makeText(this, "Clipdrop API key missing — showing raw photo.", Toast.LENGTH_LONG).show();
                }
            }
        }

        buttonSave.setOnClickListener(v -> saveClothingToFirestore());
    }

    private void removeBackgroundWithClipdrop(File imageFile, String apiKey) {
        buttonSave.setEnabled(false);
        Toast.makeText(this, "Removing background...", Toast.LENGTH_SHORT).show();

        Executors.newSingleThreadExecutor().execute(() -> {
            HttpURLConnection conn = null;
            try {
                Bitmap rawBmp = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
                if (rawBmp == null) {
                    throw new IllegalStateException("Could not decode captured photo.");
                }

                // Rotate upright using EXIF metadata before sending to Clipdrop or saving fallback
                Bitmap originalBmp = fixImageOrientation(imageFile, rawBmp);

                // Downscale large camera photos to max 1024px so upload is fast and reliable
                Bitmap uploadBmp = scaleDownBitmap(originalBmp, 1024);


                // Downscale large camera photos to max 1024px so upload is fast and reliable
                uploadBmp = scaleDownBitmap(originalBmp, 1024);

                String boundary = "----WardrobeWizardBoundary" + UUID.randomUUID();
                URL url = new URL("https://clipdrop-api.co/remove-background/v1");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setDoOutput(true);
                conn.setRequestProperty("x-api-key", apiKey);
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                try (OutputStream out = conn.getOutputStream()) {
                    String header = "--" + boundary + "\r\n" +
                            "Content-Disposition: form-data; name=\"image_file\"; filename=\"item.png\"\r\n" +
                            "Content-Type: image/png\r\n\r\n";
                    out.write(header.getBytes());

                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    uploadBmp.compress(Bitmap.CompressFormat.PNG, 90, baos);
                    out.write(baos.toByteArray());

                    out.write(("\r\n--" + boundary + "--\r\n").getBytes());
                    out.flush();
                }

                int responseCode = conn.getResponseCode();
                if (responseCode == 200) {
                    try (InputStream in = conn.getInputStream()) {
                        Bitmap transparentBmp = BitmapFactory.decodeStream(in);
                        if (transparentBmp == null) {
                            throw new IllegalStateException("Clipdrop returned empty image stream.");
                        }

                        // Overwrite local file with transparent PNG cutout
                        try (FileOutputStream fos = new FileOutputStream(imageFile)) {
                            transparentBmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                        }

                        runOnUiThread(() -> {
                            imageView.setImageBitmap(transparentBmp);
                            imageView.setVisibility(View.VISIBLE);
                            buttonSave.setEnabled(true);
                            Toast.makeText(this, "Background removed!", Toast.LENGTH_SHORT).show();
                        });
                    }
                } else {
                    String errorDetail = readErrorStream(conn);
                    Log.e(TAG, "HTTP " + responseCode + ": " + errorDetail);
                    runOnUiThread(() -> {
                        imageView.setImageBitmap(originalBmp);
                        imageView.setVisibility(View.VISIBLE);
                        buttonSave.setEnabled(true);
                        Toast.makeText(this, "Clipdrop Error (" + responseCode + "): " + errorDetail, Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Background removal exception", e);
                runOnUiThread(() -> {
                    imageView.setImageBitmap(BitmapFactory.decodeFile(imageFile.getAbsolutePath()));
                    imageView.setVisibility(View.VISIBLE);
                    buttonSave.setEnabled(true);
                    Toast.makeText(this, "API Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    private Bitmap scaleDownBitmap(Bitmap source, int maxDimension) {
        int width = source.getWidth();
        int height = source.getHeight();
        if (width <= maxDimension && height <= maxDimension) {
            return source;
        }
        float ratio = Math.min((float) maxDimension / width, (float) maxDimension / height);
        int newWidth = Math.round(width * ratio);
        int newHeight = Math.round(height * ratio);
        return Bitmap.createScaledBitmap(source, newWidth, newHeight, true);
    }

    private Bitmap fixImageOrientation(File imageFile, Bitmap bitmap) {
        try {
            ExifInterface exif = new ExifInterface(imageFile.getAbsolutePath());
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
            Log.w(TAG, "Could not read EXIF orientation, using original bitmap", e);
            return bitmap;
        }
    }

    private String readErrorStream(HttpURLConnection conn) {
        try (InputStream err = conn.getErrorStream()) {
            if (err == null) return "No details";
            BufferedReader reader = new BufferedReader(new InputStreamReader(err));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        } catch (Exception ignored) {
            return "Unknown error";
        }
    }

    private void saveClothingToFirestore() {
        String userId = new SessionManager(this).getUserId();
        if (userId == null || userId.isEmpty()) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
            return;
        }

        String brand = editTextBrand.getText().toString().trim();
        String subCategoryInput = editTextCategory.getText().toString().trim();
        String description = editTextDescription.getText().toString().trim();

        if (brand.isEmpty()) {
            editTextBrand.setError("Brand is required");
            return;
        }

        String finalCategory = (selectedCategory != null && !selectedCategory.isEmpty())
                ? selectedCategory : subCategoryInput;
        String finalSubCategory = !subCategoryInput.isEmpty() ? subCategoryInput : selectedSubCategory;
        String finalImagePath = (localImagePath != null) ? localImagePath : "";

        buttonSave.setEnabled(false);

        ClothingItem newItem = new ClothingItem(
                brand,
                finalCategory,
                finalSubCategory,
                description,
                finalImagePath
        );

        FirestoreRepository.getInstance().addClothingItem(
                userId,
                newItem,
                documentReference -> {
                    Toast.makeText(this, "Item added to wardrobe!", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(ItemProcessingActivity.this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);
                    finish();
                },
                e -> {
                    buttonSave.setEnabled(true);
                    Toast.makeText(this, "Failed to save: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
        );
    }
}