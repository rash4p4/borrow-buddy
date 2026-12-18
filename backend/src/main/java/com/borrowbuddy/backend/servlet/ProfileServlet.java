package com.borrowbuddy.backend.servlet;

import com.borrowbuddy.backend.filter.AuthFilter;
import com.borrowbuddy.backend.service.AuthService;
import com.borrowbuddy.backend.util.ApiException;
import com.borrowbuddy.backend.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Handles GET and PUT /api/profile for the authenticated user.
 */
@WebServlet("/api/profile")
public class ProfileServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String userId = (String) req.getAttribute(AuthFilter.ATTR_AUTH_USER_ID);
        try {
            JSONObject profile = AuthService.getInstance().getProfile(userId);
            JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, profile);
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String userId = (String) req.getAttribute(AuthFilter.ATTR_AUTH_USER_ID);
        try {
            JSONObject body = JsonUtil.readJsonBody(req);
            JSONObject updated = AuthService.getInstance().updateProfile(
                    userId,
                    body.optString("fullName", ""),
                    body.optString("phone", ""),
                    body.optString("department", "")
            );
            JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, updated);
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        } catch (JSONException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON payload");
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }
}
