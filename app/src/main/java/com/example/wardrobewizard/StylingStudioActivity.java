package com.example.wardrobewizard;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Styling Studio screen - Option 1 Firestore outfits, drag-and-drop canvas, and Fitcheck Roulette. */
public class StylingStudioActivity extends AppCompatActivity implements SensorEventListener {

    private static final String[] TABS = {
            "Men's Tops",
            "Men's Bottoms",
            "Outerwear & Suits",
            "Footwear",
            "Accessories",
            "Women's Tops",
            "Women's Bottoms",
            "Dresses & One-Pieces"
    };

    private WardrobeItemAdapter adapter;
    private FrameLayout canvas;

    private String userId;
    private String currentTab = TABS[0];

    // All clothes fetched from Users/{userId}/Clothing
    private final List<ClothingItem> allClothingItems = new ArrayList<>();
    private final Map<String, ClothingItem> clothingById = new HashMap<>();

    // Active items on the canvas: clothingId -> PlacedItemView
    private final Map<String, PlacedItem> placedItems = new LinkedHashMap<>();
    private final Set<String> lockedClothingIds = new HashSet<>();

    // User folders from Users/{userId}/Folders
    private final List<Folder> userFolders = new ArrayList<>();
    private String selectedFolderId = null;
    private String selectedFolderName = "No Folder";

    // Optional existing outfit ID if opened from OutfitsActivity for editing
    private String editingOutfitId = null;

    // Accelerometer shake detection for Fitcheck Roulette
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private long lastShakeTimestamp = 0L;
    private static final float SHAKE_THRESHOLD_G = 2.3f;
    private static final long SHAKE_COOLDOWN_MS = 1200L;

    private static class PlacedItem {
        final ClothingItem item;
        final ImageView view;

        PlacedItem(ClothingItem item, ImageView view) {
            this.item = item;
            this.view = view;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_styling_studio);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        userId = new SessionManager(this).getUserId();
        if (userId == null || userId.isEmpty()) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        editingOutfitId = getIntent().getStringExtra("outfitId");
        selectedFolderId = getIntent().getStringExtra("folderId");

        canvas = findViewById(R.id.studioCanvas);

        RecyclerView rv = findViewById(R.id.rvStudioItems);
        rv.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        adapter = new WardrobeItemAdapter(new ArrayList<>(), R.layout.item_studio_thumb,
                this::toggleItemOnCanvas);
        rv.setAdapter(adapter);
        setupTabs();

        findViewById(R.id.btnStudioBack).setOnClickListener(v -> showDiscardDialog());
        findViewById(R.id.btnStudioSave).setOnClickListener(v -> saveOutfitToFirestore());
        findViewById(R.id.btnStudioFolder).setOnClickListener(v -> showFolderDialog());
        findViewById(R.id.btnFitcheckRoulette).setOnClickListener(v -> runFitcheckRoulette());

        // Setup shake sensor
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                showDiscardDialog();
            }
        });

        loadFoldersFromFirestore();
        loadClothingFromFirestore();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    // ==========================================
    // 1. LOAD WARDROBE & FOLDERS FROM FIRESTORE
    // ==========================================

    private void setupTabs() {
        ChipGroup group = findViewById(R.id.chipGroupStudio);
        group.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            String tab = TABS[i];
            Chip chip = new Chip(this);
            chip.setText(tab);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(false);
            chip.setChipBackgroundColorResource(R.color.wardrobe_chip_bg);
            chip.setTypeface(ResourcesCompat.getFont(this, R.font.didact_gothic));
            chip.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked) {
                    currentTab = tab;
                    filterCarouselByTab(tab);
                }
            });
            group.addView(chip);
            if (i == 0) chip.setChecked(true);
        }
    }

    private void loadClothingFromFirestore() {
        FirestoreRepository.getInstance().getClothingItems(
                userId,
                querySnapshot -> {
                    allClothingItems.clear();
                    clothingById.clear();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        ClothingItem item = doc.toObject(ClothingItem.class);
                        if (item != null) {
                            item.setId(doc.getId());
                            allClothingItems.add(item);
                            clothingById.put(item.getId(), item);
                        }
                    }
                    filterCarouselByTab(currentTab);

                    // If editing an existing outfit, restore its items onto the canvas
                    if (editingOutfitId != null && !editingOutfitId.isEmpty()) {
                        loadExistingOutfit(editingOutfitId);
                    }
                },
                e -> Toast.makeText(this, "Failed to load clothes: " + e.getMessage(), Toast.LENGTH_SHORT).show()
        );
    }

    private void filterCarouselByTab(String categoryTab) {
        List<ClothingItem> filtered = new ArrayList<>();
        for (ClothingItem item : allClothingItems) {
            if (categoryTab.equalsIgnoreCase(item.getCategory())) {
                filtered.add(item);
            }
        }
        adapter.updateData(filtered);
    }

    private void loadFoldersFromFirestore() {
        FirestoreRepository.getInstance().getFolders(
                userId,
                querySnapshot -> {
                    userFolders.clear();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Folder folder = doc.toObject(Folder.class);
                        if (folder != null) {
                            folder.setId(doc.getId());
                            userFolders.add(folder);
                            if (selectedFolderId != null && selectedFolderId.equals(folder.getId())) {
                                selectedFolderName = folder.getFolderName();
                            }
                        }
                    }
                },
                e -> { /* Ignore folder load failure silently; user can still create one */ }
        );
    }

    private void loadExistingOutfit(String outfitId) {
        FirestoreRepository.getInstance().getOutfitRef(userId, outfitId)
                .get()
                .addOnSuccessListener(doc -> {
                    Outfit outfit = doc.toObject(Outfit.class);
                    if (outfit == null || outfit.getItems() == null) return;

                    if (outfit.getFolderID() != null) {
                        selectedFolderId = outfit.getFolderID().getId();
                    }

                    for (Map.Entry<String, OutfitItemInfo> entry : outfit.getItems().entrySet()) {
                        String cId = entry.getKey();
                        OutfitItemInfo info = entry.getValue();

                        ClothingItem item = clothingById.get(cId);
                        if (item == null && info != null) {
                            // Fallback if original clothing item was deleted
                            item = new ClothingItem("", info.getCategory(), "", "", info.getImageURL());
                            item.setId(cId);
                        }
                        if (item != null) {
                            addItemToCanvas(item, -1, -1);
                        }
                    }
                });
    }

    // ==========================================
    // 2. CANVAS PLACEMENT, DRAG, LOCK & REMOVE
    // ==========================================

    private void toggleItemOnCanvas(ClothingItem item) {
        if (item == null || item.getId() == null) return;

        if (placedItems.containsKey(item.getId())) {
            removeItemFromCanvas(item.getId());
        } else {
            addItemToCanvas(item, -1, -1);
        }
    }

    private void addItemToCanvas(ClothingItem item, int customX, int customY) {
        if (item == null || item.getId() == null || placedItems.containsKey(item.getId())) return;

        int size = (int) (130 * getResources().getDisplayMetrics().density);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);

        if (item.getImageURL() != null && !item.getImageURL().isEmpty()) {
            File imgFile = new File(item.getImageURL());
            if (imgFile.exists()) {
                image.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
            } else {
                image.setImageResource(android.R.drawable.ic_menu_gallery);
            }
        } else {
            image.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
        if (customX >= 0 && customY >= 0) {
            lp.leftMargin = customX;
            lp.topMargin = customY;
        } else {
            int step = (int) (24 * getResources().getDisplayMetrics().density);
            int offset = (canvas.getChildCount() % 6) * step + step;
            lp.leftMargin = offset;
            lp.topMargin = offset;
        }

        attachCanvasGestures(image, item);
        canvas.addView(image, lp);
        placedItems.put(item.getId(), new PlacedItem(item, image));
        updateLockVisual(item.getId(), image);
    }

    private void removeItemFromCanvas(String clothingId) {
        PlacedItem placed = placedItems.remove(clothingId);
        lockedClothingIds.remove(clothingId);
        if (placed != null) {
            canvas.removeView(placed.view);
        }
    }

    private void attachCanvasGestures(ImageView view, ClothingItem item) {
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        view.setOnLongClickListener(v -> {
            removeItemFromCanvas(item.getId());
            Toast.makeText(this, "Removed from canvas", Toast.LENGTH_SHORT).show();
            return true;
        });

        view.setOnTouchListener(new android.view.View.OnTouchListener() {
            float downRawX, downRawY;
            int startLeft, startTop;
            boolean isDragging = false;

            @Override
            public boolean onTouch(android.view.View v, MotionEvent event) {
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) v.getLayoutParams();
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startLeft = params.leftMargin;
                        startTop = params.topMargin;
                        isDragging = false;
                        v.bringToFront();
                        return false; // Allow long-click timer to run

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!isDragging && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
                            isDragging = true;
                            v.cancelLongPress();
                        }
                        if (isDragging) {
                            int maxLeft = Math.max(0, canvas.getWidth() - v.getWidth());
                            int maxTop = Math.max(0, canvas.getHeight() - v.getHeight());
                            params.leftMargin = Math.max(0, Math.min(maxLeft, (int) (startLeft + dx)));
                            params.topMargin = Math.max(0, Math.min(maxTop, (int) (startTop + dy)));
                            v.setLayoutParams(params);
                            return true;
                        }
                        return false;

                    case MotionEvent.ACTION_UP:
                        if (!isDragging) {
                            // Single tap toggles Lock for Fitcheck Roulette
                            toggleLock(item.getId(), view);
                        }
                        return isDragging;
                }
                return false;
            }
        });
    }

    private void toggleLock(String clothingId, ImageView view) {
        if (lockedClothingIds.contains(clothingId)) {
            lockedClothingIds.remove(clothingId);
            Toast.makeText(this, "Item unlocked", Toast.LENGTH_SHORT).show();
        } else {
            lockedClothingIds.add(clothingId);
            Toast.makeText(this, "Item locked for Roulette", Toast.LENGTH_SHORT).show();
        }
        updateLockVisual(clothingId, view);
    }

    private void updateLockVisual(String clothingId, ImageView view) {
        if (lockedClothingIds.contains(clothingId)) {
            GradientDrawable border = new GradientDrawable();
            border.setColor(Color.TRANSPARENT);
            border.setStroke((int) (2 * getResources().getDisplayMetrics().density), Color.parseColor("#2A9599"));
            border.setCornerRadius(16f);
            view.setBackground(border);
        } else {
            view.setBackground(null);
        }
    }

    // ==========================================
    // 3. FITCHECK ROULETTE (BUTTON + SHAKE)
    // ==========================================

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;

        float gX = event.values[0] / SensorManager.GRAVITY_EARTH;
        float gY = event.values[1] / SensorManager.GRAVITY_EARTH;
        float gZ = event.values[2] / SensorManager.GRAVITY_EARTH;
        float gForce = (float) Math.sqrt(gX * gX + gY * gY + gZ * gZ);

        if (gForce > SHAKE_THRESHOLD_G) {
            long now = System.currentTimeMillis();
            if (now - lastShakeTimestamp > SHAKE_COOLDOWN_MS) {
                lastShakeTimestamp = now;
                runFitcheckRoulette();
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not used
    }

    private void runFitcheckRoulette() {
        if (allClothingItems.isEmpty()) {
            Toast.makeText(this, "Add clothes to your wardrobe first!", Toast.LENGTH_SHORT).show();
            return;
        }

        // Remove only unlocked items from the canvas
        List<String> toRemove = new ArrayList<>();
        Set<String> lockedCategories = new HashSet<>();
        for (Map.Entry<String, PlacedItem> entry : placedItems.entrySet()) {
            if (lockedClothingIds.contains(entry.getKey())) {
                if (entry.getValue().item.getCategory() != null) {
                    lockedCategories.add(entry.getValue().item.getCategory());
                }
            } else {
                toRemove.add(entry.getKey());
            }
        }
        for (String id : toRemove) {
            removeItemFromCanvas(id);
        }

        // Group user's wardrobe by category
        Map<String, List<ClothingItem>> byCategory = new HashMap<>();
        for (ClothingItem item : allClothingItems) {
            if (item.getCategory() == null) continue;
            byCategory.computeIfAbsent(item.getCategory(), k -> new ArrayList<>()).add(item);
        }

        Random random = new Random();
        int canvasW = Math.max(canvas.getWidth(), 600);
        int canvasH = Math.max(canvas.getHeight(), 800);
        int centerX = Math.max(20, (canvasW / 2) - 180);

        // Pick either a One-Piece/Dress OR a Top + Bottom combination
        List<ClothingItem> dresses = byCategory.get("Dresses & One-Pieces");
        boolean pickDress = dresses != null && !dresses.isEmpty()
                && !lockedCategories.contains("Dresses & One-Pieces")
                && !lockedCategories.contains("Men's Tops")
                && !lockedCategories.contains("Women's Tops")
                && !lockedCategories.contains("Men's Bottoms")
                && !lockedCategories.contains("Women's Bottoms")
                && random.nextBoolean();

        if (pickDress) {
            ClothingItem dress = dresses.get(random.nextInt(dresses.size()));
            addItemToCanvas(dress, centerX, (int) (canvasH * 0.15));
        } else {
            // Pick a Top (Men's or Women's) if no top is locked
            if (!lockedCategories.contains("Men's Tops") && !lockedCategories.contains("Women's Tops")) {
                List<ClothingItem> tops = new ArrayList<>();
                if (byCategory.containsKey("Men's Tops")) tops.addAll(byCategory.get("Men's Tops"));
                if (byCategory.containsKey("Women's Tops")) tops.addAll(byCategory.get("Women's Tops"));
                if (!tops.isEmpty()) {
                    addItemToCanvas(tops.get(random.nextInt(tops.size())), centerX, (int) (canvasH * 0.08));
                }
            }

            // Pick a Bottom (Men's or Women's) if no bottom is locked
            if (!lockedCategories.contains("Men's Bottoms") && !lockedCategories.contains("Women's Bottoms")) {
                List<ClothingItem> bottoms = new ArrayList<>();
                if (byCategory.containsKey("Men's Bottoms")) bottoms.addAll(byCategory.get("Men's Bottoms"));
                if (byCategory.containsKey("Women's Bottoms")) bottoms.addAll(byCategory.get("Women's Bottoms"));
                if (!bottoms.isEmpty()) {
                    addItemToCanvas(bottoms.get(random.nextInt(bottoms.size())), centerX, (int) (canvasH * 0.40));
                }
            }
        }

        // Pick Footwear if available and unlocked
        if (!lockedCategories.contains("Footwear") && byCategory.containsKey("Footwear")) {
            List<ClothingItem> shoes = byCategory.get("Footwear");
            if (shoes != null && !shoes.isEmpty()) {
                addItemToCanvas(shoes.get(random.nextInt(shoes.size())), centerX, (int) (canvasH * 0.70));
            }
        }

        // Optionally add 1 Accessory if available and unlocked
        if (!lockedCategories.contains("Accessories") && byCategory.containsKey("Accessories") && random.nextBoolean()) {
            List<ClothingItem> acc = byCategory.get("Accessories");
            if (acc != null && !acc.isEmpty()) {
                addItemToCanvas(acc.get(random.nextInt(acc.size())), Math.min(canvasW - 260, centerX + 220), (int) (canvasH * 0.12));
            }
        }

        Toast.makeText(this, "Fitcheck Roulette spun!", Toast.LENGTH_SHORT).show();
    }

    // ==========================================
    // 4. FOLDER SELECTION & OPTION 1 OUTFIT SAVE
    // ==========================================

    private void showFolderDialog() {
        List<String> optionLabels = new ArrayList<>();
        for (Folder f : userFolders) {
            optionLabels.add(f.getFolderName());
        }
        optionLabels.add("+ Create new folder");

        String[] options = optionLabels.toArray(new String[0]);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Select Folder (" + selectedFolderName + ")")
                .setItems(options, (d, which) -> {
                    if (which == userFolders.size()) {
                        showCreateFolderDialog();
                    } else {
                        Folder chosen = userFolders.get(which);
                        selectedFolderId = chosen.getId();
                        selectedFolderName = chosen.getFolderName();
                        Toast.makeText(this, "Folder set to: " + selectedFolderName, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showCreateFolderDialog() {
        EditText input = new EditText(this);
        input.setHint("Folder name (e.g., Formal Attire)");
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        FrameLayout container = new FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Create new folder")
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String folderName = input.getText().toString().trim();
                    if (folderName.isEmpty()) return;

                    Folder newFolder = new Folder(folderName);
                    FirestoreRepository.getInstance().createFolder(
                            userId,
                            newFolder,
                            docRef -> {
                                newFolder.setId(docRef.getId());
                                userFolders.add(newFolder);
                                selectedFolderId = docRef.getId();
                                selectedFolderName = folderName;
                                Toast.makeText(this, "Folder \"" + folderName + "\" created!", Toast.LENGTH_SHORT).show();
                            },
                            e -> Toast.makeText(this, "Failed to create folder: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                    );
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveOutfitToFirestore() {
        if (placedItems.isEmpty()) {
            Toast.makeText(this, "Place at least one item on the canvas first!", Toast.LENGTH_SHORT).show();
            return;
        }

        // Build Option 1 Map: clothingID -> OutfitItemInfo(Category, imageURL)
        Map<String, OutfitItemInfo> itemsMap = new HashMap<>();
        for (Map.Entry<String, PlacedItem> entry : placedItems.entrySet()) {
            String clothingId = entry.getKey();
            ClothingItem item = entry.getValue().item;

            OutfitItemInfo info = new OutfitItemInfo(
                    item.getCategory() != null ? item.getCategory() : "",
                    item.getImageURL() != null ? item.getImageURL() : ""
            );
            itemsMap.put(clothingId, info);
        }

        DocumentReference folderRef = (selectedFolderId != null && !selectedFolderId.isEmpty())
                ? FirestoreRepository.getInstance().getFolderRef(userId, selectedFolderId)
                : null;

        if (editingOutfitId != null && !editingOutfitId.isEmpty()) {
            // Update existing Option 1 outfit document
            Map<String, Object> updates = new HashMap<>();
            updates.put(FirestoreReferences.ITEMS_FIELD, itemsMap);
            updates.put(FirestoreReferences.FOLDER_ID_FIELD, folderRef);

            FirestoreRepository.getInstance().updateOutfit(
                    userId,
                    editingOutfitId,
                    updates,
                    aVoid -> showSaveSuccessDialog(),
                    e -> Toast.makeText(this, "Failed to update outfit: " + e.getMessage(), Toast.LENGTH_SHORT).show()
            );
        } else {
            // Create new Option 1 outfit document in Users/{userId}/Outfits
            Outfit newOutfit = new Outfit(folderRef, itemsMap);
            newOutfit.setCreatedAt(Timestamp.now());

            FirestoreRepository.getInstance().createOutfit(
                    userId,
                    newOutfit,
                    docRef -> {
                        editingOutfitId = docRef.getId();
                        showSaveSuccessDialog();
                    },
                    e -> Toast.makeText(this, "Failed to save outfit: " + e.getMessage(), Toast.LENGTH_SHORT).show()
            );
        }
    }

    private void showSaveSuccessDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Outfit saved")
                .setMessage("Your outfit has been saved" +
                        (selectedFolderId != null ? " to \"" + selectedFolderName + "\"." : "."))
                .setPositiveButton("OK", (d, w) -> finish())
                .show();
    }

    private void showDiscardDialog() {
        if (placedItems.isEmpty()) {
            finish();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setMessage("Discard outfit?")
                .setPositiveButton("Yes", (d, w) -> finish())
                .setNegativeButton("No", null)
                .show();
    }
}