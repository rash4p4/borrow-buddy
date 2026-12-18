package com.borrowbuddy.backend.service;

import com.borrowbuddy.backend.db.DatabaseManager;
import com.borrowbuddy.backend.util.ApiException;
import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Handles shared item listings and categories with server-side ownership validation.
 */
public class ItemService {

    private static ItemService instance;
    private final DatabaseManager dbManager;

    public ItemService(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public static synchronized ItemService getInstance() {
        if (instance == null) {
            instance = new ItemService(DatabaseManager.getInstance());
        }
        return instance;
    }

    public JSONArray listCategories() throws SQLException {
        JSONArray array = new JSONArray();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT id, name FROM categories ORDER BY id ASC");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                JSONObject obj = new JSONObject();
                obj.put("id", rs.getLong("id"));
                obj.put("name", rs.getString("name"));
                array.put(obj);
            }
        }
        return array;
    }

    public JSONArray listItems(String categoryFilter, String searchQuery, String ownerIdFilter)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT i.id, i.owner_id, u.full_name AS owner_name, i.title, i.description, "
                        + "c.name AS category_name, i.image_path, i.is_available, i.created_at "
                        + "FROM items i "
                        + "INNER JOIN users u ON i.owner_id = u.id "
                        + "INNER JOIN categories c ON i.category_id = c.id "
                        + "WHERE 1=1 ");
        java.util.List<Object> params = new java.util.ArrayList<>();

        if (categoryFilter != null && !categoryFilter.trim().isEmpty()
                && !"All".equalsIgnoreCase(categoryFilter.trim())) {
            sql.append("AND LOWER(c.name) = LOWER(?) ");
            params.add(categoryFilter.trim());
        }
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String like = "%" + searchQuery.trim().toLowerCase() + "%";
            sql.append("AND (LOWER(i.title) LIKE ? OR LOWER(i.description) LIKE ?) ");
            params.add(like);
            params.add(like);
        }
        if (ownerIdFilter != null && !ownerIdFilter.trim().isEmpty()) {
            sql.append("AND i.owner_id = ? ");
            params.add(ownerIdFilter.trim());
        }
        sql.append("ORDER BY i.created_at DESC");

        JSONArray array = new JSONArray();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    array.put(mapItemRow(rs));
                }
            }
        }
        return array;
    }

    public JSONObject getItemById(String itemId) throws SQLException, ApiException {
        try (Connection conn = dbManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT i.id, i.owner_id, u.full_name AS owner_name, i.title, i.description, "
                             + "c.name AS category_name, i.image_path, i.is_available, i.created_at "
                             + "FROM items i "
                             + "INNER JOIN users u ON i.owner_id = u.id "
                             + "INNER JOIN categories c ON i.category_id = c.id "
                             + "WHERE i.id = ?")) {
            stmt.setString(1, itemId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new ApiException(404, "Item not found");
                }
                return mapItemRow(rs);
            }
        }
    }

    public JSONObject createItem(String ownerId,
                                 String title,
                                 String description,
                                 String categoryName,
                                 boolean available) throws SQLException, ApiException {
        return createItem(ownerId, title, description, categoryName, available, null);
    }

    public JSONObject createItem(String ownerId,
                                 String title,
                                 String description,
                                 String categoryName,
                                 boolean available,
                                 String imagePath) throws SQLException, ApiException {
        String cleanTitle = title == null ? "" : title.trim();
        String cleanDesc = description == null ? "" : description.trim();
        String cleanCat = categoryName == null ? "" : categoryName.trim();
        String cleanImagePath = sanitizeImagePath(imagePath);

        if (cleanTitle.isEmpty()) {
            throw new ApiException(400, "Item title is required");
        }
        if (cleanDesc.isEmpty()) {
            throw new ApiException(400, "Item description is required");
        }
        if (cleanCat.isEmpty()) {
            throw new ApiException(400, "Item category is required");
        }

        try (Connection conn = dbManager.getConnection()) {
            long categoryId = resolveCategoryId(conn, cleanCat);
            String itemId = UUID.randomUUID().toString();
            long now = System.currentTimeMillis();

            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO items (id, owner_id, category_id, title, description, image_path, is_available, created_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                stmt.setString(1, itemId);
                stmt.setString(2, ownerId);
                stmt.setLong(3, categoryId);
                stmt.setString(4, cleanTitle);
                stmt.setString(5, cleanDesc);
                if (cleanImagePath == null) {
                    stmt.setNull(6, java.sql.Types.VARCHAR);
                } else {
                    stmt.setString(6, cleanImagePath);
                }
                stmt.setInt(7, available ? 1 : 0);
                stmt.setLong(8, now);
                stmt.executeUpdate();
            }
            return getItemById(itemId);
        }
    }

    public JSONObject updateItem(String authUserId,
                                 String itemId,
                                 String title,
                                 String description,
                                 String categoryName,
                                 boolean available) throws SQLException, ApiException {
        return updateItem(authUserId, itemId, title, description, categoryName, available, null, false);
    }

    public JSONObject updateItem(String authUserId,
                                 String itemId,
                                 String title,
                                 String description,
                                 String categoryName,
                                 boolean available,
                                 String imagePath) throws SQLException, ApiException {
        return updateItem(authUserId, itemId, title, description, categoryName, available, imagePath, imagePath != null);
    }

    public JSONObject updateItem(String authUserId,
                                 String itemId,
                                 String title,
                                 String description,
                                 String categoryName,
                                 boolean available,
                                 String imagePath,
                                 boolean updateImageField) throws SQLException, ApiException {
        String cleanTitle = title == null ? "" : title.trim();
        String cleanDesc = description == null ? "" : description.trim();
        String cleanCat = categoryName == null ? "" : categoryName.trim();
        String cleanImagePath = sanitizeImagePath(imagePath);

        if (cleanTitle.isEmpty() || cleanDesc.isEmpty() || cleanCat.isEmpty()) {
            throw new ApiException(400, "Title, description, and category are required");
        }

        try (Connection conn = dbManager.getConnection()) {
            String ownerId = findOwnerId(conn, itemId);
            if (ownerId == null) {
                throw new ApiException(404, "Item not found");
            }
            if (!ownerId.equals(authUserId)) {
                throw new ApiException(403, "Only the owner can edit this item");
            }

            long categoryId = resolveCategoryId(conn, cleanCat);
            if (updateImageField) {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE items SET title = ?, description = ?, category_id = ?, is_available = ?, image_path = ? "
                                + "WHERE id = ? AND owner_id = ?")) {
                    stmt.setString(1, cleanTitle);
                    stmt.setString(2, cleanDesc);
                    stmt.setLong(3, categoryId);
                    stmt.setInt(4, available ? 1 : 0);
                    if (cleanImagePath == null) {
                        stmt.setNull(5, java.sql.Types.VARCHAR);
                    } else {
                        stmt.setString(5, cleanImagePath);
                    }
                    stmt.setString(6, itemId);
                    stmt.setString(7, authUserId);
                    stmt.executeUpdate();
                }
            } else {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE items SET title = ?, description = ?, category_id = ?, is_available = ? "
                                + "WHERE id = ? AND owner_id = ?")) {
                    stmt.setString(1, cleanTitle);
                    stmt.setString(2, cleanDesc);
                    stmt.setLong(3, categoryId);
                    stmt.setInt(4, available ? 1 : 0);
                    stmt.setString(5, itemId);
                    stmt.setString(6, authUserId);
                    stmt.executeUpdate();
                }
            }
            return getItemById(itemId);
        }
    }

    private String sanitizeImagePath(String imagePath) throws ApiException {
        if (imagePath == null || imagePath.trim().isEmpty()) {
            return null;
        }
        String trimmed = imagePath.trim();
        if (!trimmed.startsWith("/api/images/") || trimmed.contains("..")) {
            throw new ApiException(400, "Invalid image path");
        }
        return trimmed;
    }

    public void deleteItem(String authUserId, String itemId) throws SQLException, ApiException {
        try (Connection conn = dbManager.getConnection()) {
            String ownerId = findOwnerId(conn, itemId);
            if (ownerId == null) {
                throw new ApiException(404, "Item not found");
            }
            if (!ownerId.equals(authUserId)) {
                throw new ApiException(403, "Only the owner can delete this item");
            }
            try (PreparedStatement checkActive = conn.prepareStatement(
                    "SELECT id FROM borrow_records WHERE item_id = ? AND status = 'ACTIVE'")) {
                checkActive.setString(1, itemId);
                try (ResultSet rs = checkActive.executeQuery()) {
                    if (rs.next()) {
                        throw new ApiException(409, "Cannot delete an item while it is actively borrowed");
                    }
                }
            }
            try (PreparedStatement del = conn.prepareStatement(
                    "DELETE FROM items WHERE id = ? AND owner_id = ?")) {
                del.setString(1, itemId);
                del.setString(2, authUserId);
                del.executeUpdate();
            }
        }
    }

    private String findOwnerId(Connection conn, String itemId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT owner_id FROM items WHERE id = ?")) {
            stmt.setString(1, itemId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("owner_id") : null;
            }
        }
    }

    private long resolveCategoryId(Connection conn, String categoryName) throws SQLException, ApiException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT id FROM categories WHERE LOWER(name) = LOWER(?)")) {
            stmt.setString(1, categoryName);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("id");
                }
            }
        }
        throw new ApiException(400, "Invalid category: " + categoryName);
    }

    private JSONObject mapItemRow(ResultSet rs) throws SQLException {
        JSONObject item = new JSONObject();
        item.put("id", rs.getString("id"));
        item.put("ownerId", rs.getString("owner_id"));
        item.put("ownerName", rs.getString("owner_name"));
        item.put("title", rs.getString("title"));
        item.put("description", rs.getString("description"));
        item.put("category", rs.getString("category_name"));
        item.put("imagePath", rs.getString("image_path") != null ? rs.getString("image_path") : JSONObject.NULL);
        item.put("available", rs.getInt("is_available") == 1);
        item.put("createdAt", rs.getLong("created_at"));
        return item;
    }
}
