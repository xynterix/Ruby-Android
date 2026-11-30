package com.xynterix.ruby;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Offline-only batch job demo. It intentionally has no API/network client dependency. */
public final class LocalJobsActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private LocalJobStore store;
    private TextInputEditText titleInput;
    private TextInputEditText itemsInput;
    private TextView statusView;
    private LinearLayout jobListView;
    private long selectedJobId = -1L;
    private volatile boolean workerActive;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new LocalJobStore(this);
        store.recoverInterruptedJobs();

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(color(R.color.colorGreyLight));

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("Local Processing Jobs");
        toolbar.setTitleTextColor(color(R.color.colorWhite));
        toolbar.setBackgroundColor(color(R.color.colorPrimary));
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());
        page.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        MaterialCardView intro = card();
        LinearLayout introBody = column();
        introBody.setPadding(dp(18), dp(18), dp(18), dp(18));
        TextView title = text("Organize local jobs", 21, R.color.colorPrimaryDark, true);
        introBody.addView(title, matchWrap());
        TextView help = text("Create a job from your own text list and track durable progress. This screen is an offline demo: it does not send network requests.", 14, R.color.colorGreyDark, false);
        help.setPadding(0, dp(7), 0, dp(12));
        introBody.addView(help, matchWrap());
        TextView limit = text("LOCAL ONLY  •  UP TO 5,000 ITEMS", 12, R.color.colorPrimary, true);
        introBody.addView(limit, matchWrap());
        intro.addView(introBody);
        content.addView(intro, withBottom(14));

        MaterialCardView createCard = card();
        LinearLayout form = column();
        form.setPadding(dp(18), dp(18), dp(18), dp(18));
        form.addView(text("Create a job", 18, R.color.colorPrimaryDark, true), matchWrap());

        TextInputLayout titleLayout = new TextInputLayout(this);
        titleLayout.setHint("Job title (optional)");
        titleInput = new TextInputEditText(titleLayout.getContext());
        titleInput.setSingleLine(true);
        titleLayout.addView(titleInput, matchWrap());
        LinearLayout.LayoutParams fieldParams = matchWrap();
        fieldParams.topMargin = dp(12);
        form.addView(titleLayout, fieldParams);

        TextInputLayout itemsLayout = new TextInputLayout(this);
        itemsLayout.setHint("Items — one per line");
        itemsInput = new TextInputEditText(itemsLayout.getContext());
        itemsInput.setGravity(Gravity.TOP | Gravity.START);
        itemsInput.setMinLines(4);
        itemsInput.setMaxLines(8);
        itemsInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        itemsLayout.addView(itemsInput, matchWrap());
        LinearLayout.LayoutParams itemsParams = matchWrap();
        itemsParams.topMargin = dp(10);
        form.addView(itemsLayout, itemsParams);

        MaterialButton create = button("Create local job", false);
        create.setOnClickListener(v -> createJob());
        LinearLayout.LayoutParams createParams = matchWrap();
        createParams.topMargin = dp(12);
        form.addView(create, createParams);
        createCard.addView(form);
        content.addView(createCard, withBottom(14));

        MaterialCardView actionsCard = card();
        LinearLayout actions = column();
        actions.setPadding(dp(18), dp(16), dp(18), dp(16));
        actions.addView(text("Job controls", 18, R.color.colorPrimaryDark, true), matchWrap());
        addAction(actions, "Start / resume selected", true, v -> startSelected());
        addAction(actions, "Pause selected", false, v -> transitionSelected(LocalJobStore.PAUSED));
        addAction(actions, "Cancel selected", false, v -> transitionSelected(LocalJobStore.CANCELLED));
        addAction(actions, "Refresh jobs", false, v -> refresh());
        actionsCard.addView(actions);
        content.addView(actionsCard, withBottom(14));

        MaterialCardView listCard = card();
        LinearLayout listBody = column();
        listBody.setPadding(dp(18), dp(16), dp(18), dp(12));
        listBody.addView(text("Saved jobs", 18, R.color.colorPrimaryDark, true), matchWrap());
        statusView = text("Loading jobs…", 13, R.color.colorGreyDark, false);
        statusView.setPadding(0, dp(5), 0, dp(12));
        listBody.addView(statusView, matchWrap());
        jobListView = column();
        listBody.addView(jobListView, matchWrap());
        listCard.addView(listBody);
        content.addView(listCard);

        setContentView(page);
        refresh();
    }

    private void createJob() {
        String raw = itemsInput.getText() == null ? "" : itemsInput.getText().toString();
        String[] lines = raw.split("\\r?\\n");
        List<String> items = new ArrayList<>();
        for (String line : lines) if (!line.trim().isEmpty()) items.add(line.trim());
        try {
            if (items.size() > 5000) throw new IllegalArgumentException("Maximum is 5,000 items.");
            selectedJobId = store.createJob(valueOf(titleInput), items);
            Toast.makeText(this, "Local job created.", Toast.LENGTH_SHORT).show();
            itemsInput.setText("");
            refresh();
        } catch (RuntimeException ex) {
            Toast.makeText(this, ex.getMessage() == null ? "Could not create job." : ex.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void startSelected() {
        if (selectedJobId < 0) {
            List<LocalJobStore.Job> jobs = store.getJobs();
            if (!jobs.isEmpty()) selectedJobId = jobs.get(0).id;
        }
        if (selectedJobId < 0) {
            Toast.makeText(this, "Create or select a job first.", Toast.LENGTH_SHORT).show();
            return;
        }
        LocalJobStore.Job job = store.getJob(selectedJobId);
        if (job == null) return;
        if (LocalJobStore.QUEUED.equals(job.status)) {
            store.transition(job.id, LocalJobStore.QUEUED, LocalJobStore.RUNNING);
        } else if (LocalJobStore.PAUSED.equals(job.status)) {
            store.transition(job.id, LocalJobStore.PAUSED, LocalJobStore.RUNNING);
        } else if (!LocalJobStore.RUNNING.equals(job.status)) {
            Toast.makeText(this, "Only queued or paused jobs can be resumed.", Toast.LENGTH_SHORT).show();
            refresh();
            return;
        }
        if (!workerActive) {
            workerActive = true;
            final long jobIdToRun = selectedJobId;
            executor.execute(() -> processJob(jobIdToRun));
        }
        refresh();
    }

    private void processJob(long id) {
        try {
            List<String> items = store.getItems(id);
            while (!Thread.currentThread().isInterrupted()) {
                LocalJobStore.Job job = store.getJob(id);
                if (job == null || !LocalJobStore.RUNNING.equals(job.status)) break;
                if (job.processed >= job.total) break;
                // Deliberately local-only: no item is sent to a remote service.
                String item = items.get(job.processed);
                if (item.length() > 256) {
                    store.transition(id, LocalJobStore.RUNNING, LocalJobStore.FAILED);
                    break;
                }
                if (!store.checkpoint(id)) break;
                runOnUiThread(this::refresh);
            }
        } finally {
            workerActive = false;
            runOnUiThread(this::refresh);
        }
    }

    private void transitionSelected(String next) {
        if (selectedJobId < 0) {
            Toast.makeText(this, "Select a job card first.", Toast.LENGTH_SHORT).show();
            return;
        }
        LocalJobStore.Job job = store.getJob(selectedJobId);
        if (job == null) return;
        if (!store.transition(job.id, job.status, next)) {
            Toast.makeText(this, "That state transition is not allowed.", Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    private void refresh() {
        List<LocalJobStore.Job> jobs = store.getJobs();
        if (statusView == null || jobListView == null) return;
        statusView.setText(jobs.isEmpty() ? "No jobs yet. Create one above to get started."
                : jobs.size() + " saved job(s) · tap a card to select it");
        jobListView.removeAllViews();
        for (LocalJobStore.Job job : jobs) {
            MaterialCardView itemCard = card();
            itemCard.setClickable(true);
            itemCard.setFocusable(true);
            itemCard.setStrokeWidth(dp(job.id == selectedJobId ? 2 : 1));
            itemCard.setStrokeColor(color(job.id == selectedJobId
                    ? R.color.colorPrimary : R.color.colorGrey));
            LinearLayout body = column();
            body.setPadding(dp(14), dp(13), dp(14), dp(13));

            LinearLayout heading = new LinearLayout(this);
            heading.setOrientation(LinearLayout.HORIZONTAL);
            heading.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = text(job.title == null || job.title.trim().isEmpty()
                    ? "Job #" + job.id : job.title, 16, R.color.colorPrimaryDark, true);
            heading.addView(name, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView state = text(job.status.toUpperCase(java.util.Locale.ROOT), 11,
                    LocalJobStore.FAILED.equals(job.status) ? R.color.colorRedDark : R.color.colorPrimary, true);
            heading.addView(state, wrapWrap());
            body.addView(heading, matchWrap());

            TextView progress = text(job.processed + " of " + job.total + " items processed",
                    13, R.color.colorGreyDark, false);
            progress.setPadding(0, dp(8), 0, dp(3));
            body.addView(progress, matchWrap());
            TextView updated = text("Last updated: " + (job.updatedAt == null ? "—" : job.updatedAt),
                    12, R.color.colorGreyDark, false);
            body.addView(updated, matchWrap());
            itemCard.addView(body);
            itemCard.setOnClickListener(v -> {
                selectedJobId = job.id;
                refresh();
                Toast.makeText(this, "Selected job #" + selectedJobId, Toast.LENGTH_SHORT).show();
            });
            jobListView.addView(itemCard, withBottom(9));
        }
    }

    private void addAction(LinearLayout parent, String label, boolean primary,
                           View.OnClickListener listener) {
        MaterialButton b = button(label, primary);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(7);
        parent.addView(b, params);
    }

    private MaterialButton button(String label, boolean primary) {
        MaterialButton b = new MaterialButton(this);
        b.setText(label);
        b.setCornerRadius(dp(12));
        b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        if (!primary) b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.color.colorSurface)));
        return b;
    }

    private MaterialCardView card() {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(color(R.color.colorSurface));
        card.setRadius(dp(16));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(color(R.color.colorGrey));
        return card;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color(color));
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private int color(int id) { return ContextCompat.getColor(this, id); }
    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    private LinearLayout.LayoutParams withBottom(int margin) {
        LinearLayout.LayoutParams p = matchWrap();
        p.bottomMargin = dp(margin);
        return p;
    }
    private String valueOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        store.close();
        super.onDestroy();
    }
}