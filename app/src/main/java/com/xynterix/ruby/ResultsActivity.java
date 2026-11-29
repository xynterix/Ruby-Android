package com.xynterix.ruby;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ResultsActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ResultsDatabase database;
    private TextView countView;
    private TextView previewView;
    private MaterialButton exportButton;
    private ActivityResultLauncher<String> createCsv;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_results);
        database = new ResultsDatabase(getApplicationContext());
        countView = findViewById(R.id.resultsCount);
        previewView = findViewById(R.id.resultsPreview);
        exportButton = findViewById(R.id.exportCsvButton);
        MaterialToolbar toolbar = findViewById(R.id.resultsToolbar);
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());

        createCsv = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"),
                this::exportToUri);
        exportButton.setOnClickListener(v -> createCsv.launch("ruby_results.csv"));
        MaterialButton clearButton = findViewById(R.id.clearResultsButton);
        clearButton.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.clear_results_title)
                .setMessage(R.string.clear_results_message)
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.clear_results_confirm, (dialog, which) -> clearResults())
                .show());
        refresh();
    }

    private void refresh() {
        countView.setText(getString(R.string.results_loading));
        io.execute(() -> {
            long count = database.getCount();
            List<ResultsDatabase.ResultRow> rows = database.getRecent(30);
            StringBuilder preview = new StringBuilder();
            if (rows.isEmpty()) {
                preview.append(getString(R.string.no_results_yet));
            } else {
                for (ResultsDatabase.ResultRow row : rows) {
                    preview.append(row.queryValue)
                            .append("  ·  HTTP ").append(row.httpStatus);
                    if (!row.error.isEmpty()) preview.append("  ·  ").append(row.error);
                    preview.append('\n').append(row.createdAt);
                    if (row.responseJson != null && !row.responseJson.trim().isEmpty()
                            && !"[]".equals(row.responseJson)) {
                        preview.append("\n").append(row.responseJson);
                    }
                    preview.append("\n\n");
                }
            }
            runOnUiThread(() -> {
                countView.setText(getString(R.string.results_count, count));
                previewView.setText(preview.toString());
                exportButton.setEnabled(count > 0);
                findViewById(R.id.clearResultsButton).setEnabled(count > 0);
            });
        });
    }

    private void clearResults() {
        io.execute(() -> {
            int deleted = database.deleteAllResults();
            runOnUiThread(() -> {
                Toast.makeText(this, getString(R.string.clear_results_done, deleted),
                        Toast.LENGTH_LONG).show();
                refresh();
            });
        });
    }

    private void exportToUri(Uri uri) {
        if (uri == null) return;
        exportButton.setEnabled(false);
        io.execute(() -> {
            String message;
            try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                if (output == null) throw new java.io.IOException("Could not open destination");
                long count = CsvExporter.write(database, output);
                message = getString(R.string.export_success, count);
            } catch (Exception e) {
                message = getString(R.string.export_failed, e.getMessage() == null ? "Unknown error" : e.getMessage());
            }
            String finalMessage = message;
            runOnUiThread(() -> {
                exportButton.setEnabled(true);
                Toast.makeText(this, finalMessage, Toast.LENGTH_LONG).show();
            });
        });
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        io.execute(database::close);
        io.shutdown();
    }
}
