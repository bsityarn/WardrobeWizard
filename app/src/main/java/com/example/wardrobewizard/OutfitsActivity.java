package com.example.wardrobewizard;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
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
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OutfitsActivity extends AppCompatActivity {

    private static final String ALL_OUTFITS_CHIP = "All Outfits";

    private String userId;
    private final List<Folder> userFolders = new ArrayList<>();
    private final Map<String, String> folderNameById = new HashMap<>();
    private final List<Outfit> allOutfits = new ArrayList<>();

    private String selectedFolderId = null; // null means "All Outfits"

    private OutfitAdapter adapter;
    private TextView emptyState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_outfits);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        userId = new SessionManager(this).getUserId();
        if (userId == null || userId.isEmpty()) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        emptyState = findViewById(R.id.tvEmptyOutfits);

        RecyclerView recycler = findViewById(R.id.rvOutfits);
        recycler.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new OutfitAdapter(new ArrayList<>());
        recycler.setAdapter(adapter);

        findViewById(R.id.btnOutfitsBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnCreateFolder).setOnClickListener(v -> showCreateFolderDialog());

        loadFoldersAndOutfits();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (userId != null && !userId.isEmpty()) {
            loadFoldersAndOutfits();
        }
    }

    private void loadFoldersAndOutfits() {
        FirestoreRepository.getInstance().getFolders(
                userId,
                folderSnapshot -> {
                    userFolders.clear();
                    folderNameById.clear();
                    for (DocumentSnapshot doc : folderSnapshot.getDocuments()) {
                        Folder folder = doc.toObject(Folder.class);
                        if (folder != null) {
                            folder.setId(doc.getId());
                            userFolders.add(folder);
                            folderNameById.put(folder.getId(), folder.getFolderName());
                        }
                    }
                    setupFolderChips();
                    loadOutfitsFromFirestore();
                },
                e -> {
                    setupFolderChips();
                    loadOutfitsFromFirestore();
                }
        );
    }

    private void loadOutfitsFromFirestore() {
        FirestoreRepository.getInstance().getOutfits(
                userId,
                outfitSnapshot -> {
                    allOutfits.clear();
                    for (DocumentSnapshot doc : outfitSnapshot.getDocuments()) {
                        Outfit outfit = doc.toObject(Outfit.class);
                        if (outfit != null) {
                            outfit.setId(doc.getId());
                            allOutfits.add(outfit);
                        }
                    }

                    // Sort newest outfits first
                    Collections.sort(allOutfits, (a, b) -> {
                        if (a.getCreatedAt() == null || b.getCreatedAt() == null) return 0;
                        return b.getCreatedAt().compareTo(a.getCreatedAt());
                    });

                    filterOutfitsBySelectedFolder();
                },
                e -> Toast.makeText(this, "Failed to load outfits: " + e.getMessage(), Toast.LENGTH_SHORT).show()
        );
    }

    private void setupFolderChips() {
        ChipGroup group = findViewById(R.id.chipGroupOutfits);
        group.removeAllViews();

        // 1. "All Outfits" default chip
        Chip allChip = createStyledChip(ALL_OUTFITS_CHIP);
        allChip.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                selectedFolderId = null;
                filterOutfitsBySelectedFolder();
            }
        });
        group.addView(allChip);

        boolean matchedPreviousSelection = (selectedFolderId == null);
        if (matchedPreviousSelection) {
            allChip.setChecked(true);
        }

        // 2. Dynamic user folder chips from Firestore
        for (Folder folder : userFolders) {
            Chip chip = createStyledChip(folder.getFolderName());
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (checked) {
                    selectedFolderId = folder.getId();
                    filterOutfitsBySelectedFolder();
                }
            });
            chip.setOnLongClickListener(v -> {
                showRenameFolderDialog(folder);
                return true;
            });
            group.addView(chip);

            if (folder.getId().equals(selectedFolderId)) {
                chip.setChecked(true);
                matchedPreviousSelection = true;
            }
        }

        if (!matchedPreviousSelection) {
            selectedFolderId = null;
            allChip.setChecked(true);
        }
    }

    private Chip createStyledChip(String label) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setChipBackgroundColorResource(R.color.wardrobe_chip_bg);
        chip.setTypeface(ResourcesCompat.getFont(this, R.font.didact_gothic));
        return chip;
    }

    private void filterOutfitsBySelectedFolder() {
        List<Outfit> filtered = new ArrayList<>();
        if (selectedFolderId == null) {
            filtered.addAll(allOutfits);
        } else {
            for (Outfit outfit : allOutfits) {
                if (outfit.getFolderID() != null && selectedFolderId.equals(outfit.getFolderID().getId())) {
                    filtered.add(outfit);
                }
            }
        }
        adapter.setData(filtered);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showCreateFolderDialog() {
        EditText input = new EditText(this);
        input.setHint("Folder name");
        int pad = (int) (22 * getResources().getDisplayMetrics().density);
        FrameLayout container = new FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Create new folder")
                .setView(container)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;

                    Folder newFolder = new Folder(name);
                    FirestoreRepository.getInstance().createFolder(
                            userId,
                            newFolder,
                            docRef -> {
                                Toast.makeText(this, "Folder \"" + name + "\" created!", Toast.LENGTH_SHORT).show();
                                loadFoldersAndOutfits();
                            },
                            e -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                    );
                })
                .show();
    }

    private void showRenameFolderDialog(Folder folder) {
        EditText input = new EditText(this);
        input.setText(folder.getFolderName());
        input.setSelectAllOnFocus(true);
        int pad = (int) (22 * getResources().getDisplayMetrics().density);
        FrameLayout container = new FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Edit folder name")
                .setView(container)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String updatedName = input.getText().toString().trim();
                    if (updatedName.isEmpty()) return;

                    Map<String, Object> updates = new HashMap<>();
                    updates.put(FirestoreReferences.FOLDER_NAME_FIELD, updatedName);

                    FirestoreRepository.getInstance().updateFolder(
                            userId,
                            folder.getId(),
                            updates,
                            aVoid -> {
                                Toast.makeText(this, "Folder renamed!", Toast.LENGTH_SHORT).show();
                                loadFoldersAndOutfits();
                            },
                            e -> Toast.makeText(this, "Rename failed: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                    );
                })
                .show();
    }

    private void openOutfitInStylingStudio(Outfit outfit) {
        Intent intent = new Intent(OutfitsActivity.this, StylingStudioActivity.class);
        intent.putExtra("outfitId", outfit.getId());
        if (outfit.getFolderID() != null) {
            intent.putExtra("folderId", outfit.getFolderID().getId());
        }
        startActivity(intent);
    }

    private void showOutfitMenu(Outfit outfit) {
        String[] options = {"Move to Folder", "Delete Outfit"};
        new MaterialAlertDialogBuilder(this)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showMoveDialog(outfit);
                    } else {
                        confirmDeleteOutfit(outfit);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMoveDialog(Outfit outfit) {
        if (userFolders.isEmpty()) {
            Toast.makeText(this, "Create a folder first using the + button.", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] folderNames = new String[userFolders.size()];
        for (int i = 0; i < userFolders.size(); i++) {
            folderNames[i] = userFolders.get(i).getFolderName();
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Move to Folder")
                .setItems(folderNames, (dialog, which) -> {
                    Folder targetFolder = userFolders.get(which);
                    DocumentReference targetRef = FirestoreRepository.getInstance().getFolderRef(userId, targetFolder.getId());

                    Map<String, Object> updates = new HashMap<>();
                    updates.put(FirestoreReferences.FOLDER_ID_FIELD, targetRef);

                    FirestoreRepository.getInstance().updateOutfit(
                            userId,
                            outfit.getId(),
                            updates,
                            aVoid -> {
                                outfit.setFolderID(targetRef);
                                filterOutfitsBySelectedFolder();
                                Toast.makeText(this, "Moved to " + targetFolder.getFolderName(), Toast.LENGTH_SHORT).show();
                            },
                            e -> Toast.makeText(this, "Move failed: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                    );
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteOutfit(Outfit outfit) {
        new MaterialAlertDialogBuilder(this)
                .setMessage("Delete this outfit?")
                .setPositiveButton("Delete", (d, w) ->
                        FirestoreRepository.getInstance().deleteOutfit(
                                userId,
                                outfit.getId(),
                                aVoid -> {
                                    allOutfits.remove(outfit);
                                    filterOutfitsBySelectedFolder();
                                    Toast.makeText(this, "Outfit deleted.", Toast.LENGTH_SHORT).show();
                                },
                                e -> Toast.makeText(this, "Delete failed: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                        ))
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ==========================================
    // ADAPTER FOR OPTION 1 OUTFIT COLLAGE CARDS
    // ==========================================

    private class OutfitAdapter extends RecyclerView.Adapter<OutfitAdapter.Holder> {
        private final List<Outfit> data = new ArrayList<>();

        OutfitAdapter(List<Outfit> initial) {
            data.addAll(initial);
        }

        void setData(List<Outfit> items) {
            data.clear();
            data.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = getLayoutInflater().inflate(R.layout.item_outfit_card, parent, false);
            return new Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Outfit outfit = data.get(position);

            // Resolve folder display name from folderID DocumentReference
            String folderLabel = "Uncategorized";
            if (outfit.getFolderID() != null) {
                String resolved = folderNameById.get(outfit.getFolderID().getId());
                if (resolved != null) {
                    folderLabel = resolved;
                }
            }
            int itemCount = outfit.getItems() != null ? outfit.getItems().size() : 0;
            holder.folder.setText(folderLabel + " (" + itemCount + " items)");

            // Dynamically render all items from the Option 1 Map<clothingID, OutfitItemInfo>
            holder.previewContainer.removeAllViews();
            if (outfit.getItems() != null && !outfit.getItems().isEmpty()) {
                List<OutfitItemInfo> itemInfos = new ArrayList<>(outfit.getItems().values());
                int count = itemInfos.size();
                int thumbSize = (int) ((count <= 2 ? 78 : 62) * getResources().getDisplayMetrics().density);

                for (int i = 0; i < count; i++) {
                    OutfitItemInfo info = itemInfos.get(i);
                    ImageView iv = new ImageView(OutfitsActivity.this);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);

                    if (info != null && info.getImageURL() != null && !info.getImageURL().isEmpty()) {
                        File imgFile = new File(info.getImageURL());
                        if (imgFile.exists()) {
                            iv.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
                        } else {
                            iv.setImageResource(android.R.drawable.ic_menu_gallery);
                        }
                    } else {
                        iv.setImageResource(android.R.drawable.ic_menu_gallery);
                    }

                    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(thumbSize, thumbSize);
                    // Arrange items cleanly in a 2-column staggered collage inside the card
                    int col = i % 2;
                    int row = i / 2;
                    lp.gravity = Gravity.TOP | Gravity.START;
                    lp.leftMargin = (int) ((col * 64 + 8) * getResources().getDisplayMetrics().density);
                    lp.topMargin = (int) ((row * 44 + 6) * getResources().getDisplayMetrics().density);

                    holder.previewContainer.addView(iv, lp);
                }
            }

            holder.itemView.setOnClickListener(v -> openOutfitInStylingStudio(outfit));
            holder.itemView.setOnLongClickListener(v -> {
                showOutfitMenu(outfit);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final FrameLayout previewContainer;
            final TextView folder;

            Holder(View itemView) {
                super(itemView);
                previewContainer = itemView.findViewById(R.id.outfitPreviewContainer);
                folder = itemView.findViewById(R.id.tvOutfitFolder);
            }
        }
    }
}