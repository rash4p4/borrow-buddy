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
 * Enforces all borrowing business rules and atomic SQLite JDBC transactions on the server.
 */
public class BorrowService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_RETURNED = "RETURNED";

    private static BorrowService instance;
    private final DatabaseManager dbManager;

    public BorrowService(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public static synchronized BorrowService getInstance() {
        if (instance == null) {
            instance = new BorrowService(DatabaseManager.getInstance());
        }
        return instance;
    }

    public JSONObject createBorrowRequest(String borrowerId,
                                          String itemId,
                                          String expectedReturnDate) throws SQLException, ApiException {
        String cleanItemId = itemId == null ? "" : itemId.trim();
        String cleanReturnDate = expectedReturnDate == null ? "" : expectedReturnDate.trim();
        if (cleanItemId.isEmpty() || cleanReturnDate.isEmpty()) {
            throw new ApiException(400, "itemId and expectedReturnDate are required");
        }

        try (Connection conn = dbManager.getConnection()) {
            String ownerId;
            boolean available;
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT owner_id, is_available FROM items WHERE id = ?")) {
                stmt.setString(1, cleanItemId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new ApiException(404, "Item not found");
                    }
                    ownerId = rs.getString("owner_id");
                    available = rs.getInt("is_available") == 1;
                }
            }

            if (ownerId.equals(borrowerId)) {
                throw new ApiException(403, "You cannot borrow your own item");
            }
            if (!available || hasActiveBorrowRecord(conn, cleanItemId)) {
                throw new ApiException(409, "Item is currently unavailable");
            }

            try (PreparedStatement dup = conn.prepareStatement(
                    "SELECT id FROM borrow_requests WHERE item_id = ? AND borrower_id = ? AND status = ?")) {
                dup.setString(1, cleanItemId);
                dup.setString(2, borrowerId);
                dup.setString(3, STATUS_PENDING);
                try (ResultSet rs = dup.executeQuery()) {
                    if (rs.next()) {
                        throw new ApiException(409, "You already have a pending request for this item");
                    }
                }
            }

            String requestId = UUID.randomUUID().toString();
            long now = System.currentTimeMillis();
            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT INTO borrow_requests "
                            + "(id, item_id, borrower_id, expected_return_date, status, requested_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?)")) {
                insert.setString(1, requestId);
                insert.setString(2, cleanItemId);
                insert.setString(3, borrowerId);
                insert.setString(4, cleanReturnDate);
                insert.setString(5, STATUS_PENDING);
                insert.setLong(6, now);
                insert.executeUpdate();
            }

            return getRequestById(conn, requestId);
        }
    }

    public JSONObject approveRequest(String authUserId, String requestId) throws SQLException, ApiException {
        try (Connection conn = dbManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                RequestRow row = loadRequestRow(conn, requestId);
                if (row == null) {
                    throw new ApiException(404, "Borrow request not found");
                }
                if (!row.ownerId.equals(authUserId)) {
                    throw new ApiException(403, "Only the item owner can approve this request");
                }
                if (!STATUS_PENDING.equals(row.status)) {
                    throw new ApiException(409, "Only pending requests can be approved");
                }
                if (!row.itemAvailable || hasActiveBorrowRecord(conn, row.itemId)) {
                    throw new ApiException(409, "Item already has an active borrowing or is unavailable");
                }

                long now = System.currentTimeMillis();
                try (PreparedStatement updReq = conn.prepareStatement(
                        "UPDATE borrow_requests SET status = ?, responded_at = ? WHERE id = ?")) {
                    updReq.setString(1, STATUS_APPROVED);
                    updReq.setLong(2, now);
                    updReq.setString(3, requestId);
                    updReq.executeUpdate();
                }

                try (PreparedStatement updItem = conn.prepareStatement(
                        "UPDATE items SET is_available = 0 WHERE id = ?")) {
                    updItem.setString(1, row.itemId);
                    updItem.executeUpdate();
                }

                try (PreparedStatement insRec = conn.prepareStatement(
                        "INSERT INTO borrow_records "
                                + "(id, request_id, item_id, owner_id, borrower_id, borrowed_at, expected_return_date, status) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE')")) {
                    insRec.setString(1, UUID.randomUUID().toString());
                    insRec.setString(2, row.id);
                    insRec.setString(3, row.itemId);
                    insRec.setString(4, row.ownerId);
                    insRec.setString(5, row.borrowerId);
                    insRec.setLong(6, now);
                    insRec.setString(7, row.expectedReturnDate);
                    insRec.executeUpdate();
                }

                conn.commit();
                return getRequestById(conn, requestId);
            } catch (SQLException | ApiException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public JSONObject rejectRequest(String authUserId, String requestId) throws SQLException, ApiException {
        try (Connection conn = dbManager.getConnection()) {
            RequestRow row = loadRequestRow(conn, requestId);
            if (row == null) {
                throw new ApiException(404, "Borrow request not found");
            }
            if (!row.ownerId.equals(authUserId)) {
                throw new ApiException(403, "Only the item owner can reject this request");
            }
            if (!STATUS_PENDING.equals(row.status)) {
                throw new ApiException(409, "Only pending requests can be rejected");
            }

            try (PreparedStatement stmt = conn.prepareStatement(
                    "UPDATE borrow_requests SET status = ?, responded_at = ? WHERE id = ?")) {
                stmt.setString(1, STATUS_REJECTED);
                stmt.setLong(2, System.currentTimeMillis());
                stmt.setString(3, requestId);
                stmt.executeUpdate();
            }
            return getRequestById(conn, requestId);
        }
    }

    public JSONObject markReturned(String authUserId, String requestId) throws SQLException, ApiException {
        try (Connection conn = dbManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                RequestRow row = loadRequestRow(conn, requestId);
                if (row == null) {
                    throw new ApiException(404, "Borrow request not found");
                }
                if (!row.ownerId.equals(authUserId) && !row.borrowerId.equals(authUserId)) {
                    throw new ApiException(403, "Only the owner or borrower can mark an item returned");
                }
                if (!STATUS_APPROVED.equals(row.status)) {
                    throw new ApiException(409, "Only active approved borrowings can be marked returned");
                }

                long now = System.currentTimeMillis();
                try (PreparedStatement updReq = conn.prepareStatement(
                        "UPDATE borrow_requests SET status = ? WHERE id = ?")) {
                    updReq.setString(1, STATUS_RETURNED);
                    updReq.setString(2, requestId);
                    updReq.executeUpdate();
                }

                try (PreparedStatement updRec = conn.prepareStatement(
                        "UPDATE borrow_records SET status = 'RETURNED', returned_at = ? WHERE request_id = ?")) {
                    updRec.setLong(1, now);
                    updRec.setString(2, requestId);
                    updRec.executeUpdate();
                }

                try (PreparedStatement updItem = conn.prepareStatement(
                        "UPDATE items SET is_available = 1 WHERE id = ?")) {
                    updItem.setString(1, row.itemId);
                    updItem.executeUpdate();
                }

                conn.commit();
                return getRequestById(conn, requestId);
            } catch (SQLException | ApiException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public JSONArray listRequests(String authUserId, String type) throws SQLException {
        String cleanType = type == null ? "history" : type.trim().toLowerCase();
        String whereClause;
        boolean twoParams = false;

        switch (cleanType) {
            case "incoming":
                whereClause = "i.owner_id = ?";
                break;
            case "outgoing":
                whereClause = "r.borrower_id = ?";
                break;
            case "borrowings":
                whereClause = "r.borrower_id = ? AND r.status = 'APPROVED'";
                break;
            default:
                whereClause = "(r.borrower_id = ? OR i.owner_id = ?)";
                twoParams = true;
                break;
        }

        String sql = baseRequestSelect() + "WHERE " + whereClause + " ORDER BY r.requested_at DESC";
        JSONArray array = new JSONArray();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, authUserId);
            if (twoParams) {
                stmt.setString(2, authUserId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    array.put(mapRequestRow(rs));
                }
            }
        }
        return array;
    }

    private boolean hasActiveBorrowRecord(Connection conn, String itemId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT id FROM borrow_records WHERE item_id = ? AND status = 'ACTIVE'")) {
            stmt.setString(1, itemId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private RequestRow loadRequestRow(Connection conn, String requestId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT r.id, r.item_id, i.owner_id, r.borrower_id, r.status, r.expected_return_date, i.is_available "
                        + "FROM borrow_requests r "
                        + "INNER JOIN items i ON r.item_id = i.id "
                        + "WHERE r.id = ?")) {
            stmt.setString(1, requestId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                RequestRow row = new RequestRow();
                row.id = rs.getString("id");
                row.itemId = rs.getString("item_id");
                row.ownerId = rs.getString("owner_id");
                row.borrowerId = rs.getString("borrower_id");
                row.status = rs.getString("status");
                row.expectedReturnDate = rs.getString("expected_return_date");
                row.itemAvailable = rs.getInt("is_available") == 1;
                return row;
            }
        }
    }

    private JSONObject getRequestById(Connection conn, String requestId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(baseRequestSelect() + "WHERE r.id = ?")) {
            stmt.setString(1, requestId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRequestRow(rs) : new JSONObject();
            }
        }
    }

    private String baseRequestSelect() {
        return "SELECT r.id, r.item_id, i.title AS item_title, i.owner_id, owner.full_name AS owner_name, "
                + "r.borrower_id, borrower.full_name AS borrower_name, r.status, r.expected_return_date, r.requested_at "
                + "FROM borrow_requests r "
                + "INNER JOIN items i ON r.item_id = i.id "
                + "INNER JOIN users owner ON i.owner_id = owner.id "
                + "INNER JOIN users borrower ON r.borrower_id = borrower.id ";
    }

    private JSONObject mapRequestRow(ResultSet rs) throws SQLException {
        JSONObject obj = new JSONObject();
        obj.put("id", rs.getString("id"));
        obj.put("itemId", rs.getString("item_id"));
        obj.put("itemTitle", rs.getString("item_title"));
        obj.put("ownerId", rs.getString("owner_id"));
        obj.put("ownerName", rs.getString("owner_name"));
        obj.put("borrowerId", rs.getString("borrower_id"));
        obj.put("borrowerName", rs.getString("borrower_name"));
        obj.put("status", rs.getString("status"));
        obj.put("expectedReturnDate", rs.getString("expected_return_date"));
        obj.put("requestedAt", rs.getLong("requested_at"));
        return obj;
    }

    private static class RequestRow {
        String id;
        String itemId;
        String ownerId;
        String borrowerId;
        String status;
        String expectedReturnDate;
        boolean itemAvailable;
    }
}
