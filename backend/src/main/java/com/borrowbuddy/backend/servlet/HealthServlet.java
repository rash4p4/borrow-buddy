package com.borrowbuddy.backend.servlet;

import com.borrowbuddy.backend.db.DatabaseManager;
import com.borrowbuddy.backend.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Health check endpoint verifying Tomcat and SQLite JDBC connectivity.
 */
@WebServlet("/api/health")
public class HealthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try (Connection conn = DatabaseManager.getInstance().getConnection()) {
            JSONObject out = new JSONObject();
            out.put("status", conn.isValid(2) ? "ok" : "degraded");
            out.put("service", "borrow-buddy-backend");
            JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, out);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database unavailable");
        }
    }
}
