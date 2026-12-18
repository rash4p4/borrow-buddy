package com.borrowbuddy.backend;

import com.borrowbuddy.backend.db.DatabaseManager;
import com.borrowbuddy.backend.service.AuthService;
import com.borrowbuddy.backend.service.BorrowService;
import com.borrowbuddy.backend.service.ImageStorageService;
import com.borrowbuddy.backend.service.ItemService;
import com.borrowbuddy.backend.util.ApiException;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Integration tests exercising AuthService, ItemService, BorrowService, and ImageStorageService.
 */
public class BackendServiceTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private AuthService authService;
    private ItemService itemService;
    private BorrowService borrowService;
    private ImageStorageService imageStorageService;

    @Before
    public void setUp() throws Exception {
        File dbFile = new File(tempFolder.getRoot(), "test_server.db");
        File uploadDir = new File(tempFolder.getRoot(), "uploads");
        DatabaseManager dbManager = new DatabaseManager(dbFile.getAbsolutePath());
        authService = new AuthService(dbManager);
        itemService = new ItemService(dbManager);
        borrowService = new BorrowService(dbManager);
        imageStorageService = new ImageStorageService(uploadDir.getAbsolutePath());
    }

    @Test
    public void fullAuthCrudAndBorrowingAuthorizationRules() throws Exception {
        // Register owner & borrower
        JSONObject ownerAuth = authService.register(
                "Asha", "asha@college.edu", "9876543210", "MCA", "secret123");
        String ownerToken = ownerAuth.getString("token");
        String ownerId = ownerAuth.getJSONObject("user").getString("id");

        assertEquals(ownerId, authService.resolveUserIdForToken(ownerToken));

        JSONObject borrowerAuth = authService.register(
                "Ravi", "ravi@college.edu", "9123456789", "MCA", "secret123");
        String borrowerId = borrowerAuth.getJSONObject("user").getString("id");

        // Owner creates item with image path
        JSONObject item = itemService.createItem(
                ownerId, "Data Structures Book", "Clean condition", "Books", true, "/api/images/sample.jpg");
        String itemId = item.getString("id");
        assertTrue(item.getBoolean("available"));
        assertEquals("/api/images/sample.jpg", item.getString("imagePath"));

        // Invalid traversal imagePath rejected
        try {
            itemService.createItem(ownerId, "Bad", "Desc", "Books", true, "/api/images/../etc/passwd");
            fail("Expected 400 Bad Request");
        } catch (ApiException expected) {
            assertEquals(400, expected.getStatusCode());
        }

        // Non-owner cannot edit or delete item
        try {
            itemService.updateItem(borrowerId, itemId, "Hacked", "Nope", "Books", true);
            fail("Expected 403 Forbidden");
        } catch (ApiException expected) {
            assertEquals(403, expected.getStatusCode());
        }

        // Owner cannot borrow own item
        try {
            borrowService.createBorrowRequest(ownerId, itemId, "2026-12-28");
            fail("Expected 403 Forbidden");
        } catch (ApiException expected) {
            assertEquals(403, expected.getStatusCode());
        }

        // Borrower requests item
        JSONObject req = borrowService.createBorrowRequest(borrowerId, itemId, "2026-12-28");
        String requestId = req.getString("id");
        assertEquals(BorrowService.STATUS_PENDING, req.getString("status"));

        // Non-owner cannot approve
        try {
            borrowService.approveRequest(borrowerId, requestId);
            fail("Expected 403 Forbidden");
        } catch (ApiException expected) {
            assertEquals(403, expected.getStatusCode());
        }

        // Owner approves -> item becomes unavailable and delete is blocked
        JSONObject approved = borrowService.approveRequest(ownerId, requestId);
        assertEquals(BorrowService.STATUS_APPROVED, approved.getString("status"));
        assertFalse(itemService.getItemById(itemId).getBoolean("available"));

        try {
            itemService.deleteItem(ownerId, itemId);
            fail("Expected 409 Conflict");
        } catch (ApiException expected) {
            assertEquals(409, expected.getStatusCode());
        }

        // Borrower marks returned -> item becomes available again
        JSONObject returned = borrowService.markReturned(borrowerId, requestId);
        assertEquals(BorrowService.STATUS_RETURNED, returned.getString("status"));
        assertTrue(itemService.getItemById(itemId).getBoolean("available"));

        // Owner clears item image explicitly
        JSONObject cleared = itemService.updateItem(
                ownerId, itemId, "Data Structures Book", "Clean condition", "Books", true, null, true);
        assertTrue(cleared.isNull("imagePath"));

        // Profile update & item search/category filters
        JSONObject updatedProfile = authService.updateProfile(ownerId, "Asha K", "9876543211", "MCA Sem 4");
        assertEquals("Asha K", updatedProfile.getString("fullName"));
        assertEquals(1, itemService.listItems("Books", "Structures", ownerId).length());
        assertEquals(0, itemService.listItems("Tools", "Structures", null).length());

        // Unavailable item rejects borrow request with 409; rejected request keeps item available
        JSONObject unavailableItem = itemService.createItem(
                ownerId, "Soldering Iron", "Unavailable right now", "Tools", false);
        try {
            borrowService.createBorrowRequest(borrowerId, unavailableItem.getString("id"), "2026-12-29");
            fail("Expected 409 Conflict");
        } catch (ApiException expected) {
            assertEquals(409, expected.getStatusCode());
        }

        JSONObject req2 = borrowService.createBorrowRequest(borrowerId, itemId, "2026-12-30");
        JSONObject rejected = borrowService.rejectRequest(ownerId, req2.getString("id"));
        assertEquals(BorrowService.STATUS_REJECTED, rejected.getString("status"));
        assertTrue(itemService.getItemById(itemId).getBoolean("available"));

        // Logout invalidates token
        authService.logout(ownerToken);
        assertNull(authService.resolveUserIdForToken(ownerToken));

        // Verify categories seeded
        JSONArray categories = itemService.listCategories();
        assertNotNull(categories);
        assertEquals(5, categories.length());
    }

    @Test
    public void imageStorageValidatesFormatSizeAndPreventsTraversal() throws Exception {
        byte[] fakeJpeg = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3 };
        String path = imageStorageService.saveImage(fakeJpeg);
        assertTrue(path.startsWith("/api/images/"));
        assertTrue(path.endsWith(".jpg"));

        String filename = path.substring("/api/images/".length());
        Path resolved = imageStorageService.resolveImageForRead(filename);
        assertArrayEquals(fakeJpeg, Files.readAllBytes(resolved));
        assertEquals("image/jpeg", imageStorageService.contentTypeFor(filename));

        byte[] fakePng = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
        String pngPath = imageStorageService.saveImage(fakePng);
        assertTrue(pngPath.endsWith(".png"));
        assertEquals("image/png", imageStorageService.contentTypeFor(pngPath.substring("/api/images/".length())));

        byte[] fakeWebp = new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P' };
        String webpPath = imageStorageService.saveImage(fakeWebp);
        assertTrue(webpPath.endsWith(".webp"));
        assertEquals("image/webp", imageStorageService.contentTypeFor(webpPath.substring("/api/images/".length())));

        // Non-image bytes rejected
        try {
            imageStorageService.saveImage("not-an-image".getBytes());
            fail("Expected 400 Bad Request");
        } catch (ApiException expected) {
            assertEquals(400, expected.getStatusCode());
        }

        // Oversized payload rejected
        try {
            byte[] tooBig = new byte[ImageStorageService.MAX_IMAGE_BYTES + 1];
            tooBig[0] = (byte) 0xFF;
            tooBig[1] = (byte) 0xD8;
            tooBig[2] = (byte) 0xFF;
            imageStorageService.saveImage(tooBig);
            fail("Expected 413 Payload Too Large");
        } catch (ApiException expected) {
            assertEquals(413, expected.getStatusCode());
        }

        // Traversal filename rejected
        try {
            imageStorageService.resolveImageForRead("../secret.jpg");
            fail("Expected 404 Not Found");
        } catch (ApiException expected) {
            assertEquals(404, expected.getStatusCode());
        }
    }
}
