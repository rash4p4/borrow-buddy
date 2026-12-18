package com.example.data.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * SQLite schema and migration helper for Borrow Buddy local storage.
 * Enforces foreign keys and creates normalized relational tables with indexes.
 */
public class BorrowBuddyDbHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "borrow_buddy.db";
    public static final int DATABASE_VERSION = 1;

    // Table names
    public static final String TABLE_USERS = "users";
    public static final String TABLE_CATEGORIES = "categories";
    public static final String TABLE_ITEMS = "items";
    public static final String TABLE_BORROW_REQUESTS = "borrow_requests";
    public static final String TABLE_BORROW_RECORDS = "borrow_records";

    // Users columns
    public static final String COL_ID = "id";
    public static final String COL_FULL_NAME = "full_name";
    public static final String COL_EMAIL = "email";
    public static final String COL_PHONE = "phone";
    public static final String COL_DEPARTMENT = "department";
    public static final String COL_PASSWORD_HASH = "password_hash";
    public static final String COL_CREATED_AT = "created_at";

    // Categories columns
    public static final String COL_CATEGORY_NAME = "name";

    // Items columns
    public static final String COL_OWNER_ID = "owner_id";
    public static final String COL_CATEGORY_ID = "category_id";
    public static final String COL_TITLE = "title";
    public static final String COL_DESCRIPTION = "description";
    public static final String COL_IMAGE_PATH = "image_path";
    public static final String COL_IS_AVAILABLE = "is_available";

    // BorrowRequests columns
    public static final String COL_ITEM_ID = "item_id";
    public static final String COL_BORROWER_ID = "borrower_id";
    public static final String COL_EXPECTED_RETURN_DATE = "expected_return_date";
    public static final String COL_STATUS = "status";
    public static final String COL_REQUESTED_AT = "requested_at";
    public static final String COL_RESPONDED_AT = "responded_at";

    // BorrowRecords columns
    public static final String COL_REQUEST_ID = "request_id";
    public static final String COL_BORROWED_AT = "borrowed_at";
    public static final String COL_RETURNED_AT = "returned_at";

    public BorrowBuddyDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("PRAGMA foreign_keys=ON;");

        db.execSQL("CREATE TABLE " + TABLE_USERS + " ("
                + COL_ID + " TEXT PRIMARY KEY, "
                + COL_FULL_NAME + " TEXT NOT NULL, "
                + COL_EMAIL + " TEXT NOT NULL UNIQUE, "
                + COL_PHONE + " TEXT NOT NULL, "
                + COL_DEPARTMENT + " TEXT NOT NULL, "
                + COL_PASSWORD_HASH + " TEXT NOT NULL, "
                + COL_CREATED_AT + " INTEGER NOT NULL"
                + ");");

        db.execSQL("CREATE TABLE " + TABLE_CATEGORIES + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_CATEGORY_NAME + " TEXT NOT NULL UNIQUE"
                + ");");

        db.execSQL("CREATE TABLE " + TABLE_ITEMS + " ("
                + COL_ID + " TEXT PRIMARY KEY, "
                + COL_OWNER_ID + " TEXT NOT NULL, "
                + COL_CATEGORY_ID + " INTEGER NOT NULL, "
                + COL_TITLE + " TEXT NOT NULL, "
                + COL_DESCRIPTION + " TEXT NOT NULL, "
                + COL_IMAGE_PATH + " TEXT, "
                + COL_IS_AVAILABLE + " INTEGER NOT NULL DEFAULT 1, "
                + COL_CREATED_AT + " INTEGER NOT NULL, "
                + "FOREIGN KEY(" + COL_OWNER_ID + ") REFERENCES " + TABLE_USERS + "(" + COL_ID + ") ON DELETE CASCADE, "
                + "FOREIGN KEY(" + COL_CATEGORY_ID + ") REFERENCES " + TABLE_CATEGORIES + "(" + COL_ID + ") ON DELETE RESTRICT"
                + ");");

        db.execSQL("CREATE TABLE " + TABLE_BORROW_REQUESTS + " ("
                + COL_ID + " TEXT PRIMARY KEY, "
                + COL_ITEM_ID + " TEXT NOT NULL, "
                + COL_BORROWER_ID + " TEXT NOT NULL, "
                + COL_EXPECTED_RETURN_DATE + " TEXT NOT NULL, "
                + COL_STATUS + " TEXT NOT NULL, "
                + COL_REQUESTED_AT + " INTEGER NOT NULL, "
                + COL_RESPONDED_AT + " INTEGER, "
                + "FOREIGN KEY(" + COL_ITEM_ID + ") REFERENCES " + TABLE_ITEMS + "(" + COL_ID + ") ON DELETE CASCADE, "
                + "FOREIGN KEY(" + COL_BORROWER_ID + ") REFERENCES " + TABLE_USERS + "(" + COL_ID + ") ON DELETE CASCADE"
                + ");");

        db.execSQL("CREATE TABLE " + TABLE_BORROW_RECORDS + " ("
                + COL_ID + " TEXT PRIMARY KEY, "
                + COL_REQUEST_ID + " TEXT NOT NULL UNIQUE, "
                + COL_ITEM_ID + " TEXT NOT NULL, "
                + COL_OWNER_ID + " TEXT NOT NULL, "
                + COL_BORROWER_ID + " TEXT NOT NULL, "
                + COL_BORROWED_AT + " INTEGER NOT NULL, "
                + COL_EXPECTED_RETURN_DATE + " TEXT NOT NULL, "
                + COL_RETURNED_AT + " INTEGER, "
                + COL_STATUS + " TEXT NOT NULL, "
                + "FOREIGN KEY(" + COL_REQUEST_ID + ") REFERENCES " + TABLE_BORROW_REQUESTS + "(" + COL_ID + ") ON DELETE CASCADE, "
                + "FOREIGN KEY(" + COL_ITEM_ID + ") REFERENCES " + TABLE_ITEMS + "(" + COL_ID + ") ON DELETE CASCADE, "
                + "FOREIGN KEY(" + COL_OWNER_ID + ") REFERENCES " + TABLE_USERS + "(" + COL_ID + ") ON DELETE CASCADE, "
                + "FOREIGN KEY(" + COL_BORROWER_ID + ") REFERENCES " + TABLE_USERS + "(" + COL_ID + ") ON DELETE CASCADE"
                + ");");

        // Indexes for fast filtering and foreign-key lookups
        db.execSQL("CREATE INDEX idx_items_owner_id ON " + TABLE_ITEMS + "(" + COL_OWNER_ID + ");");
        db.execSQL("CREATE INDEX idx_items_category_id ON " + TABLE_ITEMS + "(" + COL_CATEGORY_ID + ");");
        db.execSQL("CREATE INDEX idx_items_available ON " + TABLE_ITEMS + "(" + COL_IS_AVAILABLE + ");");
        db.execSQL("CREATE INDEX idx_requests_item_id ON " + TABLE_BORROW_REQUESTS + "(" + COL_ITEM_ID + ");");
        db.execSQL("CREATE INDEX idx_requests_borrower_id ON " + TABLE_BORROW_REQUESTS + "(" + COL_BORROWER_ID + ");");
        db.execSQL("CREATE INDEX idx_requests_status ON " + TABLE_BORROW_REQUESTS + "(" + COL_STATUS + ");");
        db.execSQL("CREATE INDEX idx_records_item_id ON " + TABLE_BORROW_RECORDS + "(" + COL_ITEM_ID + ");");
        db.execSQL("CREATE INDEX idx_records_borrower_id ON " + TABLE_BORROW_RECORDS + "(" + COL_BORROWER_ID + ");");
        db.execSQL("CREATE INDEX idx_records_owner_id ON " + TABLE_BORROW_RECORDS + "(" + COL_OWNER_ID + ");");

        seedDefaultCategories(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_BORROW_RECORDS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_BORROW_REQUESTS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_ITEMS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CATEGORIES);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        onCreate(db);
    }

    private void seedDefaultCategories(SQLiteDatabase db) {
        String[] categories = new String[] {
                "Books",
                "Calculators",
                "Electronics",
                "Tools",
                "Sports"
        };
        for (String name : categories) {
            ContentValues cv = new ContentValues();
            cv.put(COL_CATEGORY_NAME, name);
            db.insert(TABLE_CATEGORIES, null, cv);
        }
    }
}
