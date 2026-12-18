package com.example.data.remote;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.AttrRes;
import androidx.annotation.DrawableRes;
import androidx.core.widget.ImageViewCompat;

import com.google.android.material.color.MaterialColors;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pure-Java asynchronous image loader with in-memory LRU caching and graceful placeholders.
 * Supports backend relative paths (/api/images/...), http(s) URLs, file:// paths, and content:// URIs.
 */
public final class ImageLoader {

    private static final int MAX_CACHE_BYTES_KB = 8 * 1024;
    private static ImageLoader instance;

    private final Context appContext;
    private final LruCache<String, Bitmap> memoryCache;
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ImageLoader(Context context) {
        this.appContext = context.getApplicationContext();
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024L) / 8;
        int cacheSizeKb = Math.min(MAX_CACHE_BYTES_KB, Math.max(2048, maxKb));
        this.memoryCache = new LruCache<String, Bitmap>(cacheSizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public static synchronized ImageLoader getInstance(Context context) {
        if (instance == null) {
            instance = new ImageLoader(context);
        }
        return instance;
    }

    public void load(ImageView imageView,
                     String imagePath,
                     int targetMaxPx,
                     @DrawableRes int fallbackResId,
                     @AttrRes int fallbackTintAttr,
                     int fallbackPaddingDp) {
        String resolved = resolveSource(imagePath);
        if (resolved == null) {
            imageView.setTag(null);
            applyFallback(imageView, fallbackResId, fallbackTintAttr, fallbackPaddingDp);
            return;
        }

        imageView.setTag(resolved);
        Bitmap cached = memoryCache.get(resolved);
        if (cached != null) {
            applyBitmap(imageView, cached);
            return;
        }

        applyFallback(imageView, fallbackResId, fallbackTintAttr, fallbackPaddingDp);
        executor.execute(() -> {
            Bitmap loaded = fetchAndDecode(resolved, targetMaxPx);
            mainHandler.post(() -> {
                Object currentTag = imageView.getTag();
                if (!resolved.equals(currentTag)) {
                    return;
                }
                if (loaded != null) {
                    memoryCache.put(resolved, loaded);
                    applyBitmap(imageView, loaded);
                } else {
                    applyFallback(imageView, fallbackResId, fallbackTintAttr, fallbackPaddingDp);
                }
            });
        });
    }

    private String resolveSource(String imagePath) {
        if (imagePath == null) {
            return null;
        }
        String trimmed = imagePath.trim();
        if (trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed)) {
            return null;
        }
        if (trimmed.startsWith("/api/")) {
            return SessionManager.getInstance(appContext).getBaseUrl() + trimmed;
        }
        return trimmed;
    }

    private void applyBitmap(ImageView imageView, Bitmap bitmap) {
        imageView.setPadding(0, 0, 0, 0);
        ImageViewCompat.setImageTintList(imageView, null);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setImageBitmap(bitmap);
    }

    private void applyFallback(ImageView imageView,
                               @DrawableRes int fallbackResId,
                               @AttrRes int fallbackTintAttr,
                               int fallbackPaddingDp) {
        int padPx = Math.round(fallbackPaddingDp * imageView.getResources().getDisplayMetrics().density);
        imageView.setPadding(padPx, padPx, padPx, padPx);
        imageView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        imageView.setImageResource(fallbackResId);
        int tint = MaterialColors.getColor(imageView, fallbackTintAttr, 0);
        ImageViewCompat.setImageTintList(imageView, ColorStateList.valueOf(tint));
    }

    private Bitmap fetchAndDecode(String source, int targetMaxPx) {
        HttpURLConnection conn = null;
        try {
            byte[] bytes;
            if (source.startsWith("http://") || source.startsWith("https://")) {
                URL url = new URL(source);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(8000);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    return null;
                }
                try (InputStream is = conn.getInputStream()) {
                    bytes = readAllBytes(is);
                }
            } else if (source.startsWith("content://")) {
                try (InputStream is = appContext.getContentResolver().openInputStream(Uri.parse(source))) {
                    if (is == null) {
                        return null;
                    }
                    bytes = readAllBytes(is);
                }
            } else {
                String path = source.startsWith("file://")
                        ? Uri.parse(source).getPath()
                        : source;
                if (path == null) {
                    return null;
                }
                File file = new File(path);
                if (!file.isFile()) {
                    return null;
                }
                try (InputStream is = new FileInputStream(file)) {
                    bytes = readAllBytes(is);
                }
            }
            return decodeSampled(bytes, targetMaxPx);
        } catch (IOException | SecurityException e) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private byte[] readAllBytes(InputStream is) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int read;
        while ((read = is.read(buf)) != -1) {
            bos.write(buf, 0, read);
        }
        return bos.toByteArray();
    }

    private Bitmap decodeSampled(byte[] bytes, int targetMaxPx) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        int sampleSize = 1;
        int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxDim / sampleSize > targetMaxPx * 2) {
            sampleSize *= 2;
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = sampleSize;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, decodeOpts);
    }
}
