package com.example.wardrobewizard;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

import java.util.HashMap;
import java.util.Map;

public class Outfit {
    @Exclude
    private String id;

    @PropertyName("folderID")
    private DocumentReference folderID;

    @PropertyName("createdAt")
    private Timestamp createdAt;

    @PropertyName("items")
    private Map<String, OutfitItemInfo> items;

    public Outfit() {
        this.items = new HashMap<>();
    }

    public Outfit(DocumentReference folderID, Map<String, OutfitItemInfo> items) {
        this.folderID = folderID;
        this.items = items != null ? items : new HashMap<>();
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

    @PropertyName("folderID")
    public DocumentReference getFolderID() {
        return folderID;
    }

    @PropertyName("folderID")
    public void setFolderID(DocumentReference folderID) {
        this.folderID = folderID;
    }

    @PropertyName("createdAt")
    public Timestamp getCreatedAt() {
        return createdAt;
    }

    @PropertyName("createdAt")
    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    @PropertyName("items")
    public Map<String, OutfitItemInfo> getItems() {
        return items;
    }

    @PropertyName("items")
    public void setItems(Map<String, OutfitItemInfo> items) {
        this.items = items;
    }
}
