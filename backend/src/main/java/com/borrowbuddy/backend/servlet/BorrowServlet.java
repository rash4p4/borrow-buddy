package com.borrowbuddy.backend.servlet;

import com.borrowbuddy.backend.filter.AuthFilter;
import com.borrowbuddy.backend.service.BorrowService;
import com.borrowbuddy.backend.util.ApiException;
import com.borrowbuddy.backend.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Handles /api/requests endpoints for creating, approving, rejecting, and returning borrowings.
 */
@WebServlet({"/api/requests", "/api/requests/*"})
public class BorrowServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String authUserId = (String) req.getAttribute(AuthFilter.ATTR_AUTH_USER_ID);
        String type = req.getParameter("type");
        try {
            JSONArray requests = BorrowService.getInstance().listRequests(authUserId, type);
            JSONObject out = new JSONObject();
            out.put("requests", requests);
            JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, out);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String authUserId = (String) req.getAttribute(AuthFilter.ATTR_AUTH_USER_ID);
        String pathInfo = req.getPathInfo();

        try {
            if (pathInfo == null || "/".equals(pathInfo)) {
                JSONObject body = JsonUtil.readJsonBody(req);
                JSONObject created = BorrowService.getInstance().createBorrowRequest(
                        authUserId,
                        body.optString("itemId", ""),
                        body.optString("expectedReturnDate", "")
                );
                JsonUtil.writeJson(resp, HttpServletResponse.SC_CREATED, created);
                return;
            }

            String[] parts = pathInfo.substring(1).split("/");
            if (parts.length != 2) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Unknown request action");
                return;
            }

            String requestId = parts[0];
            String action = parts[1];
            JSONObject updated;
            if ("approve".equals(action)) {
                updated = BorrowService.getInstance().approveRequest(authUserId, requestId);
            } else if ("reject".equals(action)) {
                updated = BorrowService.getInstance().rejectRequest(authUserId, requestId);
            } else if ("return".equals(action)) {
                updated = BorrowService.getInstance().markReturned(authUserId, requestId);
            } else {
                JsonUtil.writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Unknown request action");
                return;
            }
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
