package com.example.wardrobewizard;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Query;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private String userId;
    private TextView textViewGreeting;

    private FrameLayout[] outfitContainers;
    private ImageView[] recentItemViews;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SessionManager session = new SessionManager(this);
        userId = session.getUserId();
        if (userId == null || userId.isEmpty()) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        textViewGreeting = findViewById(R.id.textViewGreeting);
        textViewGreeting.setText("Hi " + session.getUserName());

        outfitContainers = new FrameLayout[]{
                findViewById(R.id.outfitContainer1),
                findViewById(R.id.outfitContainer2),
                findViewById(R.id.outfitContainer3)
        };

        recentItemViews = new ImageView[]{
                findViewById(R.id.imageItem1),
                findViewById(R.id.imageItem2),
                findViewById(R.id.imageItem3)
        };

        // Bottom Navigation
        findViewById(R.id.navAdd).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AddItemActivity.class)));

        findViewById(R.id.navWardrobe).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, WardrobeActivity.class)));

        findViewById(R.id.navOutfits).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, OutfitsActivity.class)));

        findViewById(R.id.navProfile).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ProfileActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (userId != null && !userId.isEmpty()) {
            // Refresh greeting name in case user updated it in ProfileActivity
            String latestName = new SessionManager(this).getUserName();
            textViewGreeting.setText("Hi " + latestName);

            loadRecentOutfits();
            loadRecentItems();
        }
    }

    private void loadRecentOutfits() {
        FirestoreRepository.getInstance()
                .getOutfitsCollection(userId)
                .orderBy(FirestoreReferences.CREATED_AT_FIELD, Query.Direction.DESCENDING)
                .limit(3)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<DocumentSnapshot> docs = snapshot.getDocuments();
                    for (int i = 0; i < outfitContainers.length; i++) {
                        FrameLayout container = outfitContainers[i];
                        container.removeAllViews();

                        if (i < docs.size()) {
                            DocumentSnapshot doc = docs.get(i);
                            Outfit outfit = doc.toObject(Outfit.class);
                            if (outfit != null) {
                                outfit.setId(doc.getId());
                                renderOutfitCollage(container, outfit);
                                container.setOnClickListener(v -> {
                                    Intent intent = new Intent(MainActivity.this, StylingStudioActivity.class);
                                    intent.putExtra("outfitId", outfit.getId());
                                    if (outfit.getFolderID() != null) {
                                        intent.putExtra("folderId", outfit.getFolderID().getId());
                                    }
                                    startActivity(intent);
                                });
                            }
                        } else {
                            // Empty slot placeholder
                            ImageView placeholder = new ImageView(this);
                            placeholder.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                            placeholder.setImageResource(android.R.drawable.ic_menu_gallery);
                            container.addView(placeholder, new FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                            ));
                            container.setOnClickListener(v ->
                                    startActivity(new Intent(MainActivity.this, StylingStudioActivity.class)));
                        }
                    }
                });
    }

    private void renderOutfitCollage(FrameLayout container, Outfit outfit) {
        if (outfit.getItems() == null || outfit.getItems().isEmpty()) return;

        List<OutfitItemInfo> infos = new ArrayList<>(outfit.getItems().values());
        int count = infos.size();
        int thumbSize = (int) ((count <= 2 ? 76 : 60) * getResources().getDisplayMetrics().density);

        for (int i = 0; i < count; i++) {
            OutfitItemInfo info = infos.get(i);
            ImageView iv = new ImageView(this);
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
            int col = i % 2;
            int row = i / 2;
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.leftMargin = (int) ((col * 60 + 6) * getResources().getDisplayMetrics().density);
            lp.topMargin = (int) ((row * 48 + 8) * getResources().getDisplayMetrics().density);

            container.addView(iv, lp);
        }
    }

    private void loadRecentItems() {
        FirestoreRepository.getInstance()
                .getClothingCollection(userId)
                .orderBy(FirestoreReferences.CREATED_AT_FIELD, Query.Direction.DESCENDING)
                .limit(3)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<DocumentSnapshot> docs = snapshot.getDocuments();
                    for (int i = 0; i < recentItemViews.length; i++) {
                        ImageView iv = recentItemViews[i];
                        if (i < docs.size()) {
                            ClothingItem item = docs.get(i).toObject(ClothingItem.class);
                            if (item != null && item.getImageURL() != null && !item.getImageURL().isEmpty()) {
                                File imgFile = new File(item.getImageURL());
                                if (imgFile.exists()) {
                                    iv.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
                                } else {
                                    iv.setImageResource(android.R.drawable.ic_menu_gallery);
                                }
                            } else {
                                iv.setImageResource(android.R.drawable.ic_menu_gallery);
                            }
                            iv.setOnClickListener(v ->
                                    startActivity(new Intent(MainActivity.this, WardrobeActivity.class)));
                        } else {
                            iv.setImageResource(android.R.drawable.ic_menu_gallery);
                            iv.setOnClickListener(v ->
                                    startActivity(new Intent(MainActivity.this, AddItemActivity.class)));
                        }
                    }
                });
    }
}