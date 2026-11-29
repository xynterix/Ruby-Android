package com.xynterix.ruby;

import android.database.Cursor;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

/** CSV export with a UTF-8 BOM for spreadsheet compatibility and RFC-style quoting. */
public final class CsvExporter {
    private CsvExporter() { }

    public static long write(ResultsDatabase database, OutputStream output) throws IOException {
        long rows = 0;
        try (Cursor cursor = database.queryForExport();
             BufferedWriter writer = new BufferedWriter(
                     new OutputStreamWriter(output, StandardCharsets.UTF_8))) {
            writer.write('\uFEFF');
            writeRow(writer, "query_value", "http_status", "error", "created_at", "response");
            while (cursor.moveToNext()) {
                writeRow(writer,
                        cursor.getString(0),
                        Integer.toString(cursor.getInt(1)),
                        cursor.isNull(2) ? "" : cursor.getString(2),
                        cursor.getString(3),
                        cursor.isNull(4) ? "" : cursor.getString(4));
                rows++;
            }
            writer.flush();
        }
        return rows;
    }

    private static void writeRow(BufferedWriter writer, String... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) writer.write(',');
            String value = values[i] == null ? "" : values[i];
            writer.write('"');
            writer.write(value.replace("\"", "\"\""));
            writer.write('"');
        }
        writer.write("\r\n");
    }
}
