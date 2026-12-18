package com.example.data.remote;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import com.example.data.db.BorrowBuddyRepository;
import com.example.model.BorrowRequest;
import com.example.model.Item;
import com.example.model.User;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Coordinates online REST API calls to the Tomcat servlet backend,
 * with optional fallback to local SQLite when configured in Server Settings.
 */
public final class BorrowBuddyApiRepository {

    private static BorrowBuddyApiRepository instance;

    private final Context appContext;
    private final SessionManager session;
    private final BorrowBuddyRepository localRepo;
    private final ApiClient apiClient;

    private BorrowBuddyApiRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.session = SessionManager.getInstance(appContext);
        this.localRepo = BorrowBuddyRepository.getInstance(appContext);
        this.apiClient = new ApiClient();
    }

    public static synchronized BorrowBuddyApiRepository getInstance(Context context) {
        if (instance == null) {
            instance = new BorrowBuddyApiRepository(context);
        }
        return instance;
    }

    public SessionManager getSession() {
        return session;
    }

    public User getCurrentUser() {
        if (session.isLocalSqliteMode()) {
            return localRepo.getCurrentUser();
        }
        return session.getCachedUser();
    }

    public void testHealth(String baseUrl, ApiClient.ApiCallback<Boolean> callback) {
        String cleanUrl = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        apiClient.execute(
                cleanUrl + "/api/health",
                "GET",
                null,
                null,
                json -> "ok".equalsIgnoreCase(json.optString("status")),
                callback
        );
    }

    public void register(String fullName,
                         String email,
                         String phone,
                         String department,
                         String password,
                         ApiClient.ApiCallback<User> callback) {
        if (session.isLocalSqliteMode()) {
            boolean ok = localRepo.registerUser(fullName, email, phone, department, password);
            if (ok) {
                callback.onSuccess(localRepo.getCurrentUser());
            } else {
                callback.onError("An account with this email already exists.");
            }
            return;
        }

        try {
            JSONObject body = new JSONObject();
            body.put("fullName", fullName);
            body.put("email", email);
            body.put("phone", phone);
            body.put("department", department);
            body.put("password", password);

            apiClient.execute(
                    session.getBaseUrl() + "/api/auth/register",
                    "POST",
                    null,
                    body,
                    json -> {
                        String token = json.getString("token");
                        User user = parseUser(json.getJSONObject("user"));
                        session.saveSession(token, user);
                        return user;
                    },
                    callback
            );
        } catch (JSONException e) {
            callback.onError("Could not build registration payload");
        }
    }

    public void login(String email, String password, ApiClient.ApiCallback<User> callback) {
        if (session.isLocalSqliteMode()) {
            boolean ok = localRepo.login(email, password);
            if (ok) {
                callback.onSuccess(localRepo.getCurrentUser());
            } else {
                callback.onError("Invalid email or password.");
            }
            return;
        }

        try {
            JSONObject body = new JSONObject();
            body.put("email", email);
            body.put("password", password);

            apiClient.execute(
                    session.getBaseUrl() + "/api/auth/login",
                    "POST",
                    null,
                    body,
                    json -> {
                        String token = json.getString("token");
                        User user = parseUser(json.getJSONObject("user"));
                        session.saveSession(token, user);
                        return user;
                    },
                    callback
            );
        } catch (JSONException e) {
            callback.onError("Could not build login payload");
        }
    }

    public void logout(ApiClient.ApiCallback<Boolean> callback) {
        if (session.isLocalSqliteMode()) {
            localRepo.logout();
            callback.onSuccess(true);
            return;
        }
        String token = session.getToken();
        session.clearSession();
        if (token == null) {
            callback.onSuccess(true);
            return;
        }
        apiClient.execute(
                session.getBaseUrl() + "/api/auth/logout",
                "POST",
                token,
                new JSONObject(),
                json -> true,
                new ApiClient.ApiCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean result) {
                        callback.onSuccess(true);
                    }

                    @Override
                    public void onError(String message) {
                        callback.onSuccess(true);
                    }
                }
        );
    }

    public void updateProfile(String fullName,
                              String phone,
                              String department,
                              ApiClient.ApiCallback<User> callback) {
        if (session.isLocalSqliteMode()) {
            localRepo.updateProfile(fullName, phone, department);
            callback.onSuccess(localRepo.getCurrentUser());
            return;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("fullName", fullName);
            body.put("phone", phone);
            body.put("department", department);

            apiClient.execute(
                    session.getBaseUrl() + "/api/profile",
                    "PUT",
                    session.getToken(),
                    body,
                    json -> {
                        User user = parseUser(json);
                        session.updateUser(user);
                        return user;
                    },
                    callback
            );
        } catch (JSONException e) {
            callback.onError("Could not update profile");
        }
    }

    public void fetchCategories(ApiClient.ApiCallback<List<String>> callback) {
        if (session.isLocalSqliteMode()) {
            callback.onSuccess(localRepo.getCategories());
            return;
        }
        apiClient.execute(
                session.getBaseUrl() + "/api/categories",
                "GET",
                null,
                null,
                json -> {
                    JSONArray arr = json.optJSONArray("categories");
                    List<String> list = new ArrayList<>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            list.add(arr.getJSONObject(i).getString("name"));
                        }
                    }
                    return list;
                },
                callback
        );
    }

    public void fetchItems(String category,
                           String searchQuery,
                           String ownerId,
                           ApiClient.ApiCallback<List<Item>> callback) {
        if (session.isLocalSqliteMode()) {
            List<Item> all = ownerId != null ? localRepo.getMyListings() : localRepo.getAllItems();
            callback.onSuccess(all);
            return;
        }

        Uri.Builder uri = Uri.parse(session.getBaseUrl() + "/api/items").buildUpon();
        if (category != null && !category.trim().isEmpty()) {
            uri.appendQueryParameter("category", category.trim());
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            uri.appendQueryParameter("q", searchQuery.trim());
        }
        if (ownerId != null && !ownerId.trim().isEmpty()) {
            uri.appendQueryParameter("ownerId", ownerId.trim());
        }

        apiClient.execute(
                uri.build().toString(),
                "GET",
                session.getToken(),
                null,
                json -> {
                    JSONArray arr = json.optJSONArray("items");
                    List<Item> list = new ArrayList<>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            list.add(parseItem(arr.getJSONObject(i)));
                        }
                    }
                    return list;
                },
                callback
        );
    }

    public void fetchItemById(String itemId, ApiClient.ApiCallback<Item> callback) {
        if (session.isLocalSqliteMode()) {
            Item item = localRepo.findItemById(itemId);
            if (item != null) {
                callback.onSuccess(item);
            } else {
                callback.onError("Item not found");
            }
            return;
        }
        apiClient.execute(
                session.getBaseUrl() + "/api/items/" + Uri.encode(itemId),
                "GET",
                session.getToken(),
                null,
                this::parseItem,
                callback
        );
    }

    public void uploadItemImage(Uri imageUri, ApiClient.ApiCallback<String> callback) {
        if (imageUri == null) {
            callback.onError("No image selected");
            return;
        }
        apiClient.getExecutor().execute(() -> {
            try {
                byte[] jpegBytes = prepareCompressedJpeg(imageUri);
                if (jpegBytes == null || jpegBytes.length == 0) {
                    apiClient.getMainHandler().post(() ->
                            callback.onError("Could not read selected image"));
                    return;
                }
                if (session.isLocalSqliteMode()) {
                    String localPath = localRepo.saveLocalImage(jpegBytes);
                    apiClient.getMainHandler().post(() -> callback.onSuccess(localPath));
                    return;
                }
                apiClient.uploadMultipartImage(
                        session.getBaseUrl() + "/api/images",
                        session.getToken(),
                        jpegBytes,
                        "item_photo.jpg",
                        json -> json.getString("imagePath"),
                        callback
                );
            } catch (IOException | SecurityException e) {
                apiClient.getMainHandler().post(() ->
                        callback.onError("Failed to prepare photo for upload"));
            }
        });
    }

    private byte[] prepareCompressedJpeg(Uri imageUri) throws IOException {
        byte[] raw;
        try (InputStream is = appContext.getContentResolver().openInputStream(imageUri)) {
            if (is == null) {
                return null;
            }
            ByteArrayOutputStream rawBos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) {
                rawBos.write(buf, 0, n);
            }
            raw = rawBos.toByteArray();
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(raw, 0, raw.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        int sampleSize = 1;
        int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxDim / sampleSize > 1280 * 2) {
            sampleSize *= 2;
        }
        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = sampleSize;
        Bitmap decoded = BitmapFactory.decodeByteArray(raw, 0, raw.length, decodeOpts);
        if (decoded == null) {
            return null;
        }

        Bitmap scaled = decoded;
        int currentMax = Math.max(decoded.getWidth(), decoded.getHeight());
        if (currentMax > 1280) {
            float ratio = 1280f / currentMax;
            int w = Math.max(1, Math.round(decoded.getWidth() * ratio));
            int h = Math.max(1, Math.round(decoded.getHeight() * ratio));
            scaled = Bitmap.createScaledBitmap(decoded, w, h, true);
            if (scaled != decoded) {
                decoded.recycle();
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out);
        scaled.recycle();
        return out.toByteArray();
    }

    public void createItem(String title,
                           String description,
                           String category,
                           boolean available,
                           ApiClient.ApiCallback<Item> callback) {
        createItem(title, description, category, available, null, callback);
    }

    public void createItem(String title,
                           String description,
                           String category,
                           boolean available,
                           String imagePath,
                           ApiClient.ApiCallback<Item> callback) {
        if (session.isLocalSqliteMode()) {
            Item created = localRepo.addItem(title, description, category, available, imagePath);
            if (created != null) {
                callback.onSuccess(created);
            } else {
                callback.onError("Could not save item locally");
            }
            return;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("title", title);
            body.put("description", description);
            body.put("category", category);
            body.put("available", available);
            body.put("imagePath", imagePath != null ? imagePath : JSONObject.NULL);

            apiClient.execute(
                    session.getBaseUrl() + "/api/items",
                    "POST",
                    session.getToken(),
                    body,
                    this::parseItem,
                    callback
            );
        } catch (JSONException e) {
            callback.onError("Could not build item payload");
        }
    }

    public void updateItem(String itemId,
                           String title,
                           String description,
                           String category,
                           boolean available,
                           ApiClient.ApiCallback<Item> callback) {
        updateItem(itemId, title, description, category, available, null, callback);
    }

    public void updateItem(String itemId,
                           String title,
                           String description,
                           String category,
                           boolean available,
                           String imagePath,
                           ApiClient.ApiCallback<Item> callback) {
        if (session.isLocalSqliteMode()) {
            boolean ok = localRepo.updateItem(itemId, title, description, category, available, imagePath);
            if (ok) {
                callback.onSuccess(localRepo.findItemById(itemId));
            } else {
                callback.onError("Could not update item locally");
            }
            return;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("title", title);
            body.put("description", description);
            body.put("category", category);
            body.put("available", available);
            body.put("imagePath", imagePath != null ? imagePath : JSONObject.NULL);

            apiClient.execute(
                    session.getBaseUrl() + "/api/items/" + Uri.encode(itemId),
                    "PUT",
                    session.getToken(),
                    body,
                    this::parseItem,
                    callback
            );
        } catch (JSONException e) {
            callback.onError("Could not build item update payload");
        }
    }

    public void deleteItem(String itemId, ApiClient.ApiCallback<Boolean> callback) {
        if (session.isLocalSqliteMode()) {
            boolean ok = localRepo.deleteItem(itemId);
            if (ok) {
                callback.onSuccess(true);
            } else {
                callback.onError("Cannot delete an item while it is actively borrowed.");
            }
            return;
        }
        apiClient.execute(
                session.getBaseUrl() + "/api/items/" + Uri.encode(itemId),
                "DELETE",
                session.getToken(),
                null,
                json -> json.optBoolean("deleted", true),
                callback
        );
    }

    // --- Borrowing Lifecycle (Milestone 6) ---

    public void sendBorrowRequest(String itemId,
                                  String expectedReturnDate,
                                  ApiClient.ApiCallback<BorrowRequest> callback) {
        if (session.isLocalSqliteMode()) {
            boolean ok = localRepo.sendBorrowRequest(itemId, expectedReturnDate);
            if (ok) {
                List<BorrowRequest> outgoing = localRepo.getOutgoingRequests();
                callback.onSuccess(outgoing.isEmpty() ? null : outgoing.get(0));
            } else {
                callback.onError("Unable to send request. Item may be unavailable or already requested.");
            }
            return;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("itemId", itemId);
            body.put("expectedReturnDate", expectedReturnDate);

            apiClient.execute(
                    session.getBaseUrl() + "/api/requests",
                    "POST",
                    session.getToken(),
                    body,
                    this::parseRequest,
                    callback
            );
        } catch (JSONException e) {
            callback.onError("Could not build borrow request payload");
        }
    }

    public void fetchRequests(String type, ApiClient.ApiCallback<List<BorrowRequest>> callback) {
        if (session.isLocalSqliteMode()) {
            List<BorrowRequest> local;
            if ("incoming".equals(type)) {
                local = localRepo.getIncomingRequests();
            } else if ("outgoing".equals(type)) {
                local = localRepo.getOutgoingRequests();
            } else if ("borrowings".equals(type)) {
                local = localRepo.getActiveBorrowings();
            } else {
                local = localRepo.getHistoryForCurrentUser();
            }
            callback.onSuccess(local);
            return;
        }

        Uri uri = Uri.parse(session.getBaseUrl() + "/api/requests")
                .buildUpon()
                .appendQueryParameter("type", type == null ? "history" : type)
                .build();

        apiClient.execute(
                uri.toString(),
                "GET",
                session.getToken(),
                null,
                json -> {
                    JSONArray arr = json.optJSONArray("requests");
                    List<BorrowRequest> list = new ArrayList<>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            list.add(parseRequest(arr.getJSONObject(i)));
                        }
                    }
                    return list;
                },
                callback
        );
    }

    public void approveRequest(String requestId, ApiClient.ApiCallback<BorrowRequest> callback) {
        postRequestAction(requestId, "approve", callback);
    }

    public void rejectRequest(String requestId, ApiClient.ApiCallback<BorrowRequest> callback) {
        postRequestAction(requestId, "reject", callback);
    }

    public void markReturned(String requestId, ApiClient.ApiCallback<BorrowRequest> callback) {
        postRequestAction(requestId, "return", callback);
    }

    private void postRequestAction(String requestId,
                                   String action,
                                   ApiClient.ApiCallback<BorrowRequest> callback) {
        if (session.isLocalSqliteMode()) {
            boolean ok;
            if ("approve".equals(action)) {
                ok = localRepo.approveRequest(requestId);
            } else if ("reject".equals(action)) {
                ok = localRepo.rejectRequest(requestId);
            } else {
                ok = localRepo.markReturned(requestId);
            }
            if (ok) {
                callback.onSuccess(null);
            } else {
                callback.onError("Action not allowed for the current request state.");
            }
            return;
        }

        apiClient.execute(
                session.getBaseUrl() + "/api/requests/" + Uri.encode(requestId) + "/" + action,
                "POST",
                session.getToken(),
                new JSONObject(),
                this::parseRequest,
                callback
        );
    }

    private User parseUser(JSONObject json) throws JSONException {
        return new User(
                json.getString("id"),
                json.getString("fullName"),
                json.getString("email"),
                json.optString("phone", ""),
                json.optString("department", "")
        );
    }

    private Item parseItem(JSONObject json) throws JSONException {
        long createdAt = json.optLong("createdAt", System.currentTimeMillis());
        String dateLabel = new SimpleDateFormat("MMM dd, yyyy", Locale.US).format(new Date(createdAt));
        String imagePath = json.isNull("imagePath") ? null : json.optString("imagePath", null);
        if (imagePath != null && (imagePath.trim().isEmpty() || "null".equalsIgnoreCase(imagePath.trim()))) {
            imagePath = null;
        }
        return new Item(
                json.getString("id"),
                json.getString("ownerId"),
                json.optString("ownerName", "Member"),
                json.getString("title"),
                json.getString("description"),
                json.getString("category"),
                json.optBoolean("available", true),
                dateLabel,
                imagePath
        );
    }

    private BorrowRequest parseRequest(JSONObject json) throws JSONException {
        long requestedAt = json.optLong("requestedAt", System.currentTimeMillis());
        String dateLabel = new SimpleDateFormat("MMM dd, yyyy", Locale.US).format(new Date(requestedAt));
        return new BorrowRequest(
                json.getString("id"),
                json.getString("itemId"),
                json.optString("itemTitle", "Item"),
                json.getString("ownerId"),
                json.optString("ownerName", "Owner"),
                json.getString("borrowerId"),
                json.optString("borrowerName", "Borrower"),
                json.getString("status"),
                json.optString("expectedReturnDate", ""),
                dateLabel
        );
    }
}
