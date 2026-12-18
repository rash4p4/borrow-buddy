# Borrow Buddy

**Borrow Buddy** is a free peer-to-peer borrowing and lending Android application built with Java, XML layouts, Material Components, and a Java Servlet + Apache Tomcat + JDBC + central SQLite backend.

## Architecture
- **Android Client (`/app`)**: Native Java + XML + ViewBinding + Jetpack Navigation + Android Photo Picker (`ActivityResultContracts.PickVisualMedia`). Communicates over HTTP/HTTPS REST APIs (`HttpURLConnection` + `org.json`) and supports an optional offline local SQLite mode in **Server Settings**.
- **Backend Server (`/backend`)**: Java Servlets (Jakarta Servlet 6.0 for Apache Tomcat 10.1+) + JDBC + central SQLite database (`PRAGMA foreign_keys = ON`, WAL mode) + server-side photo storage (`/api/images`).

## Deliverables
- **Android APK**: `app/build/outputs/apk/debug/app-debug.apk` (you can also export a release APK/AAB via the AI Studio settings menu)
- **Backend WAR**: `backend/build/libs/borrow-buddy-backend.war`

## Running the Backend (Apache Tomcat 10.1+)
1. Build and test the WAR file:
   ```bash
   ./gradlew -p backend test war
   ```
2. Copy `backend/build/libs/borrow-buddy-backend.war` to your Tomcat `webapps/` folder as `borrow-buddy.war`.
3. Optional environment variables:
   - `BORROW_BUDDY_DB_PATH` — custom SQLite database file path (default: `~/borrow-buddy/borrow_buddy_server.db`)
   - `BORROW_BUDDY_UPLOAD_DIR` — custom folder for uploaded item photos (default: `~/borrow-buddy/uploads`)
4. Start Tomcat and check health at `http://localhost:8080/borrow-buddy/api/health`.

## Running the Android App & Connecting to the Server
1. Install `app/build/outputs/apk/debug/app-debug.apk` on an Android device or emulator (or run from Android Studio).
2. Open **Server Settings** on the Login or Profile screen:
   - **Android Emulator**: use `http://10.0.2.2:8080/borrow-buddy` (default).
   - **Physical Phone on Wi-Fi**: use `http://<YOUR_PC_LAN_IP>:8080/borrow-buddy`.
   - **Single-device Demo**: toggle **Use local offline SQLite** to test without running Tomcat.

## Running Automated Tests
- Android Unit & Robolectric Tests:
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- Backend Integration Tests:
  ```bash
  ./gradlew -p backend test
  ```
