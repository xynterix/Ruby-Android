package com.xynterix.ruby;

import android.net.Uri;

import org.json.JSONTokener;

import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Performs one explicitly entered lookup using the documented query parameter.
 * This class intentionally has no range or bulk-enumeration interface.
 */
public final class SimLookupClient {
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 10000;
    private static final int MAX_RESPONSE_BYTES = 32 * 1024;

    private SimLookupClient() { }

    public static NetworkClient.CheckResult lookupOne(String endpoint, String number) {
        long started = System.currentTimeMillis();
        HttpURLConnection connection = null;
        try {
            String value = number == null ? "" : number.trim();
            if (value.length() < 5 || value.length() > 20 || !value.matches("[0-9]+")) {
                return new NetworkClient.CheckResult(0, "", elapsed(started),
                        "Enter one numeric identifier containing 5–20 digits.");
            }

            Uri base = Uri.parse(endpoint == null ? "" : endpoint.trim());
            String scheme = base.getScheme();
            if (base.getHost() == null || scheme == null
                    || !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                return new NetworkClient.CheckResult(0, "", elapsed(started),
                        "Configure a valid HTTP(S) API endpoint first.");
            }

            Uri requestUri = base.buildUpon().appendQueryParameter("query", value).build();
            connection = (HttpURLConnection) new URL(requestUri.toString()).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "Ruby-Android/1.0");

            int status = connection.getResponseCode();
            java.io.InputStream stream = status >= 400
                    ? connection.getErrorStream() : connection.getInputStream();
            String body = stream == null ? "" : readBounded(stream, MAX_RESPONSE_BYTES);
            String error = "";
            if (status >= 300 && status < 400) {
                error = "The server redirected this request; redirects are not followed.";
            } else if (status >= 400) {
                error = "The server returned HTTP " + status + ".";
            } else if (body.trim().isEmpty()) {
                error = "The server returned an empty response.";
            } else {
                try {
                    JSONTokener tokener = new JSONTokener(body);
                    Object parsed = tokener.nextValue();
                    if (tokener.nextClean() != 0) {
                        error = "The response contains extra content after the JSON value.";
                    } else if (!(parsed instanceof org.json.JSONObject)
                            && !(parsed instanceof org.json.JSONArray)) {
                        error = "The response is JSON, but it is neither an object nor an array.";
                    } else if (parsed instanceof org.json.JSONObject) {
                        org.json.JSONObject object = (org.json.JSONObject) parsed;
                        if ("error".equalsIgnoreCase(object.optString("status", ""))) {
                            error = object.optString("message",
                                    object.optString("error", "The API reported an error."));
                        }
                    }
                } catch (Exception e) {
                    error = "The server response is not valid JSON.";
                }
            }
            return new NetworkClient.CheckResult(status, body, elapsed(started), error);
        } catch (Exception e) {
            String message = e.getMessage();
            return new NetworkClient.CheckResult(0, "", elapsed(started),
                    e.getClass().getSimpleName() + (message == null ? "" : ": " + message));
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readBounded(java.io.InputStream stream, int maxBytes)
            throws java.io.IOException {
        try (java.io.InputStream input = stream;
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int remaining = maxBytes;
            while (remaining > 0) {
                int read = input.read(buffer, 0, Math.min(buffer.length, remaining));
                if (read < 0) break;
                output.write(buffer, 0, read);
                remaining -= read;
            }
            if (input.read() != -1) {
                output.write("\n[response truncated at 32 KiB]".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            return output.toString("UTF-8");
        }
    }

    private static long elapsed(long started) {
        return Math.max(0, System.currentTimeMillis() - started);
    }
}
