package com.xynterix.ruby;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Searchable, paginated browser for records already saved on this device. */
public class SavedDataActivity extends AppCompatActivity {
    private static final int PAGE_SIZE = 30;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private ResultsDatabase database;
    private EditText searchInput;
    private TextView countView;
    private TextView emptyView;
    private LinearLayout recordsList;
    private MaterialButton loadMoreButton;
    private String activeFilter = "";
    private int loadedCount = 0;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_saved_data);
        database = new ResultsDatabase(getApplicationContext());

        MaterialToolbar toolbar = findViewById(R.id.savedDataToolbar);
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());

        searchInput = findViewById(R.id.savedDataSearch);
        countView = findViewById(R.id.savedDataCount);
        emptyView = findViewById(R.id.savedDataEmpty);
        recordsList = findViewById(R.id.savedDataList);
        loadMoreButton = findViewById(R.id.savedDataLoadMore);
        loadMoreButton.setOnClickListener(v -> loadPage(false));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                activeFilter = s == null ? "" : s.toString().trim();
                loadPage(true);
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        loadPage(true);
    }

    @Override protected void onResume() {
        super.onResume();
        if (database != null && searchInput != null) loadPage(true);
    }

    private void loadPage(boolean reset) {
        final String filter = activeFilter;
        final int offset = reset ? 0 : loadedCount;
        if (reset) {
            loadedCount = 0;
            recordsList.removeAllViews();
            emptyView.setVisibility(View.GONE);
        }
        loadMoreButton.setEnabled(false);
        countView.setText(getString(R.string.saved_data_loading));

        io.execute(() -> {
            long total = database.getCount(filter);
            List<ResultsDatabase.ResultRow> page = database.getPage(filter, offset, PAGE_SIZE);
            runOnUiThread(() -> {
                if (!filter.equals(activeFilter) || isFinishing() || isDestroyed()) return;
                if (reset) {
                    loadedCount = 0;
                    recordsList.removeAllViews();
                }
                for (ResultsDatabase.ResultRow row : page) {
                    recordsList.addView(createRecordCard(row), matchWrap());
                }
                loadedCount += page.size();
                countView.setText(getString(R.string.saved_data_count, total, loadedCount));
                boolean noMatches = loadedCount == 0;
                emptyView.setVisibility(noMatches ? View.VISIBLE : View.GONE);
                emptyView.setText(filter.isEmpty()
                        ? getString(R.string.saved_data_empty)
                        : getString(R.string.saved_data_no_matches, filter));
                loadMoreButton.setVisibility(loadedCount < total ? View.VISIBLE : View.GONE);
                loadMoreButton.setEnabled(loadedCount < total);
            });
        });
    }

    private View createRecordCard(ResultsDatabase.ResultRow row) {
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
        title.setText(getString(R.string.saved_data_record_title, safe(row.queryValue)));
        title.setTextColor(getColor(R.color.colorPrimaryDark));
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        body.addView(title, matchWrap());

        TextView meta = new TextView(this);
        meta.setText(getString(R.string.saved_data_record_meta, row.id, row.httpStatus, safe(row.createdAt)));
        meta.setTextColor(getColor(R.color.colorGreyDark));
        meta.setTextSize(12);
        meta.setPadding(0, dp(5), 0, dp(10));
        body.addView(meta, matchWrap());

        if (row.error != null && !row.error.trim().isEmpty()) {
            TextView issue = new TextView(this);
            issue.setText(getString(R.string.saved_data_request_issue, row.error.trim()));
            issue.setTextColor(getColor(R.color.colorPrimaryDark));
            issue.setTextSize(13);
            issue.setPadding(dp(10), dp(8), dp(10), dp(8));
            issue.setBackgroundResource(R.drawable.bg_saved_data_issue);
            body.addView(issue, matchWrap());
        }

        TextView content = new TextView(this);
        content.setText(HumanReadableFormatter.format(row.responseJson));
        content.setTextColor(getColor(R.color.colorBlack));
        content.setTextSize(14);
        content.setTextIsSelectable(true);
        content.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams contentParams = matchWrap();
        contentParams.topMargin = dp(10);
        body.addView(content, contentParams);

        MaterialButton copyButton = new MaterialButton(this);
        copyButton.setText(R.string.saved_data_copy_record);
        copyButton.setOnClickListener(v -> copyRecord(row));
        LinearLayout.LayoutParams buttonParams = matchWrap();
        buttonParams.topMargin = dp(12);
        body.addView(copyButton, buttonParams);
        return card;
    }

    private void copyRecord(ResultsDatabase.ResultRow row) {
        StringBuilder text = new StringBuilder();
        text.append("Saved record #").append(row.id).append("\n")
                .append("Identifier: ").append(safe(row.queryValue)).append("\n")
                .append("HTTP status: ").append(row.httpStatus).append("\n")
                .append("Saved at: ").append(safe(row.createdAt)).append("\n\n");
        if (row.error != null && !row.error.trim().isEmpty()) {
            text.append("Request issue: ").append(row.error.trim()).append("\n\n");
        }
        text.append(HumanReadableFormatter.format(row.responseJson));
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            Toast.makeText(this, R.string.clipboard_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Ruby saved record", text.toString()));
        Toast.makeText(this, R.string.saved_data_copied, Toast.LENGTH_SHORT).show();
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

    @Override protected void onDestroy() {
        io.execute(database::close);
        io.shutdown();
        super.onDestroy();
    }
}
