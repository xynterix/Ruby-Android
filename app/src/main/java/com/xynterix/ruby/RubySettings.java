package com.xynterix.ruby;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.TextUtils;

import java.util.Locale;

/**
 * Single local source of truth for editable Ruby configuration.
 * Identifiers are stored as strings so leading zeroes are preserved.
 */
public final class RubySettings {
    private static final String PREFS_NAME = "ruby_local_settings";
    private static final String KEY_BASE_URL = "base_url";
    private static final String KEY_START_NUMBER = "start_number";
    private static final String KEY_END_NUMBER = "end_number";
    private static final String KEY_DELAY_SECONDS = "delay_seconds";
    private static final String KEY_BATCH_SIZE = "batch_size";

    public static final String DEFAULT_BASE_URL = "https://example.com";
    public static final String DEFAULT_START_NUMBER = "000000000";
    public static final String DEFAULT_END_NUMBER = "000000000";
    public static final String DEFAULT_DELAY_SECONDS = "0.5";
    public static final String DEFAULT_BATCH_SIZE = "200";

    private RubySettings() { }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getBaseUrl(Context c) {
        return prefs(c).getString(KEY_BASE_URL, DEFAULT_BASE_URL);
    }

    public static String getStartNumber(Context c) {
        return prefs(c).getString(KEY_START_NUMBER, DEFAULT_START_NUMBER);
    }

    public static String getEndNumber(Context c) {
        return prefs(c).getString(KEY_END_NUMBER, DEFAULT_END_NUMBER);
    }

    public static String getDelaySeconds(Context c) {
        return prefs(c).getString(KEY_DELAY_SECONDS, DEFAULT_DELAY_SECONDS);
    }

    public static String getBatchSize(Context c) {
        return prefs(c).getString(KEY_BATCH_SIZE, DEFAULT_BATCH_SIZE);
    }

    public static boolean save(Context c, String baseUrl, String start, String end,
                               String delay, String batch) {
        String normalizedUrl = baseUrl == null ? "" : baseUrl.trim();
        if (TextUtils.isEmpty(normalizedUrl)) return false;

        Uri uri = Uri.parse(normalizedUrl);
        String scheme = uri.getScheme();
        if (uri.getHost() == null || scheme == null
                || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
            return false;
        }

        String startValue = digitsOnly(start);
        String endValue = digitsOnly(end);
        if (startValue == null || endValue == null
                || startValue.length() > 20 || endValue.length() > 20) return false;

        // Compare normalized numeric values while retaining original strings for display/storage.
        if (compareNumericStrings(startValue, endValue) > 0) return false;

        double delayValue;
        int batchValue;
        try {
            delayValue = Double.parseDouble(delay.trim());
            batchValue = Integer.parseInt(batch.trim());
        } catch (Exception e) {
            return false;
        }
        if (Double.isNaN(delayValue) || Double.isInfinite(delayValue)
                || delayValue < 0 || delayValue > 3600
                || batchValue < 1 || batchValue > 10000) return false;

        return prefs(c).edit()
                .putString(KEY_BASE_URL, normalizedUrl)
                .putString(KEY_START_NUMBER, startValue)
                .putString(KEY_END_NUMBER, endValue)
                .putString(KEY_DELAY_SECONDS, String.format(Locale.US, "%s", delayValue))
                .putString(KEY_BATCH_SIZE, Integer.toString(batchValue))
                .commit();
    }

    private static String digitsOnly(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return null;
        for (int i = 0; i < trimmed.length(); i++) {
            if (!Character.isDigit(trimmed.charAt(i))) return null;
        }
        return trimmed;
    }

    private static int compareNumericStrings(String left, String right) {
        String a = stripLeadingZeros(left);
        String b = stripLeadingZeros(right);
        if (a.length() != b.length()) return Integer.compare(a.length(), b.length());
        return a.compareTo(b);
    }

    private static String stripLeadingZeros(String value) {
        int i = 0;
        while (i < value.length() - 1 && value.charAt(i) == '0') i++;
        return value.substring(i);
    }
}
