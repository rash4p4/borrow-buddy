package com.borrowbuddy.backend.filter;

import com.borrowbuddy.backend.service.AuthService;
import com.borrowbuddy.backend.util.JsonUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Enforces server-verified Bearer token authentication on protected /api/* routes.
 */
@WebFilter("/api/*")
public class AuthFilter implements Filter {

    public static final String ATTR_AUTH_USER_ID = "authUserId";
    public static final String ATTR_AUTH_TOKEN = "authToken";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String contextPath = req.getContextPath();
        String path = req.getRequestURI().substring(contextPath.length());
        String method = req.getMethod();

        if (isPublicEndpoint(path, method)) {
            chain.doFilter(request, response);
            return;
        }

        String authHeader = req.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required");
            return;
        }

        String rawToken = authHeader.substring("Bearer ".length()).trim();
        if (rawToken.isEmpty()) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Invalid authorization token");
            return;
        }

        try {
            String userId = AuthService.getInstance().resolveUserIdForToken(rawToken);
            if (userId == null) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Session expired or invalid");
                return;
            }
            req.setAttribute(ATTR_AUTH_USER_ID, userId);
            req.setAttribute(ATTR_AUTH_TOKEN, rawToken);
            chain.doFilter(request, response);
        } catch (SQLException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Authentication lookup failed");
        }
    }

    private boolean isPublicEndpoint(String path, String method) {
        if ("/api/health".equals(path) && "GET".equalsIgnoreCase(method)) {
            return true;
        }
        if ("/api/auth/login".equals(path) && "POST".equalsIgnoreCase(method)) {
            return true;
        }
        if ("/api/auth/register".equals(path) && "POST".equalsIgnoreCase(method)) {
            return true;
        }
        if ("/api/categories".equals(path) && "GET".equalsIgnoreCase(method)) {
            return true;
        }
        if (path.startsWith("/api/images/") && "GET".equalsIgnoreCase(method)) {
            return true;
        }
        return (path.equals("/api/items") || path.startsWith("/api/items/"))
                && "GET".equalsIgnoreCase(method);
    }
}
