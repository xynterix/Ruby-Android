package com.xynterix.ruby;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.Iterator;

/** Converts API JSON into compact, human-readable text suitable for the UI and clipboard. */
public final class HumanReadableFormatter {
    private static final int MAX_DEPTH = 8;
    private HumanReadableFormatter() { }

    public static String format(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "No response details were returned.";
        String trimmed = raw.trim();
        if (trimmed.startsWith("<")) {
            return "The server returned a web page instead of API response data.";
        }
        try {
            JSONTokener tokener = new JSONTokener(trimmed);
            Object parsed = tokener.nextValue();
            if (tokener.nextClean() != 0) {
                return "Response received, but it contains extra content that cannot be displayed safely.";
            }
            StringBuilder out = new StringBuilder();
            append(out, parsed, null, 0);
            String result = out.toString().trim();
            return result.isEmpty() ? "No response details were returned." : result;
        } catch (Exception e) {
            // Permit readable plain text, but never leak malformed JSON or markup into the UI.
            if (!trimmed.startsWith("{") && !trimmed.startsWith("[")
                    && !trimmed.startsWith("\"") && !trimmed.startsWith("<")) {
                return trimmed.replace("\r\n", "\n").replace('\r', '\n');
            }
            return "Response received, but its details could not be formatted.";
        }
    }

    private static void append(StringBuilder out, Object value, String key, int depth)
            throws JSONException {
        if (depth > MAX_DEPTH) {
            out.append("Additional nested details omitted.\n");
            return;
        }
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            if (object.length() == 0) {
                out.append("No details provided.\n");
                return;
            }
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String childKey = keys.next();
                Object child = object.get(childKey);
                if (child instanceof JSONObject || child instanceof JSONArray) {
                    out.append(humanize(childKey)).append('\n');
                    append(out, child, childKey, depth + 1);
                } else {
                    out.append(humanize(childKey)).append(": ")
                            .append(displayValue(child)).append('\n');
                }
            }
        } else if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            if (array.length() == 0) {
                out.append("No entries found.\n");
                return;
            }
            for (int i = 0; i < array.length(); i++) {
                if (array.length() > 1) out.append("Entry ").append(i + 1).append('\n');
                append(out, array.get(i), key, depth + 1);
                if (i < array.length() - 1) out.append('\n');
            }
        } else {
            if (key != null) out.append(humanize(key)).append(": ");
            out.append(displayValue(value)).append('\n');
        }
    }

    private static String displayValue(Object value) {
        if (value == null || value == JSONObject.NULL) return "Not provided";
        if (value instanceof Boolean) return ((Boolean) value) ? "Yes" : "No";
        String text = String.valueOf(value).trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) return "Not provided";
        return text;
    }

    private static String humanize(String key) {
        if (key == null || key.isEmpty()) return "Details";
        String spaced = key.replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                .replace('_', ' ').replace('-', ' ').trim();
        String[] words = spaced.split("\\s+");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (result.length() > 0) result.append(' ');
            if (word.length() <= 3 && word.equals(word.toUpperCase())) result.append(word);
            else result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }
}
