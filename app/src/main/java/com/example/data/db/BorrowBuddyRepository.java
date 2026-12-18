package com.example.data.db;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.model.BorrowRequest;
import com.example.model.Item;
import com.example.model.User;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Local SQLite repository managing users, categories, items, borrow requests, and borrow records.
 */
public final class BorrowBuddyRepository {

    private static final String PREFS_NAME = "borrow_buddy_prefs";
    private static final String KEY_USER_ID = "logged_in_user_id";

    private static BorrowBuddyRepository instance;

    private final Context appContext;
    private final BorrowBuddyDbHelper dbHelper;
    private final SharedPreferences prefs;

    private BorrowBuddyRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.dbHelper = new BorrowBuddyDbHelper(appContext);
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized BorrowBuddyRepository getInstance(Context context) {
        if (instance == null) {
            instance = new BorrowBuddyRepository(context);
        }
        return instance;
    }

    public static synchronized void resetForTesting() {
        if (instance != null) {
            instance.dbHelper.close();
            instance = null;
        }
    }

    // --- Authentication & Profile ---

    public boolean registerUser(String fullName,
                                String email,
                                String phone,
                                String department,
                                String password) {
        String normalizedEmail = email.trim().toLowerCase(Locale.US);
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        if (emailExists(db, normalizedEmail)) {
            return false;
        }

        String userId = UUID.randomUUID().toString();
        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_ID, userId);
        cv.put(BorrowBuddyDbHelper.COL_FULL_NAME, fullName.trim());
        cv.put(BorrowBuddyDbHelper.COL_EMAIL, normalizedEmail);
        cv.put(BorrowBuddyDbHelper.COL_PHONE, phone.trim());
        cv.put(BorrowBuddyDbHelper.COL_DEPARTMENT, department.trim());
        cv.put(BorrowBuddyDbHelper.COL_PASSWORD_HASH, PasswordHasher.hashPassword(password));
        cv.put(BorrowBuddyDbHelper.COL_CREATED_AT, System.currentTimeMillis());

        long inserted = db.insert(BorrowBuddyDbHelper.TABLE_USERS, null, cv);
        if (inserted != -1) {
            prefs.edit().putString(KEY_USER_ID, userId).apply();
            return true;
        }
        return false;
    }

    public boolean login(String email, String password) {
        String normalizedEmail = email.trim().toLowerCase(Locale.US);
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_USERS,
                new String[] { BorrowBuddyDbHelper.COL_ID, BorrowBuddyDbHelper.COL_PASSWORD_HASH },
                BorrowBuddyDbHelper.COL_EMAIL + " = ?",
                new String[] { normalizedEmail },
                null, null, null)) {
            if (cursor.moveToFirst()) {
                String userId = cursor.getString(0);
                String storedHash = cursor.getString(1);
                if (PasswordHasher.verifyPassword(password, storedHash)) {
                    prefs.edit().putString(KEY_USER_ID, userId).apply();
                    return true;
                }
            }
        }
        return false;
    }

    public void logout() {
        prefs.edit().remove(KEY_USER_ID).apply();
    }

    public User getCurrentUser() {
        String userId = prefs.getString(KEY_USER_ID, null);
        if (userId == null) {
            return null;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_USERS,
                new String[] {
                        BorrowBuddyDbHelper.COL_ID,
                        BorrowBuddyDbHelper.COL_FULL_NAME,
                        BorrowBuddyDbHelper.COL_EMAIL,
                        BorrowBuddyDbHelper.COL_PHONE,
                        BorrowBuddyDbHelper.COL_DEPARTMENT
                },
                BorrowBuddyDbHelper.COL_ID + " = ?",
                new String[] { userId },
                null, null, null)) {
            if (cursor.moveToFirst()) {
                return new User(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getString(4)
                );
            }
        }
        prefs.edit().remove(KEY_USER_ID).apply();
        return null;
    }

    public void updateProfile(String fullName, String phone, String department) {
        User user = getCurrentUser();
        if (user == null) {
            return;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_FULL_NAME, fullName.trim());
        cv.put(BorrowBuddyDbHelper.COL_PHONE, phone.trim());
        cv.put(BorrowBuddyDbHelper.COL_DEPARTMENT, department.trim());
        db.update(
                BorrowBuddyDbHelper.TABLE_USERS,
                cv,
                BorrowBuddyDbHelper.COL_ID + " = ?",
                new String[] { user.getId() }
        );
    }

    // --- Categories ---

    public List<String> getCategories() {
        List<String> categories = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_CATEGORIES,
                new String[] { BorrowBuddyDbHelper.COL_CATEGORY_NAME },
                null, null, null, null,
                BorrowBuddyDbHelper.COL_ID + " ASC")) {
            while (cursor.moveToNext()) {
                categories.add(cursor.getString(0));
            }
        }
        return categories;
    }

    private long resolveCategoryId(SQLiteDatabase db, String categoryName) {
        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_CATEGORIES,
                new String[] { BorrowBuddyDbHelper.COL_ID },
                BorrowBuddyDbHelper.COL_CATEGORY_NAME + " = ?",
                new String[] { categoryName },
                null, null, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }
        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_CATEGORY_NAME, categoryName);
        return db.insert(BorrowBuddyDbHelper.TABLE_CATEGORIES, null, cv);
    }

    // --- Items CRUD ---

    public String saveLocalImage(byte[] jpegBytes) throws IOException {
        File dir = new File(appContext.getFilesDir(), "item_images");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File outFile = new File(dir, UUID.randomUUID().toString() + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(jpegBytes);
        }
        return "file://" + outFile.getAbsolutePath();
    }

    public Item addItem(String title, String description, String categoryName, boolean available) {
        return addItem(title, description, categoryName, available, null);
    }

    public Item addItem(String title,
                        String description,
                        String categoryName,
                        boolean available,
                        String imagePath) {
        User user = getCurrentUser();
        if (user == null) {
            return null;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        long categoryId = resolveCategoryId(db, categoryName);
        String itemId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_ID, itemId);
        cv.put(BorrowBuddyDbHelper.COL_OWNER_ID, user.getId());
        cv.put(BorrowBuddyDbHelper.COL_CATEGORY_ID, categoryId);
        cv.put(BorrowBuddyDbHelper.COL_TITLE, title.trim());
        cv.put(BorrowBuddyDbHelper.COL_DESCRIPTION, description.trim());
        if (imagePath != null && !imagePath.trim().isEmpty()) {
            cv.put(BorrowBuddyDbHelper.COL_IMAGE_PATH, imagePath.trim());
        } else {
            cv.putNull(BorrowBuddyDbHelper.COL_IMAGE_PATH);
        }
        cv.put(BorrowBuddyDbHelper.COL_IS_AVAILABLE, available ? 1 : 0);
        cv.put(BorrowBuddyDbHelper.COL_CREATED_AT, now);

        long inserted = db.insert(BorrowBuddyDbHelper.TABLE_ITEMS, null, cv);
        if (inserted != -1) {
            return findItemById(itemId);
        }
        return null;
    }

    public boolean updateItem(String itemId,
                              String title,
                              String description,
                              String categoryName,
                              boolean available) {
        return updateItem(itemId, title, description, categoryName, available, null, false);
    }

    public boolean updateItem(String itemId,
                              String title,
                              String description,
                              String categoryName,
                              boolean available,
                              String imagePath) {
        return updateItem(itemId, title, description, categoryName, available, imagePath, true);
    }

    private boolean updateItem(String itemId,
                               String title,
                               String description,
                               String categoryName,
                               boolean available,
                               String imagePath,
                               boolean updateImage) {
        User user = getCurrentUser();
        if (user == null) {
            return false;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        long categoryId = resolveCategoryId(db, categoryName);

        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_TITLE, title.trim());
        cv.put(BorrowBuddyDbHelper.COL_DESCRIPTION, description.trim());
        cv.put(BorrowBuddyDbHelper.COL_CATEGORY_ID, categoryId);
        cv.put(BorrowBuddyDbHelper.COL_IS_AVAILABLE, available ? 1 : 0);
        if (updateImage) {
            if (imagePath != null && !imagePath.trim().isEmpty()) {
                cv.put(BorrowBuddyDbHelper.COL_IMAGE_PATH, imagePath.trim());
            } else {
                cv.putNull(BorrowBuddyDbHelper.COL_IMAGE_PATH);
            }
        }

        int rows = db.update(
                BorrowBuddyDbHelper.TABLE_ITEMS,
                cv,
                BorrowBuddyDbHelper.COL_ID + " = ? AND " + BorrowBuddyDbHelper.COL_OWNER_ID + " = ?",
                new String[] { itemId, user.getId() }
        );
        return rows > 0;
    }

    public boolean deleteItem(String itemId) {
        User user = getCurrentUser();
        if (user == null) {
            return false;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        if (hasActiveBorrowRecord(db, itemId)) {
            return false;
        }
        int rows = db.delete(
                BorrowBuddyDbHelper.TABLE_ITEMS,
                BorrowBuddyDbHelper.COL_ID + " = ? AND " + BorrowBuddyDbHelper.COL_OWNER_ID + " = ?",
                new String[] { itemId, user.getId() }
        );
        return rows > 0;
    }

    public Item findItemById(String itemId) {
        if (itemId == null) {
            return null;
        }
        List<Item> result = queryItems("i.id = ?", new String[] { itemId });
        return result.isEmpty() ? null : result.get(0);
    }

    public List<Item> getAllItems() {
        return queryItems(null, null);
    }

    public List<Item> getAvailableItems() {
        return queryItems("i.is_available = 1", null);
    }

    public List<Item> getMyListings() {
        User user = getCurrentUser();
        if (user == null) {
            return new ArrayList<>();
        }
        return queryItems("i.owner_id = ?", new String[] { user.getId() });
    }

    private List<Item> queryItems(String selection, String[] selectionArgs) {
        List<Item> list = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT i.id, i.owner_id, u.full_name, i.title, i.description, c.name, i.is_available, i.created_at, i.image_path "
                + "FROM " + BorrowBuddyDbHelper.TABLE_ITEMS + " i "
                + "INNER JOIN " + BorrowBuddyDbHelper.TABLE_USERS + " u ON i.owner_id = u.id "
                + "INNER JOIN " + BorrowBuddyDbHelper.TABLE_CATEGORIES + " c ON i.category_id = c.id ";
        if (selection != null) {
            sql += "WHERE " + selection + " ";
        }
        sql += "ORDER BY i.created_at DESC";

        try (Cursor cursor = db.rawQuery(sql, selectionArgs)) {
            while (cursor.moveToNext()) {
                list.add(new Item(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getString(4),
                        cursor.getString(5),
                        cursor.getInt(6) == 1,
                        formatDate(cursor.getLong(7)),
                        cursor.isNull(8) ? null : cursor.getString(8)
                ));
            }
        }
        return list;
    }

    // --- Borrowing Lifecycle & Transactions ---

    public boolean sendBorrowRequest(String itemId, String expectedReturnDate) {
        User user = getCurrentUser();
        if (user == null) {
            return false;
        }
        Item item = findItemById(itemId);
        if (item == null || !item.isAvailable() || item.getOwnerId().equals(user.getId())) {
            return false;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        if (hasPendingRequestFromBorrower(db, itemId, user.getId()) || hasActiveBorrowRecord(db, itemId)) {
            return false;
        }

        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_ID, UUID.randomUUID().toString());
        cv.put(BorrowBuddyDbHelper.COL_ITEM_ID, itemId);
        cv.put(BorrowBuddyDbHelper.COL_BORROWER_ID, user.getId());
        cv.put(BorrowBuddyDbHelper.COL_EXPECTED_RETURN_DATE, expectedReturnDate.trim());
        cv.put(BorrowBuddyDbHelper.COL_STATUS, BorrowRequest.STATUS_PENDING);
        cv.put(BorrowBuddyDbHelper.COL_REQUESTED_AT, System.currentTimeMillis());

        return db.insert(BorrowBuddyDbHelper.TABLE_BORROW_REQUESTS, null, cv) != -1;
    }

    public boolean approveRequest(String requestId) {
        User user = getCurrentUser();
        if (user == null) {
            return false;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            BorrowRequest req = findRequestById(db, requestId);
            if (req == null
                    || !req.getOwnerId().equals(user.getId())
                    || !BorrowRequest.STATUS_PENDING.equals(req.getStatus())) {
                return false;
            }
            if (hasActiveBorrowRecord(db, req.getItemId()) || !isItemAvailable(db, req.getItemId())) {
                return false;
            }

            long now = System.currentTimeMillis();

            ContentValues reqUpdate = new ContentValues();
            reqUpdate.put(BorrowBuddyDbHelper.COL_STATUS, BorrowRequest.STATUS_APPROVED);
            reqUpdate.put(BorrowBuddyDbHelper.COL_RESPONDED_AT, now);
            db.update(
                    BorrowBuddyDbHelper.TABLE_BORROW_REQUESTS,
                    reqUpdate,
                    BorrowBuddyDbHelper.COL_ID + " = ?",
                    new String[] { requestId }
            );

            ContentValues itemUpdate = new ContentValues();
            itemUpdate.put(BorrowBuddyDbHelper.COL_IS_AVAILABLE, 0);
            db.update(
                    BorrowBuddyDbHelper.TABLE_ITEMS,
                    itemUpdate,
                    BorrowBuddyDbHelper.COL_ID + " = ?",
                    new String[] { req.getItemId() }
            );

            ContentValues recordInsert = new ContentValues();
            recordInsert.put(BorrowBuddyDbHelper.COL_ID, UUID.randomUUID().toString());
            recordInsert.put(BorrowBuddyDbHelper.COL_REQUEST_ID, req.getId());
            recordInsert.put(BorrowBuddyDbHelper.COL_ITEM_ID, req.getItemId());
            recordInsert.put(BorrowBuddyDbHelper.COL_OWNER_ID, req.getOwnerId());
            recordInsert.put(BorrowBuddyDbHelper.COL_BORROWER_ID, req.getBorrowerId());
            recordInsert.put(BorrowBuddyDbHelper.COL_BORROWED_AT, now);
            recordInsert.put(BorrowBuddyDbHelper.COL_EXPECTED_RETURN_DATE, req.getExpectedReturnDate());
            recordInsert.put(BorrowBuddyDbHelper.COL_STATUS, "ACTIVE");
            db.insertOrThrow(BorrowBuddyDbHelper.TABLE_BORROW_RECORDS, null, recordInsert);

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public boolean rejectRequest(String requestId) {
        User user = getCurrentUser();
        if (user == null) {
            return false;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        BorrowRequest req = findRequestById(db, requestId);
        if (req == null
                || !req.getOwnerId().equals(user.getId())
                || !BorrowRequest.STATUS_PENDING.equals(req.getStatus())) {
            return false;
        }

        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_STATUS, BorrowRequest.STATUS_REJECTED);
        cv.put(BorrowBuddyDbHelper.COL_RESPONDED_AT, System.currentTimeMillis());

        int rows = db.update(
                BorrowBuddyDbHelper.TABLE_BORROW_REQUESTS,
                cv,
                BorrowBuddyDbHelper.COL_ID + " = ?",
                new String[] { requestId }
        );
        return rows > 0;
    }

    public boolean markReturned(String requestId) {
        User user = getCurrentUser();
        if (user == null) {
            return false;
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            BorrowRequest req = findRequestById(db, requestId);
            if (req == null || !BorrowRequest.STATUS_APPROVED.equals(req.getStatus())) {
                return false;
            }
            if (!req.getOwnerId().equals(user.getId()) && !req.getBorrowerId().equals(user.getId())) {
                return false;
            }

            long now = System.currentTimeMillis();

            ContentValues reqUpdate = new ContentValues();
            reqUpdate.put(BorrowBuddyDbHelper.COL_STATUS, BorrowRequest.STATUS_RETURNED);
            db.update(
                    BorrowBuddyDbHelper.TABLE_BORROW_REQUESTS,
                    reqUpdate,
                    BorrowBuddyDbHelper.COL_ID + " = ?",
                    new String[] { requestId }
            );

            ContentValues recUpdate = new ContentValues();
            recUpdate.put(BorrowBuddyDbHelper.COL_STATUS, "RETURNED");
            recUpdate.put(BorrowBuddyDbHelper.COL_RETURNED_AT, now);
            db.update(
                    BorrowBuddyDbHelper.TABLE_BORROW_RECORDS,
                    recUpdate,
                    BorrowBuddyDbHelper.COL_REQUEST_ID + " = ?",
                    new String[] { requestId }
            );

            ContentValues itemUpdate = new ContentValues();
            itemUpdate.put(BorrowBuddyDbHelper.COL_IS_AVAILABLE, 1);
            db.update(
                    BorrowBuddyDbHelper.TABLE_ITEMS,
                    itemUpdate,
                    BorrowBuddyDbHelper.COL_ID + " = ?",
                    new String[] { req.getItemId() }
            );

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public List<BorrowRequest> getIncomingRequests() {
        User user = getCurrentUser();
        if (user == null) {
            return new ArrayList<>();
        }
        return queryRequests("i.owner_id = ?", new String[] { user.getId() });
    }

    public List<BorrowRequest> getOutgoingRequests() {
        User user = getCurrentUser();
        if (user == null) {
            return new ArrayList<>();
        }
        return queryRequests("r.borrower_id = ?", new String[] { user.getId() });
    }

    public List<BorrowRequest> getActiveBorrowings() {
        User user = getCurrentUser();
        if (user == null) {
            return new ArrayList<>();
        }
        return queryRequests(
                "r.borrower_id = ? AND r.status = ?",
                new String[] { user.getId(), BorrowRequest.STATUS_APPROVED }
        );
    }

    public List<BorrowRequest> getHistoryForCurrentUser() {
        User user = getCurrentUser();
        if (user == null) {
            return new ArrayList<>();
        }
        return queryRequests(
                "r.borrower_id = ? OR i.owner_id = ?",
                new String[] { user.getId(), user.getId() }
        );
    }

    private BorrowRequest findRequestById(SQLiteDatabase db, String requestId) {
        List<BorrowRequest> list = queryRequestsInternal(db, "r.id = ?", new String[] { requestId });
        return list.isEmpty() ? null : list.get(0);
    }

    private List<BorrowRequest> queryRequests(String selection, String[] selectionArgs) {
        return queryRequestsInternal(dbHelper.getReadableDatabase(), selection, selectionArgs);
    }

    private List<BorrowRequest> queryRequestsInternal(SQLiteDatabase db,
                                                      String selection,
                                                      String[] selectionArgs) {
        List<BorrowRequest> list = new ArrayList<>();
        String sql = "SELECT r.id, r.item_id, i.title, i.owner_id, owner.full_name, "
                + "r.borrower_id, borrower.full_name, r.status, r.expected_return_date, r.requested_at "
                + "FROM " + BorrowBuddyDbHelper.TABLE_BORROW_REQUESTS + " r "
                + "INNER JOIN " + BorrowBuddyDbHelper.TABLE_ITEMS + " i ON r.item_id = i.id "
                + "INNER JOIN " + BorrowBuddyDbHelper.TABLE_USERS + " owner ON i.owner_id = owner.id "
                + "INNER JOIN " + BorrowBuddyDbHelper.TABLE_USERS + " borrower ON r.borrower_id = borrower.id ";
        if (selection != null) {
            sql += "WHERE " + selection + " ";
        }
        sql += "ORDER BY r.requested_at DESC";

        try (Cursor cursor = db.rawQuery(sql, selectionArgs)) {
            while (cursor.moveToNext()) {
                list.add(new BorrowRequest(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getString(4),
                        cursor.getString(5),
                        cursor.getString(6),
                        cursor.getString(7),
                        cursor.getString(8),
                        formatDate(cursor.getLong(9))
                ));
            }
        }
        return list;
    }

    // --- Helpers ---

    private boolean emailExists(SQLiteDatabase db, String email) {
        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_USERS,
                new String[] { BorrowBuddyDbHelper.COL_ID },
                BorrowBuddyDbHelper.COL_EMAIL + " = ?",
                new String[] { email },
                null, null, null)) {
            return cursor.moveToFirst();
        }
    }

    private boolean isItemAvailable(SQLiteDatabase db, String itemId) {
        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_ITEMS,
                new String[] { BorrowBuddyDbHelper.COL_IS_AVAILABLE },
                BorrowBuddyDbHelper.COL_ID + " = ?",
                new String[] { itemId },
                null, null, null)) {
            return cursor.moveToFirst() && cursor.getInt(0) == 1;
        }
    }

    private boolean hasActiveBorrowRecord(SQLiteDatabase db, String itemId) {
        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_BORROW_RECORDS,
                new String[] { BorrowBuddyDbHelper.COL_ID },
                BorrowBuddyDbHelper.COL_ITEM_ID + " = ? AND " + BorrowBuddyDbHelper.COL_STATUS + " = 'ACTIVE'",
                new String[] { itemId },
                null, null, null)) {
            return cursor.moveToFirst();
        }
    }

    private boolean hasPendingRequestFromBorrower(SQLiteDatabase db, String itemId, String borrowerId) {
        try (Cursor cursor = db.query(
                BorrowBuddyDbHelper.TABLE_BORROW_REQUESTS,
                new String[] { BorrowBuddyDbHelper.COL_ID },
                BorrowBuddyDbHelper.COL_ITEM_ID + " = ? AND "
                        + BorrowBuddyDbHelper.COL_BORROWER_ID + " = ? AND "
                        + BorrowBuddyDbHelper.COL_STATUS + " = ?",
                new String[] { itemId, borrowerId, BorrowRequest.STATUS_PENDING },
                null, null, null)) {
            return cursor.moveToFirst();
        }
    }

    private String formatDate(long millis) {
        return new SimpleDateFormat("MMM dd, yyyy", Locale.US).format(new Date(millis));
    }
}
