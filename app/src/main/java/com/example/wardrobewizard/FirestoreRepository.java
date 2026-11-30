package com.example.wardrobewizard;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Map;

public class FirestoreRepository {

    private final FirebaseFirestore db;

    public FirestoreRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    public static FirestoreRepository getInstance() {
        return new FirestoreRepository();
    }

    // ==========================================
    // REFERENCE HELPERS
    // ==========================================

    public CollectionReference getUsersCollection() {
        return db.collection(FirestoreReferences.USERS_COLLECTION);
    }

    public DocumentReference getUserRef(String userId) {
        return getUsersCollection().document(userId);
    }

    public CollectionReference getClothingCollection(String userId) {
        return getUserRef(userId).collection(FirestoreReferences.CLOTHING_COLLECTION);
    }

    public DocumentReference getClothingRef(String userId, String clothingId) {
        return getClothingCollection(userId).document(clothingId);
    }

    public CollectionReference getFoldersCollection(String userId) {
        return getUserRef(userId).collection(FirestoreReferences.FOLDERS_COLLECTION);
    }

    public DocumentReference getFolderRef(String userId, String folderId) {
        return getFoldersCollection(userId).document(folderId);
    }

    public CollectionReference getOutfitsCollection(String userId) {
        return getUserRef(userId).collection(FirestoreReferences.OUTFITS_COLLECTION);
    }

    public DocumentReference getOutfitRef(String userId, String outfitId) {
        return getOutfitsCollection(userId).document(outfitId);
    }

    // ==========================================
    // USER CRUD
    // ==========================================

    /** CREATE: Create a new user (auto-generated ID) */
    public void createUser(User user, OnSuccessListener<DocumentReference> onSuccess, OnFailureListener onFailure) {
        getUsersCollection()
                .add(user)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** CREATE / SET: Create user with explicit ID */
    public void createUserWithId(String userId, User user, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getUserRef(userId)
                .set(user)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Get user profile by userId */
    public void getUser(String userId, OnSuccessListener<DocumentSnapshot> onSuccess, OnFailureListener onFailure) {
        getUserRef(userId)
                .get()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Find user by email and password (for Login) */
    public void getUserByEmailAndPassword(String email, String password, OnCompleteListener<QuerySnapshot> onComplete) {
        getUsersCollection()
                .whereEqualTo(FirestoreReferences.EMAIL_FIELD, email)
                .whereEqualTo(FirestoreReferences.PASSWORD_FIELD, password)
                .get()
                .addOnCompleteListener(onComplete);
    }

    /** READ: Check if user exists by email */
    public void getUserByEmail(String email, OnCompleteListener<QuerySnapshot> onComplete) {
        getUsersCollection()
                .whereEqualTo(FirestoreReferences.EMAIL_FIELD, email)
                .get()
                .addOnCompleteListener(onComplete);
    }

    /** UPDATE: Update user fields */
    public void updateUser(String userId, Map<String, Object> updates, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getUserRef(userId)
                .update(updates)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** DELETE: Delete user account */
    public void deleteUser(String userId, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getUserRef(userId)
                .delete()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    // ==========================================
    // CLOTHING CRUD (Subcollection Users/{userID}/Clothing)
    // ==========================================

    /** CREATE: Add clothing item */
    public void addClothingItem(String userId, ClothingItem item, OnSuccessListener<DocumentReference> onSuccess, OnFailureListener onFailure) {
        getClothingCollection(userId)
                .add(item)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Get all clothing items for user */
    public void getClothingItems(String userId, OnSuccessListener<QuerySnapshot> onSuccess, OnFailureListener onFailure) {
        getClothingCollection(userId)
                .get()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Get clothing items filtered by Category */
    public void getClothingItemsByCategory(String userId, String category, OnSuccessListener<QuerySnapshot> onSuccess, OnFailureListener onFailure) {
        getClothingCollection(userId)
                .whereEqualTo(FirestoreReferences.CATEGORY_FIELD, category)
                .get()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Get single clothing item by ID */
    public void getClothingItem(String userId, String clothingId, OnSuccessListener<DocumentSnapshot> onSuccess, OnFailureListener onFailure) {
        getClothingRef(userId, clothingId)
                .get()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** UPDATE: Update clothing item fields */
    public void updateClothingItem(String userId, String clothingId, Map<String, Object> updates, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getClothingRef(userId, clothingId)
                .update(updates)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** DELETE: Delete clothing item */
    public void deleteClothingItem(String userId, String clothingId, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getClothingRef(userId, clothingId)
                .delete()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    // ==========================================
    // FOLDERS CRUD (Subcollection Users/{userID}/Folders)
    // ==========================================

    /** CREATE: Create folder */
    public void createFolder(String userId, Folder folder, OnSuccessListener<DocumentReference> onSuccess, OnFailureListener onFailure) {
        getFoldersCollection(userId)
                .add(folder)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Get all folders for user */
    public void getFolders(String userId, OnSuccessListener<QuerySnapshot> onSuccess, OnFailureListener onFailure) {
        getFoldersCollection(userId)
                .get()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** UPDATE: Rename/update folder */
    public void updateFolder(String userId, String folderId, Map<String, Object> updates, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getFolderRef(userId, folderId)
                .update(updates)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** DELETE: Delete folder */
    public void deleteFolder(String userId, String folderId, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getFolderRef(userId, folderId)
                .delete()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    // ==========================================
    // OUTFITS CRUD (Subcollection Users/{userID}/Outfits)
    // ==========================================

    /** CREATE: Create outfit */
    public void createOutfit(String userId, Outfit outfit, OnSuccessListener<DocumentReference> onSuccess, OnFailureListener onFailure) {
        getOutfitsCollection(userId)
                .add(outfit)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Get all outfits for user */
    public void getOutfits(String userId, OnSuccessListener<QuerySnapshot> onSuccess, OnFailureListener onFailure) {
        getOutfitsCollection(userId)
                .get()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** READ: Get outfits in a specific folder */
    public void getOutfitsByFolder(String userId, DocumentReference folderRef, OnSuccessListener<QuerySnapshot> onSuccess, OnFailureListener onFailure) {
        getOutfitsCollection(userId)
                .whereEqualTo(FirestoreReferences.FOLDER_ID_FIELD, folderRef)
                .get()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** UPDATE: Update outfit */
    public void updateOutfit(String userId, String outfitId, Map<String, Object> updates, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getOutfitRef(userId, outfitId)
                .update(updates)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    /** DELETE: Delete outfit */
    public void deleteOutfit(String userId, String outfitId, OnSuccessListener<Void> onSuccess, OnFailureListener onFailure) {
        getOutfitRef(userId, outfitId)
                .delete()
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }
}
