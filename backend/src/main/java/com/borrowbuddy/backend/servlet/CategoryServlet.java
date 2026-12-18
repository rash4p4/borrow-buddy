package com.borrowbuddy.backend.servlet;

import com.borrowbuddy.backend.service.ItemService;
import com.borrowbuddy.backend.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Handles GET /api/categories.
 */
@WebServlet("/api/categories")
public class CategoryServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            JSONArray categories = ItemService.getInstance().listCategories();
            JSONObject out = new JSONObject();
            out.put("categories", categories);
            JsonUtil.writeJson(resp, HttpServletResponse.SC_OK, out);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
        }
    }
}
