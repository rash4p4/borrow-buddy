package com.borrowbuddy.backend.db;

import org.sqlite.SQLiteConfig;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Central SQLite JDBC connection manager for the Borrow Buddy servlet backend.
 * Ensures foreign keys and WAL mode are enabled on every connection.
 */
public final class DatabaseManager {

    private static DatabaseManager instance;

    private final String jdbcUrl;
    private volatile boolean initialized = false;

    public DatabaseManager(String dbFilePath) {
        File dbFile = new File(dbFilePath);
        File parent = dbFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        this.jdbcUrl = "jdbc:sqlite:" + dbFile.getAbsolutePath();
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            String configuredPath = System.getenv("BORROW_BUDDY_DB_PATH");
            if (configuredPath == null || configuredPath.trim().isEmpty()) {
                configuredPath = System.getProperty("user.home")
                        + File.separator + "borrow-buddy"
                        + File.separator + "borrow_buddy_server.db";
            }
            instance = new DatabaseManager(configuredPath);
        }
        return instance;
    }

    public Connection getConnection() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite JDBC driver not found", e);
        }

        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);

        Connection conn = DriverManager.getConnection(jdbcUrl, config.toProperties());
        if (!initialized) {
            synchronized (this) {
                if (!initialized) {
                    initializeSchema(conn);
                    initialized = true;
                }
            }
        }
        return conn;
    }

    private void initializeSchema(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA journal_mode = WAL;");
            stmt.execute("PRAGMA foreign_keys = ON;");

            stmt.execute("CREATE TABLE IF NOT EXISTS users ("
                    + "id TEXT PRIMARY KEY, "
                    + "full_name TEXT NOT NULL, "
                    + "email TEXT NOT NULL UNIQUE, "
                    + "phone TEXT NOT NULL, "
                    + "department TEXT NOT NULL, "
                    + "password_hash TEXT NOT NULL, "
                    + "created_at INTEGER NOT NULL"
                    + ");");

            stmt.execute("CREATE TABLE IF NOT EXISTS sessions ("
                    + "token_hash TEXT PRIMARY KEY, "
                    + "user_id TEXT NOT NULL, "
                    + "created_at INTEGER NOT NULL, "
                    + "expires_at INTEGER NOT NULL, "
                    + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE"
                    + ");");

            stmt.execute("CREATE TABLE IF NOT EXISTS categories ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "name TEXT NOT NULL UNIQUE"
                    + ");");

            stmt.execute("CREATE TABLE IF NOT EXISTS items ("
                    + "id TEXT PRIMARY KEY, "
                    + "owner_id TEXT NOT NULL, "
                    + "category_id INTEGER NOT NULL, "
                    + "title TEXT NOT NULL, "
                    + "description TEXT NOT NULL, "
                    + "image_path TEXT, "
                    + "is_available INTEGER NOT NULL DEFAULT 1, "
                    + "created_at INTEGER NOT NULL, "
                    + "FOREIGN KEY(owner_id) REFERENCES users(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY(category_id) REFERENCES categories(id) ON DELETE RESTRICT"
                    + ");");

            stmt.execute("CREATE TABLE IF NOT EXISTS borrow_requests ("
                    + "id TEXT PRIMARY KEY, "
                    + "item_id TEXT NOT NULL, "
                    + "borrower_id TEXT NOT NULL, "
                    + "expected_return_date TEXT NOT NULL, "
                    + "status TEXT NOT NULL, "
                    + "requested_at INTEGER NOT NULL, "
                    + "responded_at INTEGER, "
                    + "FOREIGN KEY(item_id) REFERENCES items(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY(borrower_id) REFERENCES users(id) ON DELETE CASCADE"
                    + ");");

            stmt.execute("CREATE TABLE IF NOT EXISTS borrow_records ("
                    + "id TEXT PRIMARY KEY, "
                    + "request_id TEXT NOT NULL UNIQUE, "
                    + "item_id TEXT NOT NULL, "
                    + "owner_id TEXT NOT NULL, "
                    + "borrower_id TEXT NOT NULL, "
                    + "borrowed_at INTEGER NOT NULL, "
                    + "expected_return_date TEXT NOT NULL, "
                    + "returned_at INTEGER, "
                    + "status TEXT NOT NULL, "
                    + "FOREIGN KEY(request_id) REFERENCES borrow_requests(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY(item_id) REFERENCES items(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY(owner_id) REFERENCES users(id) ON DELETE CASCADE, "
                    + "FOREIGN KEY(borrower_id) REFERENCES users(id) ON DELETE CASCADE"
                    + ");");

            stmt.execute("CREATE INDEX IF NOT EXISTS idx_sessions_user_id ON sessions(user_id);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_items_owner_id ON items(owner_id);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_items_category_id ON items(category_id);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_items_available ON items(is_available);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_requests_item_id ON borrow_requests(item_id);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_requests_borrower_id ON borrow_requests(borrower_id);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_requests_status ON borrow_requests(status);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_records_item_id ON borrow_records(item_id);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_records_borrower_id ON borrow_records(borrower_id);");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_records_owner_id ON borrow_records(owner_id);");

            stmt.execute("INSERT OR IGNORE INTO categories (name) VALUES ('Books');");
            stmt.execute("INSERT OR IGNORE INTO categories (name) VALUES ('Calculators');");
            stmt.execute("INSERT OR IGNORE INTO categories (name) VALUES ('Electronics');");
            stmt.execute("INSERT OR IGNORE INTO categories (name) VALUES ('Tools');");
            stmt.execute("INSERT OR IGNORE INTO categories (name) VALUES ('Sports');");
        }
    }
}
