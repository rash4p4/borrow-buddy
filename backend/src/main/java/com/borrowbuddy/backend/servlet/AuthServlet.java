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
 * Handles /api/auth/register, /api/auth/login, and /api/auth/logout.
 */
@WebServlet("/api/auth/*")
public class AuthServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        if (pathInfo == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Unknown auth route");
            return;
        }

        try {
            if ("/register".equals(pathInfo)) {
                JSONObject body = JsonUtil.readJsonBody(req);
                JSONObject result = AuthService.getInstance().register(
                        body.optString("fullName", ""),
                        body.optString("email", ""),
                        body.optString("phone", ""),
                        body.optString("department", ""),
                        body.optString("password", "")
                );
                JsonUtil.writeJson(resp, HttpServletResponse.SC_CREATED, result);
            } else if ("/login".equals(pathInfo)) {
                JSONObject body = JsonUtil.readJsonBody(req);
                JSONObject result = AuthService.getInstance().login(
                        body.optString("email", ""),
                        body.optString("password", "")
                );
                JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, result);
            } else if ("/logout".equals(pathInfo)) {
                String token = (String) req.getAttribute(AuthFilter.ATTR_AUTH_TOKEN);
                AuthService.getInstance().logout(token);
                JSONObject out = new JSONObject();
                out.put("loggedOut", true);
                JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, out);
            } else {
                JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Unknown auth route");
            }
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        } catch (JSONException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON payload");
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }
}
