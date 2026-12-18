package com.borrowbuddy.backend.service;

import com.borrowbuddy.backend.util.ApiException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Stores and serves uploaded item photos safely inside a confined server directory.
 */
public final class ImageStorageService {

    public static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final Pattern SAFE_FILENAME_PATTERN =
            Pattern.compile("^[a-f0-9-]+\\.(jpg|png|webp)$");

    private static ImageStorageService instance;
    private final Path uploadRoot;

    public ImageStorageService(String uploadDirPath) {
        File dir = new File(uploadDirPath);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        this.uploadRoot = dir.toPath().toAbsolutePath().normalize();
    }

    public static synchronized ImageStorageService getInstance() {
        if (instance == null) {
            String configured = System.getenv("BORROW_BUDDY_UPLOAD_DIR");
            if (configured == null || configured.trim().isEmpty()) {
                configured = System.getProperty("user.home")
                        + File.separator + "borrow-buddy"
                        + File.separator + "uploads";
            }
            instance = new ImageStorageService(configured);
        }
        return instance;
    }

    public String saveImage(byte[] bytes) throws ApiException, IOException {
        if (bytes == null || bytes.length == 0) {
            throw new ApiException(400, "Image file is empty");
        }
        if (bytes.length > MAX_IMAGE_BYTES) {
            throw new ApiException(413, "Image exceeds 5 MB limit");
        }

        String ext = detectImageExtension(bytes);
        if (ext == null) {
            throw new ApiException(400, "Unsupported image format. Please upload JPEG, PNG, or WEBP.");
        }

        String filename = UUID.randomUUID().toString() + "." + ext;
        Path target = uploadRoot.resolve(filename).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new ApiException(400, "Invalid upload path");
        }
        Files.write(target, bytes);
        return "/api/images/" + filename;
    }

    public Path resolveImageForRead(String filename) throws ApiException {
        if (filename == null || !SAFE_FILENAME_PATTERN.matcher(filename).matches()) {
            throw new ApiException(404, "Image not found");
        }
        Path resolved = uploadRoot.resolve(filename).normalize();
        if (!resolved.startsWith(uploadRoot) || !Files.isRegularFile(resolved)) {
            throw new ApiException(404, "Image not found");
        }
        return resolved;
    }

    public String contentTypeFor(String filename) {
        if (filename.endsWith(".png")) {
            return "image/png";
        }
        if (filename.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }

    private String detectImageExtension(byte[] data) {
        // JPEG: FF D8 FF
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89
                && data[1] == 0x50
                && data[2] == 0x4E
                && data[3] == 0x47) {
            return "png";
        }
        // WEBP: RIFF....WEBP
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "webp";
        }
        return null;
    }
}
