package com.xynterix.ruby;

import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Offline-only batch job demo. It intentionally has no API/network client dependency. */
public final class LocalJobsActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private LocalJobStore store;
    private EditText titleInput;
    private EditText itemsInput;
    private TextView statusView;
    private LinearLayout jobListView;
    private long selectedJobId = -1L;
    private volatile boolean workerActive;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new LocalJobStore(this);
        store.recoverInterruptedJobs();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 20, 24, 20);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.colorGreyLight));

        TextView heading = new TextView(this);
        heading.setText("Local processing jobs");
        heading.setTextSize(24);
        heading.setTextColor(ContextCompat.getColor(this, R.color.colorPrimaryDark));
        root.addView(heading);

        TextView help = new TextView(this);
        help.setText("Offline-only demo: paste one local text item per line (up to 5,000). Items are checkpointed locally; no network requests are made.");
        help.setPadding(0, 8, 0, 12);
        root.addView(help);

        titleInput = new EditText(this);
        titleInput.setSingleLine(true);
        titleInput.setHint("Job title (optional)");
        root.addView(titleInput, matchWrap());

        itemsInput = new EditText(this);
        itemsInput.setHint("Local items, one per line");
        itemsInput.setGravity(android.view.Gravity.TOP);
        itemsInput.setMinLines(4);
        itemsInput.setMaxLines(8);
        itemsInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        root.addView(itemsInput, matchWrap());

        addButton(root, "Create local job", v -> createJob());
        addButton(root, "Start / Resume selected job", v -> startSelected());
        addButton(root, "Pause selected job", v -> transitionSelected(LocalJobStore.PAUSED));
        addButton(root, "Cancel selected job", v -> transitionSelected(LocalJobStore.CANCELLED));
        addButton(root, "Refresh jobs", v -> refresh());
        statusView = new TextView(this);
        statusView.setTextSize(14);
        statusView.setPadding(0, 12, 0, 0);
        root.addView(statusView, matchWrap());
        jobListView = new LinearLayout(this);
        jobListView.setOrientation(LinearLayout.VERTICAL);
        root.addView(jobListView, matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refresh();
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void addButton(LinearLayout root, String label, android.view.View.OnClickListener click) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(click);
        root.addView(button, matchWrap());
    }

    private void createJob() {
        String raw = itemsInput.getText().toString();
        String[] lines = raw.split("\\r?\\n");
        List<String> items = new ArrayList<>();
        for (String line : lines) if (!line.trim().isEmpty()) items.add(line.trim());
        try {
            if (items.size() > 5000) throw new IllegalArgumentException("Maximum is 5,000 items.");
            selectedJobId = store.createJob(titleInput.getText().toString(), items);
            Toast.makeText(this, "Local job created.", Toast.LENGTH_SHORT).show();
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
                // Deliberately local-only: this job manager demonstrates durable progress
                // and state controls without submitting any item to a remote service.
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
            Toast.makeText(this, "Select a job by tapping its entry below.", Toast.LENGTH_SHORT).show();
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
        statusView.setText(jobs.isEmpty() ? "No jobs yet." : "Recent jobs — tap a job to select it:");
        jobListView.removeAllViews();
        for (LocalJobStore.Job job : jobs) {
            TextView entry = new TextView(this);
            entry.setText("#" + job.id + "  " + job.title + "\n" + job.status + " — "
                    + job.processed + "/" + job.total + " items\nUpdated: " + job.updatedAt);
            entry.setTextSize(14);
            entry.setPadding(12, 12, 12, 12);
            entry.setBackgroundColor(ContextCompat.getColor(this,
                    job.id == selectedJobId ? R.color.colorBlueLight : R.color.colorSurface));
            LinearLayout.LayoutParams params = matchWrap();
            params.setMargins(0, 6, 0, 6);
            jobListView.addView(entry, params);
            entry.setOnClickListener(v -> {
                selectedJobId = job.id;
                refresh();
                Toast.makeText(this, "Selected job #" + selectedJobId, Toast.LENGTH_SHORT).show();
            });
        }
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        store.close();
        super.onDestroy();
    }
}