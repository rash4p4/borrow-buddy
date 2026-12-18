# Borrow Buddy Java Servlet Backend

This folder contains the Apache Tomcat Java Servlet backend for **Borrow Buddy**, backed by a central **SQLite** database accessed via **JDBC**.

## Requirements
- Java 17 or newer
- Apache Tomcat **10.1+** (Jakarta Servlet 6.0)
- Gradle (or use the project's `./gradlew` wrapper)

## Build the WAR File
From the project root directory, run:
```bash
./gradlew -p backend clean test war
```
This builds:
`backend/build/libs/borrow-buddy-backend.war`

## Deploy on Apache Tomcat 10.1+
1. (Optional) Set `BORROW_BUDDY_DB_PATH` in your environment if you want the central SQLite database stored at a custom path (defaults to `~/borrow-buddy/borrow_buddy_server.db`), and `BORROW_BUDDY_UPLOAD_DIR` for uploaded item photos (defaults to `~/borrow-buddy/uploads`).
2. Copy `backend/build/libs/borrow-buddy-backend.war` into your Tomcat `webapps/` folder as `borrow-buddy.war`.
3. Start Tomcat (`bin/startup.sh` or `bin/startup.bat`).
4. Verify the server is running:
   `GET http://localhost:8080/borrow-buddy/api/health`

## REST API Endpoints
- `GET /api/health` — Server and SQLite JDBC health check
- `POST /api/auth/register` — Register a new user and return a Bearer session token
- `POST /api/auth/login` — Authenticate user and return a Bearer session token
- `POST /api/auth/logout` — Revoke the current Bearer session token *(Protected)*
- `GET /api/profile`, `PUT /api/profile` — View or update the signed-in user's profile *(Protected)*
- `GET /api/categories` — List item categories
- `GET /api/items`, `GET /api/items/{id}` — List/filter or view item details
- `POST /api/items`, `PUT /api/items/{id}`, `DELETE /api/items/{id}` — Create, edit, or delete your own item (supports optional `imagePath`) *(Protected)*
- `POST /api/images` — Upload a multipart item image (`file` part, JPEG/PNG/WEBP up to 5 MB), returning `{"imagePath": "/api/images/..."}` *(Protected)*
- `GET /api/images/{filename}` — Serve an uploaded item photo
- `GET /api/requests?type=incoming|outgoing|borrowings|history` — List requests/borrowings/history *(Protected)*
- `POST /api/requests` — Create a borrow request *(Protected)*
- `POST /api/requests/{id}/approve`, `/reject`, `/return` — Owner/borrower state transitions *(Protected)*
