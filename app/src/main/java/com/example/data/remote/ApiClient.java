package com.example.data.remote;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure-Java HTTP REST client using HttpURLConnection and org.json.
 * Executes requests on a background thread pool and delivers callbacks on the main thread.
 */
public class ApiClient {

    public interface ApiCallback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    public interface JsonResponseParser<T> {
        T parse(JSONObject json) throws JSONException;
    }

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 10000;

    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public <T> void execute(String fullUrl,
                            String method,
                            String bearerToken,
                            JSONObject requestBody,
                            JsonResponseParser<T> parser,
                            ApiCallback<T> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(fullUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod(method);
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestProperty("Accept", "application/json");

                if (bearerToken != null && !bearerToken.isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
                }

                if (requestBody != null) {
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    byte[] bytes = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(bytes);
                    }
                }

                int status = conn.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? conn.getInputStream()
                        : conn.getErrorStream();
                String raw = readStream(stream);
                JSONObject json = raw.isEmpty() ? new JSONObject() : new JSONObject(raw);

                if (status >= 200 && status < 300) {
                    T parsed = parser.parse(json);
                    postSuccess(callback, parsed);
                } else {
                    String errMsg = json.optString("error", "Request failed (HTTP " + status + ")");
                    postError(callback, errMsg);
                }
            } catch (IOException e) {
                postError(callback, "Network error: " + e.getMessage());
            } catch (JSONException e) {
                postError(callback, "Invalid response from server");
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public <T> void uploadMultipartImage(String fullUrl,
                                           String bearerToken,
                                           byte[] imageBytes,
                                           String filename,
                                           JsonResponseParser<T> parser,
                                           ApiCallback<T> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            String boundary = "BorrowBuddyBoundary" + System.currentTimeMillis();
            try {
                URL url = new URL(fullUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(20000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
                if (bearerToken != null && !bearerToken.isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
                }

                String safeName = filename == null ? "item.jpg" : filename.replace("\"", "");
                byte[] headerBytes = ("--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"file\"; filename=\"" + safeName + "\"\r\n"
                        + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
                byte[] footerBytes = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);

                conn.setFixedLengthStreamingMode(headerBytes.length + imageBytes.length + footerBytes.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(headerBytes);
                    os.write(imageBytes);
                    os.write(footerBytes);
                    os.flush();
                }

                int status = conn.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? conn.getInputStream()
                        : conn.getErrorStream();
                String raw = readStream(stream);
                JSONObject json = raw.isEmpty() ? new JSONObject() : new JSONObject(raw);

                if (status >= 200 && status < 300) {
                    T parsed = parser.parse(json);
                    postSuccess(callback, parsed);
                } else {
                    String errMsg = json.optString("error", "Image upload failed (HTTP " + status + ")");
                    postError(callback, errMsg);
                }
            } catch (IOException e) {
                postError(callback, "Image upload network error: " + e.getMessage());
            } catch (JSONException e) {
                postError(callback, "Invalid response from server");
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public ExecutorService getExecutor() {
        return executor;
    }

    public Handler getMainHandler() {
        return mainHandler;
    }

    private String readStream(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString().trim();
    }

    private <T> void postSuccess(ApiCallback<T> callback, T result) {
        mainHandler.post(() -> callback.onSuccess(result));
    }

    private <T> void postError(ApiCallback<T> callback, String message) {
        mainHandler.post(() -> callback.onError(message));
    }
}
