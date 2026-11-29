package com.xynterix.ruby;

import android.net.Uri;

import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Small, bounded connectivity check for the configured, authorized API base URL.
 * It deliberately does not enumerate identifiers or follow redirects to other hosts.
 */
public final class NetworkClient {
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 8000;
    private static final int MAX_RESPONSE_BYTES = 32 * 1024;

    public static final class CheckResult {
        public final int statusCode;
        public final String responseBody;
        public final long elapsedMs;
        public final String error;

        CheckResult(int statusCode, String responseBody, long elapsedMs, String error) {
            this.statusCode = statusCode;
            this.responseBody = responseBody == null ? "" : responseBody;
            this.elapsedMs = elapsedMs;
            this.error = error == null ? "" : error;
        }

        public boolean isHttpSuccess() {
            return statusCode >= 200 && statusCode < 300 && error.isEmpty();
        }
    }

    private NetworkClient() { }

    public static CheckResult checkBaseUrl(String configuredUrl) {
        long started = System.currentTimeMillis();
        HttpURLConnection connection = null;
        try {
            Uri uri = Uri.parse(configuredUrl == null ? "" : configuredUrl.trim());
            String scheme = uri.getScheme();
            if (uri.getHost() == null || scheme == null
                    || !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                return new CheckResult(0, "", elapsed(started), "Invalid HTTP(S) URL.");
            }

            URL url = new URL(uri.toString());
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json, text/plain, */*");
            connection.setRequestProperty("User-Agent", "Ruby-Android/1.0");
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String body = stream == null ? "" : readBounded(stream, MAX_RESPONSE_BYTES);
            String error = status >= 300 && status < 400
                    ? "The server redirected this request; redirects are not followed."
                    : (status >= 400 ? "The server returned HTTP " + status + "." : "");
            if (error.isEmpty() && !body.trim().isEmpty()) {
                error = detectApiError(body);
            }
            return new CheckResult(status, body, elapsed(started), error);
        } catch (Exception e) {
            String message = e.getMessage();
            return new CheckResult(0, "", elapsed(started),
                    e.getClass().getSimpleName() + (message == null ? "" : ": " + message));
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** Returns a message for an API-level JSON error response, or empty for other JSON. */
    static String detectApiError(String body) {
        try {
            JSONTokener tokener = new JSONTokener(body);
            Object parsed = tokener.nextValue();
            if (tokener.nextClean() != 0 || !(parsed instanceof org.json.JSONObject)) return "";
            org.json.JSONObject object = (org.json.JSONObject) parsed;
            if (!"error".equalsIgnoreCase(object.optString("status", ""))) return "";
            return object.optString("message",
                    object.optString("error", "The API reported an error."));
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String readBounded(InputStream stream, int maxBytes) throws java.io.IOException {
        try (InputStream input = stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int remaining = maxBytes;
            while (remaining > 0) {
                int read = input.read(buffer, 0, Math.min(buffer.length, remaining));
                if (read < 0) break;
                output.write(buffer, 0, read);
                remaining -= read;
            }
            if (input.read() != -1) output.write("\n[response truncated at 32 KiB]".getBytes(StandardCharsets.UTF_8));
            return output.toString("UTF-8");
        }
    }

    private static long elapsed(long started) {
        return Math.max(0, System.currentTimeMillis() - started);
    }
}
