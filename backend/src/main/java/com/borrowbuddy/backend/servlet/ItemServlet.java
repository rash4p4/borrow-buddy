package com.borrowbuddy.backend.servlet;

import com.borrowbuddy.backend.filter.AuthFilter;
import com.borrowbuddy.backend.service.ItemService;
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
 * Handles /api/items and /api/items/{id} CRUD endpoints.
 */
@WebServlet({"/api/items", "/api/items/*"})
public class ItemServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String itemId = extractId(req.getPathInfo());
        try {
            if (itemId == null) {
                String category = req.getParameter("category");
                String query = req.getParameter("q");
                String ownerId = req.getParameter("ownerId");
                JSONArray items = ItemService.getInstance().listItems(category, query, ownerId);
                JSONObject out = new JSONObject();
                out.put("items", items);
                JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, out);
            } else {
                JSONObject item = ItemService.getInstance().getItemById(itemId);
                JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, item);
            }
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String authUserId = (String) req.getAttribute(AuthFilter.ATTR_AUTH_USER_ID);
        try {
            JSONObject body = JsonUtil.readJsonBody(req);
            JSONObject created = ItemService.getInstance().createItem(
                    authUserId,
                    body.optString("title", ""),
                    body.optString("description", ""),
                    body.optString("category", ""),
                    body.optBoolean("available", true),
                    body.isNull("imagePath") ? null : body.optString("imagePath", null)
            );
            JsonUtil.writeJson(resp, HttpServletResponse.SC_CREATED, created);
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        } catch (JSONException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON payload");
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String authUserId = (String) req.getAttribute(AuthFilter.ATTR_AUTH_USER_ID);
        String itemId = extractId(req.getPathInfo());
        if (itemId == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Item ID is required");
            return;
        }
        try {
            JSONObject body = JsonUtil.readJsonBody(req);
            boolean hasImageField = body.has("imagePath");
            String imagePath = body.isNull("imagePath") ? null : body.optString("imagePath", null);
            JSONObject updated = ItemService.getInstance().updateItem(
                    authUserId,
                    itemId,
                    body.optString("title", ""),
                    body.optString("description", ""),
                    body.optString("category", ""),
                    body.optBoolean("available", true),
                    imagePath,
                    hasImageField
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

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String authUserId = (String) req.getAttribute(AuthFilter.ATTR_AUTH_USER_ID);
        String itemId = extractId(req.getPathInfo());
        if (itemId == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Item ID is required");
            return;
        }
        try {
            ItemService.getInstance().deleteItem(authUserId, itemId);
            JSONObject out = new JSONObject();
            out.put("deleted", true);
            JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, out);
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }

    private String extractId(String pathInfo) {
        if (pathInfo == null || "/".equals(pathInfo)) {
            return null;
        }
        String trimmed = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        return trimmed.isEmpty() ? null : trimmed;
    }
}
