package com.example.wardrobewizard;

import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.List;

/** Shared adapter for wardrobe grid tiles and Styling Studio thumbnails. */
public class WardrobeItemAdapter extends RecyclerView.Adapter<WardrobeItemAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(ClothingItem item);
    }

    private List<ClothingItem> items;
    private final @LayoutRes int layoutRes;
    private final OnItemClickListener listener;

    public WardrobeItemAdapter(List<ClothingItem> items, @LayoutRes int layoutRes, OnItemClickListener listener) {
        this.items = items;
        this.layoutRes = layoutRes;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(layoutRes, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ClothingItem item = items.get(position);

        if (holder.tvName != null) {
            String label = item.getSubCategory() != null && !item.getSubCategory().isEmpty()
                    ? item.getSubCategory()
                    : item.getCategory();
            if (item.getBrand() != null && !item.getBrand().isEmpty()) {
                label = item.getBrand() + " • " + label;
            }
            holder.tvName.setText(label);
        }

        if (holder.ivImage != null) {
            loadLocalImage(holder.ivImage, item.getImageURL());
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(item);
            }
        });
    }

    private void loadLocalImage(ImageView imageView, String imagePath) {
        if (imagePath != null && !imagePath.isEmpty()) {
            File imgFile = new File(imagePath);
            if (imgFile.exists()) {
                imageView.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
                return;
            }
        }
        imageView.setImageResource(android.R.drawable.ic_menu_gallery);
    }

    @Override
    public int getItemCount() {
        return items != null ? items.size() : 0;
    }

    public void updateData(List<ClothingItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName;
        ImageView ivImage;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvWardrobeItemName);
            ivImage = itemView.findViewById(R.id.ivWardrobeItem);
            if (ivImage == null) {
                ivImage = itemView.findViewById(R.id.ivStudioThumb);
            }
        }
    }
}