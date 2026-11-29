package com.xynterix.ruby;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NetworkTestActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView statusView;
    private TextInputEditText numberInput;
    private MaterialButton testButton;
    private MaterialButton lookupButton;
    private boolean destroyed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_network_test);
        statusView = findViewById(R.id.networkStatus);
        numberInput = findViewById(R.id.lookupNumberInput);
        testButton = findViewById(R.id.testConnectionButton);
        lookupButton = findViewById(R.id.lookupOneButton);

        MaterialToolbar toolbar = findViewById(R.id.networkToolbar);
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());
        testButton.setOnClickListener(v -> runConnectionTest());
        lookupButton.setOnClickListener(v -> runSingleLookup());
    }

    private void runConnectionTest() {
        setBusy(true);
        statusView.setText(R.string.network_testing);
        String configuredUrl = RubySettings.getBaseUrl(this);
        executor.execute(() -> {
            NetworkClient.CheckResult result = NetworkClient.checkBaseUrl(configuredUrl);
            saveResult("CONNECTION_TEST " + configuredUrl, result);
            showResult(configuredUrl, result, R.string.network_http_result);
        });
    }

    private void runSingleLookup() {
        String number = numberInput.getText() == null ? "" : numberInput.getText().toString().trim();
        if (number.isEmpty()) {
            numberInput.setError(getString(R.string.lookup_number_required));
            return;
        }
        numberInput.setError(null);
        setBusy(true);
        statusView.setText(R.string.network_testing);
        String configuredUrl = RubySettings.getBaseUrl(this);
        executor.execute(() -> {
            NetworkClient.CheckResult result = SimLookupClient.lookupOne(configuredUrl, number);
            saveResult(number, result);
            showResult(number, result, R.string.network_http_result);
        });
    }

    private void saveResult(String query, NetworkClient.CheckResult result) {
        // Only persist successful HTTP responses that are not API-level errors.
        // Error responses remain visible to the user but never pollute saved results.
        if (result == null || !result.isHttpSuccess()) return;

        ResultsDatabase db = new ResultsDatabase(getApplicationContext());
        try {
            db.insertResult(query, result.statusCode, result.responseBody, "");
        } catch (Exception ignored) {
            // Keep showing the network result even if local persistence fails.
        } finally {
            db.close();
        }
    }

    private void showResult(String label, NetworkClient.CheckResult result, int successString) {
        String preview = result.responseBody;
        if (preview.length() > 4000) preview = preview.substring(0, 4000);
        final String shownResponse = preview;
        final String message;
        if (result.statusCode == 0) {
            message = getString(R.string.network_failed, result.error, result.elapsedMs);
        } else if (result.error.isEmpty()) {
            message = getString(successString, result.statusCode, result.elapsedMs);
        } else {
            message = getString(R.string.network_http_error, result.statusCode,
                    result.error, result.elapsedMs);
        }
        runOnUiThread(() -> {
            if (destroyed) return;
            statusView.setText(message + "\n\nQuery: " + label
                    + (shownResponse.isEmpty() ? "" : "\n\nJSON response preview:\n" + shownResponse));
            setBusy(false);
        });
    }

    private void setBusy(boolean busy) {
        testButton.setEnabled(!busy);
        lookupButton.setEnabled(!busy);
    }

    @Override protected void onDestroy() {
        destroyed = true;
        executor.shutdownNow();
        super.onDestroy();
    }
}
