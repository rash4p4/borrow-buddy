package com.borrowbuddy.backend.service;

import com.borrowbuddy.backend.db.DatabaseManager;
import com.borrowbuddy.backend.security.PasswordUtil;
import com.borrowbuddy.backend.util.ApiException;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Handles user registration, login, session tokens, and profile updates via JDBC.
 */
public class AuthService {

    private static final long SESSION_TTL_MS = 30L * 24L * 60L * 60L * 1000L; // 30 days
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static AuthService instance;
    private final DatabaseManager dbManager;

    public AuthService(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public static synchronized AuthService getInstance() {
        if (instance == null) {
            instance = new AuthService(DatabaseManager.getInstance());
        }
        return instance;
    }

    public JSONObject register(String fullName,
                               String email,
                               String phone,
                               String department,
                               String password) throws SQLException, ApiException {
        String cleanName = trimOrEmpty(fullName);
        String cleanEmail = trimOrEmpty(email).toLowerCase(Locale.US);
        String cleanPhone = trimOrEmpty(phone);
        String cleanDept = trimOrEmpty(department);

        if (cleanName.isEmpty()) {
            throw new ApiException(400, "Full name is required");
        }
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            throw new ApiException(400, "Valid email address is required");
        }
        if (cleanPhone.length() < 7) {
            throw new ApiException(400, "Valid phone number is required");
        }
        if (password == null || password.length() < 6) {
            throw new ApiException(400, "Password must be at least 6 characters");
        }
        if (cleanDept.isEmpty()) {
            cleanDept = "Campus Member";
        }

        try (Connection conn = dbManager.getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT id FROM users WHERE email = ?")) {
                check.setString(1, cleanEmail);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        throw new ApiException(409, "An account with this email already exists");
                    }
                }
            }

            String userId = UUID.randomUUID().toString();
            long now = System.currentTimeMillis();
            String passwordHash = PasswordUtil.hashPassword(password);

            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT INTO users (id, full_name, email, phone, department, password_hash, created_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                insert.setString(1, userId);
                insert.setString(2, cleanName);
                insert.setString(3, cleanEmail);
                insert.setString(4, cleanPhone);
                insert.setString(5, cleanDept);
                insert.setString(6, passwordHash);
                insert.setLong(7, now);
                insert.executeUpdate();
            }

            String token = createSession(conn, userId);
            JSONObject result = new JSONObject();
            result.put("token", token);
            result.put("user", getProfileById(conn, userId));
            return result;
        }
    }

    public JSONObject login(String email, String password) throws SQLException, ApiException {
        String cleanEmail = trimOrEmpty(email).toLowerCase(Locale.US);
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches() || password == null || password.isEmpty()) {
            throw new ApiException(400, "Email and password are required");
        }

        try (Connection conn = dbManager.getConnection()) {
            String userId = null;
            String storedHash = null;
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT id, password_hash FROM users WHERE email = ?")) {
                stmt.setString(1, cleanEmail);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        userId = rs.getString("id");
                        storedHash = rs.getString("password_hash");
                    }
                }
            }

            if (userId == null || !PasswordUtil.verifyPassword(password, storedHash)) {
                throw new ApiException(401, "Invalid email or password");
            }

            String token = createSession(conn, userId);
            JSONObject result = new JSONObject();
            result.put("token", token);
            result.put("user", getProfileById(conn, userId));
            return result;
        }
    }

    public void logout(String rawToken) throws SQLException {
        if (rawToken == null || rawToken.trim().isEmpty()) {
            return;
        }
        String tokenHash = PasswordUtil.hashToken(rawToken);
        try (Connection conn = dbManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "DELETE FROM sessions WHERE token_hash = ?")) {
            stmt.setString(1, tokenHash);
            stmt.executeUpdate();
        }
    }

    public String resolveUserIdForToken(String rawToken) throws SQLException {
        String tokenHash = PasswordUtil.hashToken(rawToken);
        long now = System.currentTimeMillis();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT user_id, expires_at FROM sessions WHERE token_hash = ?")) {
            stmt.setString(1, tokenHash);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    long expiresAt = rs.getLong("expires_at");
                    if (expiresAt > now) {
                        return rs.getString("user_id");
                    }
                }
            }
        }
        return null;
    }

    public JSONObject getProfile(String userId) throws SQLException, ApiException {
        try (Connection conn = dbManager.getConnection()) {
            JSONObject profile = getProfileById(conn, userId);
            if (profile == null) {
                throw new ApiException(404, "User not found");
            }
            return profile;
        }
    }

    public JSONObject updateProfile(String userId,
                                    String fullName,
                                    String phone,
                                    String department) throws SQLException, ApiException {
        String cleanName = trimOrEmpty(fullName);
        String cleanPhone = trimOrEmpty(phone);
        String cleanDept = trimOrEmpty(department);
        if (cleanName.isEmpty()) {
            throw new ApiException(400, "Full name is required");
        }
        if (cleanPhone.length() < 7) {
            throw new ApiException(400, "Valid phone number is required");
        }

        try (Connection conn = dbManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE users SET full_name = ?, phone = ?, department = ? WHERE id = ?")) {
            stmt.setString(1, cleanName);
            stmt.setString(2, cleanPhone);
            stmt.setString(3, cleanDept.isEmpty() ? "Campus Member" : cleanDept);
            stmt.setString(4, userId);
            int updated = stmt.executeUpdate();
            if (updated == 0) {
                throw new ApiException(404, "User not found");
            }
            return getProfileById(conn, userId);
        }
    }

    private String createSession(Connection conn, String userId) throws SQLException {
        String rawToken = PasswordUtil.generateSessionToken();
        String tokenHash = PasswordUtil.hashToken(rawToken);
        long now = System.currentTimeMillis();
        long expiresAt = now + SESSION_TTL_MS;

        try (PreparedStatement stmt = conn.prepareStatement(
                "INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)")) {
            stmt.setString(1, tokenHash);
            stmt.setString(2, userId);
            stmt.setLong(3, now);
            stmt.setLong(4, expiresAt);
            stmt.executeUpdate();
        }
        return rawToken;
    }

    private JSONObject getProfileById(Connection conn, String userId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT id, full_name, email, phone, department FROM users WHERE id = ?")) {
            stmt.setString(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                JSONObject user = new JSONObject();
                user.put("id", rs.getString("id"));
                user.put("fullName", rs.getString("full_name"));
                user.put("email", rs.getString("email"));
                user.put("phone", rs.getString("phone"));
                user.put("department", rs.getString("department"));
                return user;
            }
        }
    }

    private String trimOrEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
