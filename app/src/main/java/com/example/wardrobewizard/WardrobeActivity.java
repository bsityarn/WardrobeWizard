package com.example.wardrobewizard;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** "My Wardrobe" screen - connected to Firestore Users/{userId}/Clothing. */
public class WardrobeActivity extends AppCompatActivity {

    private static final String[] FILTERS = {
            "All",
            "Men's Tops",
            "Men's Bottoms",
            "Outerwear & Suits",
            "Footwear",
            "Accessories",
            "Women's Tops",
            "Women's Bottoms",
            "Dresses & One-Pieces"
    };

    private final List<ClothingItem> allClothingItems = new ArrayList<>();
    private WardrobeItemAdapter adapter;
    private RecyclerView rvWardrobe;
    private View layoutEmpty;

    private String userId;
    private String currentFilter = "All";
    private boolean sortNewestFirst = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_wardrobe);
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

        rvWardrobe = findViewById(R.id.rvWardrobe);
        layoutEmpty = findViewById(R.id.layoutWardrobeEmpty);

        findViewById(R.id.btnWardrobeBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnWardrobeSort).setOnClickListener(v -> toggleSortOrder());
        findViewById(R.id.btnOpenStylingStudio).setOnClickListener(v ->
                startActivity(new Intent(this, StylingStudioActivity.class)));

        rvWardrobe.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new WardrobeItemAdapter(new ArrayList<>(), R.layout.item_wardrobe_tile, this::showItemDialog);
        rvWardrobe.setAdapter(adapter);

        setupChips();
        loadClothingFromFirestore();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (userId != null && !userId.isEmpty()) {
            loadClothingFromFirestore();
        }
    }

    private void setupChips() {
        ChipGroup group = findViewById(R.id.chipGroupWardrobe);
        group.removeAllViews();
        for (int i = 0; i < FILTERS.length; i++) {
            String filter = FILTERS[i];
            Chip chip = new Chip(this);
            chip.setText(filter);
            chip.setCheckable(true);
            chip.setCheckedIconVisible(false);
            chip.setChipBackgroundColorResource(R.color.wardrobe_chip_bg);
            chip.setTypeface(ResourcesCompat.getFont(this, R.font.didact_gothic));
            chip.setOnCheckedChangeListener((b, isChecked) -> {
                if (isChecked) {
                    currentFilter = filter;
                    applyFilterAndSort();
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
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        ClothingItem item = doc.toObject(ClothingItem.class);
                        if (item != null) {
                            item.setId(doc.getId());
                            allClothingItems.add(item);
                        }
                    }
                    applyFilterAndSort();
                },
                e -> Toast.makeText(this, "Failed to load wardrobe: " + e.getMessage(), Toast.LENGTH_SHORT).show()
        );
    }

    private void toggleSortOrder() {
        sortNewestFirst = !sortNewestFirst;
        Toast.makeText(
                this,
                sortNewestFirst ? "Sorted by most recent" : "Sorted by oldest first",
                Toast.LENGTH_SHORT
        ).show();
        applyFilterAndSort();
    }

    private void applyFilterAndSort() {
        List<ClothingItem> filtered = new ArrayList<>();
        for (ClothingItem item : allClothingItems) {
            if ("All".equals(currentFilter) || currentFilter.equalsIgnoreCase(item.getCategory())) {
                filtered.add(item);
            }
        }

        Collections.sort(filtered, (a, b) -> {
            if (a.getCreatedAt() == null || b.getCreatedAt() == null) return 0;
            int cmp = a.getCreatedAt().compareTo(b.getCreatedAt());
            return sortNewestFirst ? -cmp : cmp;
        });

        adapter.updateData(filtered);
        boolean empty = filtered.isEmpty();
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rvWardrobe.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void showItemDialog(ClothingItem item) {
        View view = getLayoutInflater().inflate(R.layout.dialog_wardrobe_item, null);

        ImageView ivDialog = view.findViewById(R.id.ivDialogItem);
        if (ivDialog != null && item.getImageURL() != null && !item.getImageURL().isEmpty()) {
            File imgFile = new File(item.getImageURL());
            if (imgFile.exists()) {
                ivDialog.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
            }
        }

        EditText etBrand = view.findViewById(R.id.etItemBrand);
        EditText etCategory = view.findViewById(R.id.etItemCategory);
        EditText etDescription = view.findViewById(R.id.etItemDescription);

        etBrand.setText(item.getBrand());
        String categoryLabel = item.getSubCategory() != null && !item.getSubCategory().isEmpty()
                ? item.getCategory() + " (" + item.getSubCategory() + ")"
                : item.getCategory();
        etCategory.setText(categoryLabel);
        etDescription.setText(item.getDescription());

        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setView(view).create();

        // SAVE EDITS TO FIRESTORE
        view.findViewById(R.id.btnItemSave).setOnClickListener(v -> {
            String updatedBrand = etBrand.getText().toString().trim();
            String updatedDesc = etDescription.getText().toString().trim();

            if (updatedBrand.isEmpty()) {
                etBrand.setError("Brand cannot be empty");
                return;
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put(FirestoreReferences.BRAND_FIELD, updatedBrand);
            updates.put(FirestoreReferences.DESCRIPTION_FIELD, updatedDesc);

            FirestoreRepository.getInstance().updateClothingItem(
                    userId,
                    item.getId(),
                    updates,
                    aVoid -> {
                        item.setBrand(updatedBrand);
                        item.setDescription(updatedDesc);
                        applyFilterAndSort();
                        Toast.makeText(this, "Item updated!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    },
                    e -> Toast.makeText(this, "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show()
            );
        });

        // DELETE FROM FIRESTORE & LOCAL STORAGE
        view.findViewById(R.id.btnItemDelete).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(this)
                        .setMessage("Delete this item from your wardrobe?")
                        .setPositiveButton("Yes", (d, w) -> {
                            FirestoreRepository.getInstance().deleteClothingItem(
                                    userId,
                                    item.getId(),
                                    aVoid -> {
                                        // Clean up the local PNG file to free device storage
                                        if (item.getImageURL() != null && !item.getImageURL().isEmpty()) {
                                            File localFile = new File(item.getImageURL());
                                            if (localFile.exists()) {
                                                localFile.delete();
                                            }
                                        }
                                        allClothingItems.remove(item);
                                        applyFilterAndSort();
                                        Toast.makeText(this, "Item deleted.", Toast.LENGTH_SHORT).show();
                                        dialog.dismiss();
                                    },
                                    e -> Toast.makeText(this, "Delete failed: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                            );
                        })
                        .setNegativeButton("No", null)
                        .show());

        dialog.show();
    }
}