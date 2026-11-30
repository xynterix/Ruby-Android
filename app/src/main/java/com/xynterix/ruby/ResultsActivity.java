package com.xynterix.ruby;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;


import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ResultsActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ResultsDatabase database;
    private TextView countView;
    private LinearLayout resultsList;
    private MaterialButton exportButton;
    private MaterialButton copyAllButton;
    private ActivityResultLauncher<String> createCsv;
    private List<ResultsDatabase.ResultRow> displayedRows = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_results);
        database = new ResultsDatabase(getApplicationContext());
        countView = findViewById(R.id.resultsCount);
        resultsList = findViewById(R.id.resultsList);
        exportButton = findViewById(R.id.exportCsvButton);
        copyAllButton = findViewById(R.id.copyAllResultsButton);

        MaterialToolbar toolbar = findViewById(R.id.resultsToolbar);
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());

        createCsv = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"),
                this::exportToUri);
        exportButton.setOnClickListener(v -> createCsv.launch("ruby_results.csv"));
        copyAllButton.setOnClickListener(v -> copyAllResults());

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
            runOnUiThread(() -> {
                displayedRows = rows;
                countView.setText(getString(R.string.results_count, count));
                resultsList.removeAllViews();
                if (rows.isEmpty()) {
                    TextView empty = new TextView(this);
                    empty.setText(getString(R.string.no_results_yet));
                    empty.setTextSize(15);
                    empty.setTextColor(getColor(R.color.colorGreyDark));
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(24, 36, 24, 36);
                    resultsList.addView(empty, matchWrap());
                } else {
                    for (ResultsDatabase.ResultRow row : rows) resultsList.addView(createResultCard(row), matchWrap());
                }
                exportButton.setEnabled(count > 0);
                copyAllButton.setEnabled(!rows.isEmpty());
                findViewById(R.id.clearResultsButton).setEnabled(count > 0);
            });
        });
    }

    private View createResultCard(ResultsDatabase.ResultRow row) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(getColor(R.color.colorSurface));
        card.setRadius(dp(16));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(getColor(R.color.colorGrey));
        LinearLayout.LayoutParams cardParams = matchWrap();
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(15), dp(16), dp(14));
        card.addView(body);

        TextView title = new TextView(this);
        title.setText("Lookup: " + safe(row.queryValue));
        title.setTextColor(getColor(R.color.colorPrimaryDark));
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        body.addView(title, matchWrap());

        TextView meta = new TextView(this);
        meta.setText("HTTP status: " + row.httpStatus + "   •   " + safe(row.createdAt));
        meta.setTextColor(getColor(R.color.colorGreyDark));
        meta.setTextSize(12);
        meta.setPadding(0, dp(5), 0, dp(10));
        body.addView(meta, matchWrap());

        String formatted = formatResult(row);
        TextView content = new TextView(this);
        content.setText(formatted);
        content.setTextColor(getColor(R.color.colorBlack));
        content.setTextSize(14);
        content.setTextIsSelectable(true);
        content.setLineSpacing(dp(3), 1.0f);
        body.addView(content, matchWrap());

        MaterialButton copy = new MaterialButton(this);
        copy.setText("Copy result");
        copy.setIconResource(android.R.drawable.ic_menu_copy);
        copy.setOnClickListener(v -> copyText("Ruby result", formatted));
        LinearLayout.LayoutParams buttonParams = matchWrap();
        buttonParams.topMargin = dp(12);
        body.addView(copy, buttonParams);
        return card;
    }

    private String formatResult(ResultsDatabase.ResultRow row) {
        StringBuilder out = new StringBuilder();
        if (row.error != null && !row.error.trim().isEmpty()) {
            out.append("Request issue: ").append(row.error.trim()).append("\n\n");
        }
        out.append(HumanReadableFormatter.format(row.responseJson));
        return out.toString().trim();
    }

    private void copyAllResults() {
        StringBuilder all = new StringBuilder();
        for (ResultsDatabase.ResultRow row : displayedRows) {
            if (all.length() > 0) all.append("\n\n------------------------------\n\n");
            all.append("Lookup: ").append(safe(row.queryValue)).append("\n")
                    .append("HTTP status: ").append(row.httpStatus).append("\n")
                    .append("Time: ").append(safe(row.createdAt)).append("\n\n")
                    .append(formatResult(row));
        }
        copyText("Ruby results", all.toString());
    }

    private void copyText(String label, String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
            Toast.makeText(this, "Result copied to clipboard.", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Clipboard is unavailable.", Toast.LENGTH_SHORT).show();
        }
    }

    private String safe(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value.trim();
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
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
                message = getString(R.string.export_failed,
                        e.getMessage() == null ? "Unknown error" : e.getMessage());
            }
            String finalMessage = message;
            runOnUiThread(() -> {
                exportButton.setEnabled(true);
                Toast.makeText(this, finalMessage, Toast.LENGTH_LONG).show();
            });
        });
    }

    @Override protected void onDestroy() {
        io.execute(database::close);
        io.shutdown();
        super.onDestroy();
    }
}
