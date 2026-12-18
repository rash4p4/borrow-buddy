package com.borrowbuddy.backend.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * Helper for bounded JSON request parsing and standardized JSON responses.
 */
public final class JsonUtil {

    private static final int MAX_BODY_CHARS = 65536;

    private JsonUtil() {
    }

    public static JSONObject readJsonBody(HttpServletRequest req) throws IOException, JSONException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            char[] buffer = new char[1024];
            int read;
            int total = 0;
            while ((read = reader.read(buffer)) != -1) {
                total += read;
                if (total > MAX_BODY_CHARS) {
                    throw new IOException("Request body too large");
                }
                sb.append(buffer, 0, read);
            }
        }
        String raw = sb.toString().trim();
        if (raw.isEmpty()) {
            return new JSONObject();
        }
        return new JSONObject(raw);
    }

    public static void writeJson(HttpServletResponse resp, int statusCode, JSONObject body) throws IOException {
        resp.setStatus(statusCode);
        resp.setContentType("application/json; charset=UTF-8");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        try (PrintWriter out = resp.getWriter()) {
            out.print(body.toString());
        }
    }

    public static void writeError(HttpServletResponse resp, int statusCode, String message) throws IOException {
        JSONObject err = new JSONObject();
        err.put("error", message);
        writeJson(resp, statusCode, err);
    }
}
