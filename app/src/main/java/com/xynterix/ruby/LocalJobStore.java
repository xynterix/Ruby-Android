package com.xynterix.ruby;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Durable, offline-only job state. This store never performs network requests.
 * Items are supplied by the user and are processed as local text records.
 */
public final class LocalJobStore extends SQLiteOpenHelper {
    private static final String DB_NAME = "ruby_jobs.db";
    private static final int DB_VERSION = 1;

    public static final String QUEUED = "QUEUED";
    public static final String RUNNING = "RUNNING";
    public static final String PAUSED = "PAUSED";
    public static final String CANCELLED = "CANCELLED";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";

    public static final class Job {
        public final long id;
        public final String title;
        public final String status;
        public final int total;
        public final int processed;
        public final String updatedAt;

        Job(long id, String title, String status, int total, int processed, String updatedAt) {
            this.id = id;
            this.title = title;
            this.status = status;
            this.total = total;
            this.processed = processed;
            this.updatedAt = updatedAt;
        }
    }

    public LocalJobStore(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE jobs (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "items_text TEXT NOT NULL," +
                "status TEXT NOT NULL," +
                "total INTEGER NOT NULL," +
                "processed INTEGER NOT NULL DEFAULT 0," +
                "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        db.execSQL("CREATE INDEX idx_jobs_status ON jobs(status)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // This database is independent of the results database; preserve existing jobs.
    }

    /** A process that died while RUNNING is safely resumed from its last checkpoint by user action. */
    public void recoverInterruptedJobs() {
        ContentValues values = new ContentValues();
        values.put("status", PAUSED);
        values.put("updated_at", "CURRENT_TIMESTAMP");
        getWritableDatabase().execSQL(
                "UPDATE jobs SET status='PAUSED', updated_at=CURRENT_TIMESTAMP WHERE status='RUNNING'");
    }

    public long createJob(String title, List<String> items) {
        if (items == null || items.isEmpty() || items.size() > 5000) {
            throw new IllegalArgumentException("Provide between 1 and 5,000 local items.");
        }
        StringBuilder serialized = new StringBuilder();
        for (String item : items) {
            String safe = item == null ? "" : item.trim();
            if (safe.length() > 256) throw new IllegalArgumentException("Each item must be 256 characters or fewer.");
            if (serialized.length() > 0) serialized.append('\n');
            serialized.append(safe);
        }
        ContentValues values = new ContentValues();
        values.put("title", title == null || title.trim().isEmpty() ? "Local processing job" : title.trim());
        values.put("items_text", serialized.toString());
        values.put("status", QUEUED);
        values.put("total", items.size());
        return getWritableDatabase().insertOrThrow("jobs", null, values);
    }

    public List<Job> getJobs() {
        List<Job> jobs = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,title,status,total,processed,updated_at FROM jobs ORDER BY id DESC LIMIT 50", null)) {
            while (c.moveToNext()) jobs.add(new Job(c.getLong(0), c.getString(1), c.getString(2),
                    c.getInt(3), c.getInt(4), c.getString(5)));
        }
        return jobs;
    }

    public Job getJob(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,title,status,total,processed,updated_at FROM jobs WHERE id=?",
                new String[]{Long.toString(id)})) {
            return c.moveToFirst() ? new Job(c.getLong(0), c.getString(1), c.getString(2),
                    c.getInt(3), c.getInt(4), c.getString(5)) : null;
        }
    }

    public List<String> getItems(long id) {
        List<String> items = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT items_text FROM jobs WHERE id=?", new String[]{Long.toString(id)})) {
            if (c.moveToFirst()) {
                String text = c.getString(0);
                String[] split = text.split("\\n", -1);
                for (String item : split) items.add(item);
            }
        }
        return items;
    }

    public boolean transition(long id, String expected, String next) {
        if (!isAllowed(expected, next)) return false;
        ContentValues values = new ContentValues();
        values.put("status", next);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int changed = db.update("jobs", values, "id=? AND status=?",
                    new String[]{Long.toString(id), expected});
            if (changed == 1) {
                db.execSQL("UPDATE jobs SET updated_at=CURRENT_TIMESTAMP WHERE id=?", new Object[]{id});
            }
            db.setTransactionSuccessful();
            return changed == 1;
        } finally {
            db.endTransaction();
        }
    }

    public boolean checkpoint(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Job job = getJob(id);
            if (job == null || !RUNNING.equals(job.status)) return false;
            int processed = Math.min(job.total, job.processed + 1);
            String status = processed >= job.total ? COMPLETED : RUNNING;
            ContentValues values = new ContentValues();
            values.put("processed", processed);
            values.put("status", status);
            values.put("updated_at", ""); // overwritten below using SQLite's clock
            db.update("jobs", values, "id=? AND status='RUNNING'", new String[]{Long.toString(id)});
            db.execSQL("UPDATE jobs SET updated_at=CURRENT_TIMESTAMP WHERE id=?", new Object[]{id});
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    private boolean isAllowed(String from, String to) {
        if (QUEUED.equals(from)) return RUNNING.equals(to) || CANCELLED.equals(to);
        if (PAUSED.equals(from)) return RUNNING.equals(to) || CANCELLED.equals(to);
        if (RUNNING.equals(from)) return PAUSED.equals(to) || CANCELLED.equals(to) || FAILED.equals(to);
        return false;
    }
}