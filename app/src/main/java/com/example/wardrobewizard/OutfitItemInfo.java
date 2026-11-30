package com.example.wardrobewizard;

import com.google.firebase.firestore.PropertyName;

public class OutfitItemInfo {
    @PropertyName("Category")
    private String category;

    @PropertyName("imageURL")
    private String imageURL;

    public OutfitItemInfo() {
    }

    public OutfitItemInfo(String category, String imageURL) {
        this.category = category;
        this.imageURL = imageURL;
    }

    @PropertyName("Category")
    public String getCategory() {
        return category;
    }

    @PropertyName("Category")
    public void setCategory(String category) {
        this.category = category;
    }

    @PropertyName("imageURL")
    public String getImageURL() {
        return imageURL;
    }

    @PropertyName("imageURL")
    public void setImageURL(String imageURL) {
        this.imageURL = imageURL;
    }
}
