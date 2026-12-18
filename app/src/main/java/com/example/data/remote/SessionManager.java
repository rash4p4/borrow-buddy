package com.example.data.remote;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.model.User;

/**
 * Manages the active REST session token, cached user profile, and Tomcat server URL.
 */
public final class SessionManager {

    private static final String PREFS_NAME = "borrow_buddy_remote_prefs";
    private static final String KEY_BASE_URL = "server_base_url";
    private static final String KEY_USE_LOCAL_SQLITE = "use_local_sqlite";
    private static final String KEY_TOKEN = "auth_bearer_token";
    private static final String KEY_USER_ID = "auth_user_id";
    private static final String KEY_USER_NAME = "auth_user_name";
    private static final String KEY_USER_EMAIL = "auth_user_email";
    private static final String KEY_USER_PHONE = "auth_user_phone";
    private static final String KEY_USER_DEPT = "auth_user_dept";

    public static final String DEFAULT_BASE_URL = "http://10.0.2.2:8080/borrow-buddy";

    private static SessionManager instance;
    private final SharedPreferences prefs;

    private SessionManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized SessionManager getInstance(Context context) {
        if (instance == null) {
            instance = new SessionManager(context);
        }
        return instance;
    }

    public String getBaseUrl() {
        String url = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL);
        if (url == null || url.trim().isEmpty()) {
            return DEFAULT_BASE_URL;
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public void setBaseUrl(String baseUrl) {
        String clean = baseUrl == null ? DEFAULT_BASE_URL : baseUrl.trim();
        while (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        prefs.edit().putString(KEY_BASE_URL, clean).apply();
    }

    public boolean isLocalSqliteMode() {
        return prefs.getBoolean(KEY_USE_LOCAL_SQLITE, false);
    }

    public void setLocalSqliteMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_USE_LOCAL_SQLITE, enabled).apply();
    }

    public void saveSession(String token, User user) {
        prefs.edit()
                .putString(KEY_TOKEN, token)
                .putString(KEY_USER_ID, user.getId())
                .putString(KEY_USER_NAME, user.getFullName())
                .putString(KEY_USER_EMAIL, user.getEmail())
                .putString(KEY_USER_PHONE, user.getPhone())
                .putString(KEY_USER_DEPT, user.getDepartment())
                .apply();
    }

    public void updateUser(User user) {
        prefs.edit()
                .putString(KEY_USER_NAME, user.getFullName())
                .putString(KEY_USER_PHONE, user.getPhone())
                .putString(KEY_USER_DEPT, user.getDepartment())
                .apply();
    }

    public void clearSession() {
        prefs.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_USER_ID)
                .remove(KEY_USER_NAME)
                .remove(KEY_USER_EMAIL)
                .remove(KEY_USER_PHONE)
                .remove(KEY_USER_DEPT)
                .apply();
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, null);
    }

    public User getCachedUser() {
        String id = prefs.getString(KEY_USER_ID, null);
        String name = prefs.getString(KEY_USER_NAME, null);
        String email = prefs.getString(KEY_USER_EMAIL, null);
        if (id == null || name == null || email == null) {
            return null;
        }
        return new User(
                id,
                name,
                email,
                prefs.getString(KEY_USER_PHONE, ""),
                prefs.getString(KEY_USER_DEPT, "")
        );
    }

    public boolean isLoggedIn() {
        return getToken() != null && getCachedUser() != null;
    }
}
