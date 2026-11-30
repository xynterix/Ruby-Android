package com.xynterix.ruby;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Durable local store. All database calls must be made off the main thread. */
public final class ResultsDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "ruby_results.db";
    private static final int DB_VERSION = 1;

    public static final class ResultRow {
        public final long id;
        public final String queryValue;
        public final int httpStatus;
        public final String responseJson;
        public final String error;
        public final String createdAt;

        ResultRow(long id, String queryValue, int httpStatus, String responseJson,
                  String error, String createdAt) {
            this.id = id;
            this.queryValue = queryValue;
            this.httpStatus = httpStatus;
            this.responseJson = responseJson;
            this.error = error;
            this.createdAt = createdAt;
        }
    }

    public ResultsDatabase(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE results (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "query_value TEXT NOT NULL," +
                "http_status INTEGER NOT NULL DEFAULT 0," +
                "response_json TEXT NOT NULL DEFAULT '[]'," +
                "error TEXT," +
                "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        db.execSQL("CREATE INDEX idx_results_query ON results(query_value)");
        db.execSQL("CREATE INDEX idx_results_created ON results(created_at)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Keep existing user data. Add explicit migrations here for future schema versions.
    }

    public long insertResult(String queryValue, int httpStatus, String responseJson, String error) {
        ContentValues values = new ContentValues();
        values.put("query_value", queryValue == null ? "" : queryValue);
        values.put("http_status", httpStatus);
        values.put("response_json", responseJson == null ? "[]" : responseJson);
        if (error != null && !error.trim().isEmpty()) values.put("error", error);
        return getWritableDatabase().insertOrThrow("results", null, values);
    }

    public long getCount() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM results", null)) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    /** Counts all records matching the optional search term. */
    public long getCount(String filter) {
        String term = normalizeFilter(filter);
        if (term.isEmpty()) return getCount();
        String pattern = "%" + term + "%";
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM results WHERE query_value LIKE ? " +
                        "OR response_json LIKE ? OR COALESCE(error, '') LIKE ?",
                new String[]{pattern, pattern, pattern})) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    public List<ResultRow> getRecent(int limit) {
        List<ResultRow> rows = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,query_value,http_status,response_json,error,created_at " +
                        "FROM results ORDER BY id DESC LIMIT ?",
                new String[]{Integer.toString(Math.max(1, Math.min(limit, 500)))})) {
            while (c.moveToNext()) rows.add(readRow(c));
        }
        return rows;
    }

    /** Returns a page of saved records, optionally searching identifier, response, and error text. */
    public List<ResultRow> getPage(String filter, int offset, int limit) {
        List<ResultRow> rows = new ArrayList<>();
        String term = normalizeFilter(filter);
        int safeOffset = Math.max(0, offset);
        int safeLimit = Math.max(1, Math.min(limit, 100));
        String sql = "SELECT id,query_value,http_status,response_json,error,created_at FROM results ";
        String[] args;
        if (term.isEmpty()) {
            sql += "ORDER BY id DESC LIMIT ? OFFSET ?";
            args = new String[]{Integer.toString(safeLimit), Integer.toString(safeOffset)};
        } else {
            String pattern = "%" + term + "%";
            sql += "WHERE query_value LIKE ? OR response_json LIKE ? OR COALESCE(error, '') LIKE ? " +
                    "ORDER BY id DESC LIMIT ? OFFSET ?";
            args = new String[]{pattern, pattern, pattern,
                    Integer.toString(safeLimit), Integer.toString(safeOffset)};
        }
        try (Cursor c = getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) rows.add(readRow(c));
        }
        return rows;
    }

    private String normalizeFilter(String filter) {
        return filter == null ? "" : filter.trim();
    }

    public Cursor queryForExport() {
        return getReadableDatabase().rawQuery(
                "SELECT query_value,http_status,error,created_at,response_json FROM results ORDER BY id ASC",
                null);
    }

    public int deleteAllResults() {
        return getWritableDatabase().delete("results", null, null);
    }

    private ResultRow readRow(Cursor c) {
        return new ResultRow(c.getLong(0), c.getString(1), c.getInt(2),
                c.getString(3), c.isNull(4) ? "" : c.getString(4), c.getString(5));
    }

    /** Normalizes nested response fields into a JSON object for storage. */
    public static String toJson(Object response) {
        if (response == null) return "null";
        if (response instanceof JSONObject) return response.toString();
        return String.valueOf(response);
    }
}
