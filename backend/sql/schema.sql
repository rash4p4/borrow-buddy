PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS users (
    id TEXT PRIMARY KEY,
    full_name TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    phone TEXT NOT NULL,
    department TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS sessions (
    token_hash TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    expires_at INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS categories (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS items (
    id TEXT PRIMARY KEY,
    owner_id TEXT NOT NULL,
    category_id INTEGER NOT NULL,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    image_path TEXT,
    is_available INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS borrow_requests (
    id TEXT PRIMARY KEY,
    item_id TEXT NOT NULL,
    borrower_id TEXT NOT NULL,
    expected_return_date TEXT NOT NULL,
    status TEXT NOT NULL,
    requested_at INTEGER NOT NULL,
    responded_at INTEGER,
    FOREIGN KEY (item_id) REFERENCES items(id) ON DELETE CASCADE,
    FOREIGN KEY (borrower_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS borrow_records (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL UNIQUE,
    item_id TEXT NOT NULL,
    owner_id TEXT NOT NULL,
    borrower_id TEXT NOT NULL,
    borrowed_at INTEGER NOT NULL,
    expected_return_date TEXT NOT NULL,
    returned_at INTEGER,
    status TEXT NOT NULL,
    FOREIGN KEY (request_id) REFERENCES borrow_requests(id) ON DELETE CASCADE,
    FOREIGN KEY (item_id) REFERENCES items(id) ON DELETE CASCADE,
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (borrower_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sessions_user_id ON sessions(user_id);
CREATE INDEX IF NOT EXISTS idx_items_owner_id ON items(owner_id);
CREATE INDEX IF NOT EXISTS idx_items_category_id ON items(category_id);
CREATE INDEX IF NOT EXISTS idx_items_available ON items(is_available);
CREATE INDEX IF NOT EXISTS idx_requests_item_id ON borrow_requests(item_id);
CREATE INDEX IF NOT EXISTS idx_requests_borrower_id ON borrow_requests(borrower_id);
CREATE INDEX IF NOT EXISTS idx_requests_status ON borrow_requests(status);
CREATE INDEX IF NOT EXISTS idx_records_item_id ON borrow_records(item_id);
CREATE INDEX IF NOT EXISTS idx_records_borrower_id ON borrow_records(borrower_id);
CREATE INDEX IF NOT EXISTS idx_records_owner_id ON borrow_records(owner_id);

INSERT OR IGNORE INTO categories (name) VALUES ('Books');
INSERT OR IGNORE INTO categories (name) VALUES ('Calculators');
INSERT OR IGNORE INTO categories (name) VALUES ('Electronics');
INSERT OR IGNORE INTO categories (name) VALUES ('Tools');
INSERT OR IGNORE INTO categories (name) VALUES ('Sports');
