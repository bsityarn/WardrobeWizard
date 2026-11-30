package com.example.wardrobewizard;

public class FirestoreReferences {
    // Top-level collections
    public static final String USERS_COLLECTION = "Users";

    // Subcollections
    public static final String CLOTHING_COLLECTION = "Clothing";
    public static final String FOLDERS_COLLECTION = "Folders";
    public static final String OUTFITS_COLLECTION = "Outfits";

    // User Fields
    public static final String FIRSTNAME_FIELD = "firstname";
    public static final String LASTNAME_FIELD = "lastname";
    public static final String BIRTHDAY_FIELD = "birthday";
    public static final String PASSWORD_FIELD = "password";
    public static final String GENDER_FIELD = "gender";
    public static final String PROFILE_PICTURE_FIELD = "profilePicture";
    public static final String EMAIL_FIELD = "email";

    // Clothing Fields
    public static final String BRAND_FIELD = "Brand";
    public static final String CATEGORY_FIELD = "Category";
    public static final String SUB_CATEGORY_FIELD = "subCategory";
    public static final String DESCRIPTION_FIELD = "Description";
    public static final String IMAGE_URL_FIELD = "imageURL";
    public static final String CREATED_AT_FIELD = "createdAt";

    // Folder Fields
    public static final String FOLDER_NAME_FIELD = "folderName";

    // Outfit Fields
    public static final String FOLDER_ID_FIELD = "folderID";
    public static final String ITEMS_FIELD = "items";
}
