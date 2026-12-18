package com.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;

import com.example.data.db.BorrowBuddyDbHelper;
import com.example.data.db.BorrowBuddyRepository;
import com.example.data.db.PasswordHasher;
import com.example.model.BorrowRequest;
import com.example.model.Item;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * Robolectric tests verifying SQLite schema, foreign keys, password hashing,
 * item CRUD, and borrowing transactions.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ExampleRobolectricTest {

    private Context context;
    private BorrowBuddyRepository repo;

    @Before
    public void setUp() {
        BorrowBuddyRepository.resetForTesting();
        context = ApplicationProvider.getApplicationContext();
        repo = BorrowBuddyRepository.getInstance(context);
    }

    @After
    public void tearDown() {
        BorrowBuddyRepository.resetForTesting();
    }

    @Test
    public void appNameMatchesBorrowBuddy() {
        assertEquals("Borrow Buddy", context.getString(R.string.app_name));
    }

    @Test
    public void passwordHasherProducesSaltedHashAndVerifies() {
        String hash1 = PasswordHasher.hashPassword("secret123");
        String hash2 = PasswordHasher.hashPassword("secret123");
        assertFalse(hash1.equals(hash2));
        assertTrue(PasswordHasher.verifyPassword("secret123", hash1));
        assertFalse(PasswordHasher.verifyPassword("wrong", hash1));
    }

    @Test
    public void foreignKeyConstraintRejectsOrphanItem() {
        BorrowBuddyDbHelper helper = new BorrowBuddyDbHelper(context);
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(BorrowBuddyDbHelper.COL_ID, "orphan-1");
        cv.put(BorrowBuddyDbHelper.COL_OWNER_ID, "nonexistent-user");
        cv.put(BorrowBuddyDbHelper.COL_CATEGORY_ID, 1);
        cv.put(BorrowBuddyDbHelper.COL_TITLE, "Orphan Book");
        cv.put(BorrowBuddyDbHelper.COL_DESCRIPTION, "Should fail FK");
        cv.put(BorrowBuddyDbHelper.COL_IS_AVAILABLE, 1);
        cv.put(BorrowBuddyDbHelper.COL_CREATED_AT, System.currentTimeMillis());

        long rowId = db.insert(BorrowBuddyDbHelper.TABLE_ITEMS, null, cv);
        assertEquals(-1L, rowId);
        helper.close();
    }

    @Test
    public void itemCrudAndBorrowTransactionLifecycleWorkInSqlite() {
        // 1. Register Owner and check duplicate rejection
        assertTrue(repo.registerUser("Asha", "asha@college.edu", "9876543210", "MCA", "pass1234"));
        assertFalse(repo.registerUser("Asha 2", "asha@college.edu", "9876543210", "MCA", "pass1234"));

        // 2. Create, retrieve, edit, and verify item
        Item created = repo.addItem("Casio fx-991EX", "Scientific calculator", "Calculators", true);
        assertNotNull(created);
        assertTrue(repo.updateItem(created.getId(), "Casio fx-991EX Plus", "Updated notes", "Calculators", true));
        Item updated = repo.findItemById(created.getId());
        assertNotNull(updated);
        assertEquals("Casio fx-991EX Plus", updated.getTitle());

        // 3. Owner cannot borrow own item
        assertFalse(repo.sendBorrowRequest(created.getId(), "2026-12-25"));

        // 4. Borrower registers and requests item
        assertTrue(repo.registerUser("Ravi", "ravi@college.edu", "9123456789", "MCA", "pass1234"));
        assertTrue(repo.sendBorrowRequest(created.getId(), "2026-12-25"));
        // Duplicate pending request from same borrower blocked
        assertFalse(repo.sendBorrowRequest(created.getId(), "2026-12-26"));

        // 5. Owner logs in and approves request (transaction sets item unavailable)
        assertTrue(repo.login("asha@college.edu", "pass1234"));
        List<BorrowRequest> incoming = repo.getIncomingRequests();
        assertEquals(1, incoming.size());
        assertTrue(repo.approveRequest(incoming.get(0).getId()));
        assertFalse(repo.findItemById(created.getId()).isAvailable());
        // Cannot delete actively borrowed item
        assertFalse(repo.deleteItem(created.getId()));

        // 6. Borrower logs in, sees active borrowing, and marks returned
        assertTrue(repo.login("ravi@college.edu", "pass1234"));
        assertEquals(1, repo.getActiveBorrowings().size());
        assertTrue(repo.markReturned(incoming.get(0).getId()));
        assertEquals(0, repo.getActiveBorrowings().size());
        assertTrue(repo.findItemById(created.getId()).isAvailable());

        // 7. Owner deletes item cleanly after return
        assertTrue(repo.login("asha@college.edu", "pass1234"));
        assertTrue(repo.deleteItem(created.getId()));
        assertEquals(0, repo.getAllItems().size());
    }

    @Test
    public void sessionManagerPersistsTokenAndNormalizesBaseUrl() {
        com.example.data.remote.SessionManager session =
                com.example.data.remote.SessionManager.getInstance(context);
        session.clearSession();
        session.setBaseUrl("http://192.168.1.50:8080/borrow-buddy/");
        assertEquals("http://192.168.1.50:8080/borrow-buddy", session.getBaseUrl());

        com.example.model.User user = new com.example.model.User(
                "u1", "Asha", "asha@college.edu", "9876543210", "MCA");
        session.saveSession("bearer-xyz", user);
        assertTrue(session.isLoggedIn());
        assertEquals("bearer-xyz", session.getToken());
        assertEquals("Asha", session.getCachedUser().getFullName());

        session.clearSession();
        assertFalse(session.isLoggedIn());
    }

    @Test
    public void localRepositoryPersistsAndClearsItemImagePath() throws Exception {
        assertTrue(repo.registerUser("Maya", "maya@college.edu", "9988776655", "MCA", "pass1234"));
        String localImagePath = repo.saveLocalImage(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00 });
        assertTrue(localImagePath.startsWith("file://"));

        Item created = repo.addItem("Algorithms Book", "Good copy", "Books", true, localImagePath);
        assertNotNull(created);
        assertEquals(localImagePath, created.getImagePath());

        assertTrue(repo.updateItem(created.getId(), "Algorithms Book", "Good copy", "Books", true, null));
        Item cleared = repo.findItemById(created.getId());
        assertNotNull(cleared);
        assertEquals(null, cleared.getImagePath());
    }
}
