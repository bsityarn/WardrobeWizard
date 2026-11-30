package com.example.wardrobewizard;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

public class ClothingItem {
    @Exclude
    private String id;

    @PropertyName("Brand")
    private String brand;

    @PropertyName("Category")
    private String category;

    @PropertyName("subCategory")
    private String subCategory;

    @PropertyName("Description")
    private String description;

    @PropertyName("imageURL")
    private String imageURL;

    @PropertyName("createdAt")
    private Timestamp createdAt;

    public ClothingItem() {
        // Required empty constructor for Firestore
    }

    public ClothingItem(String brand, String category, String subCategory, String description, String imageURL) {
        this.brand = brand;
        this.category = category;
        this.subCategory = subCategory;
        this.description = description;
        this.imageURL = imageURL;
        this.createdAt = Timestamp.now();
    }

    @Exclude
    public String getId() {
        return id;
    }

    @Exclude
    public void setId(String id) {
        this.id = id;
    }

    @PropertyName("Brand")
    public String getBrand() {
        return brand;
    }

    @PropertyName("Brand")
    public void setBrand(String brand) {
        this.brand = brand;
    }

    @PropertyName("Category")
    public String getCategory() {
        return category;
    }

    @PropertyName("Category")
    public void setCategory(String category) {
        this.category = category;
    }

    @PropertyName("subCategory")
    public String getSubCategory() {
        return subCategory;
    }

    @PropertyName("subCategory")
    public void setSubCategory(String subCategory) {
        this.subCategory = subCategory;
    }

    @PropertyName("Description")
    public String getDescription() {
        return description;
    }

    @PropertyName("Description")
    public void setDescription(String description) {
        this.description = description;
    }

    @PropertyName("imageURL")
    public String getImageURL() {
        return imageURL;
    }

    @PropertyName("imageURL")
    public void setImageURL(String imageURL) {
        this.imageURL = imageURL;
    }

    @PropertyName("createdAt")
    public Timestamp getCreatedAt() {
        return createdAt;
    }

    @PropertyName("createdAt")
    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
