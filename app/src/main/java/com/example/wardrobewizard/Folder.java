package com.example.wardrobewizard;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

public class Folder {
    @Exclude
    private String id;

    @PropertyName("folderName")
    private String folderName;

    @PropertyName("createdAt")
    private Timestamp createdAt;

    public Folder() {
        // Required empty constructor for Firestore
    }

    public Folder(String folderName) {
        this.folderName = folderName;
        this.createdAt = Timestamp.now();
    }

    public Folder(String folderName, Timestamp createdAt) {
        this.folderName = folderName;
        this.createdAt = createdAt;
    }

    @Exclude
    public String getId() {
        return id;
    }

    @Exclude
    public void setId(String id) {
        this.id = id;
    }

    @PropertyName("folderName")
    public String getFolderName() {
        return folderName;
    }

    @PropertyName("folderName")
    public void setFolderName(String folderName) {
        this.folderName = folderName;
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
