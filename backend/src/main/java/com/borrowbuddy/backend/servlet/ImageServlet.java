package com.borrowbuddy.backend.servlet;

import com.borrowbuddy.backend.service.ImageStorageService;
import com.borrowbuddy.backend.util.ApiException;
import com.borrowbuddy.backend.util.JsonUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Handles multipart image uploads (POST /api/images) and image serving (GET /api/images/{name}).
 */
@WebServlet({"/api/images", "/api/images/*"})
@MultipartConfig(
        maxFileSize = ImageStorageService.MAX_IMAGE_BYTES,
        maxRequestSize = ImageStorageService.MAX_IMAGE_BYTES + (512 * 1024)
)
public class ImageServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws IOException, ServletException {
        try {
            Part filePart = req.getPart("file");
            if (filePart == null || filePart.getSize() <= 0) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Image part 'file' is required");
                return;
            }
            byte[] bytes = readAllBytes(filePart.getInputStream());
            String imagePath = ImageStorageService.getInstance().saveImage(bytes);

            JSONObject out = new JSONObject();
            out.put("imagePath", imagePath);
            JsonUtil.writeJson(resp, HttpServletResponse.SC_CREATED, out);
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        } catch (IllegalStateException e) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, "Image exceeds 5 MB limit");
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        String filename = (pathInfo != null && pathInfo.startsWith("/"))
                ? pathInfo.substring(1) : "";
        try {
            ImageStorageService storage = ImageStorageService.getInstance();
            Path filePath = storage.resolveImageForRead(filename);
            resp.setStatus(HttpServletResponse.SC_OK);
            resp.setContentType(storage.contentTypeFor(filename));
            resp.setHeader("X-Content-Type-Options", "nosniff");
            resp.setHeader("Cache-Control", "public, max-age=86400");
            Files.copy(filePath, resp.getOutputStream());
        } catch (ApiException e) {
            JsonUtil.writeError(resp, e.getStatusCode(), e.getMessage());
        }
    }

    private byte[] readAllBytes(InputStream in) throws IOException, ApiException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int total = 0;
        int read;
        try (InputStream stream = in) {
            while ((read = stream.read(chunk)) != -1) {
                total += read;
                if (total > ImageStorageService.MAX_IMAGE_BYTES) {
                    throw new ApiException(413, "Image exceeds 5 MB limit");
                }
                buffer.write(chunk, 0, read);
            }
        }
        return buffer.toByteArray();
    }
}
