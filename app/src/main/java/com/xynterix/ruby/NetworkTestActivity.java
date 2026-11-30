package com.xynterix.ruby;

import android.os.Bundle;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;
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
    private MaterialButton copyResultButton;
    private String lastResultText = "";
    private boolean destroyed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_network_test);
        statusView = findViewById(R.id.networkStatus);
        numberInput = findViewById(R.id.lookupNumberInput);
        testButton = findViewById(R.id.testConnectionButton);
        lookupButton = findViewById(R.id.lookupOneButton);
        copyResultButton = findViewById(R.id.copyNetworkResultButton);
        copyResultButton.setEnabled(false);
        copyResultButton.setOnClickListener(v -> copyLastResult());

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
        final String message;
        if (result.statusCode == 0) {
            message = getString(R.string.network_failed, result.error, result.elapsedMs);
        } else if (result.error.isEmpty()) {
            message = getString(successString, result.statusCode, result.elapsedMs);
        } else {
            message = getString(R.string.network_http_error, result.statusCode,
                    result.error, result.elapsedMs);
        }

        StringBuilder formatted = new StringBuilder();
        formatted.append(message).append("\n\nIdentifier: ").append(label);
        if (!result.responseBody.trim().isEmpty()) {
            formatted.append("\n\nResponse details\n")
                    .append(HumanReadableFormatter.format(result.responseBody));
        } else if (!result.error.isEmpty()) {
            formatted.append("\n\nDetails: ").append(result.error);
        } else {
            formatted.append("\n\nNo response details were returned.");
        }
        lastResultText = formatted.toString();

        runOnUiThread(() -> {
            if (destroyed) return;
            statusView.setText(lastResultText);
            copyResultButton.setEnabled(true);
            setBusy(false);
        });
    }

    private void copyLastResult() {
        if (lastResultText.isEmpty()) return;
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            Toast.makeText(this, "Clipboard is unavailable.", Toast.LENGTH_SHORT).show();
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Ruby API result", lastResultText));
        Toast.makeText(this, "Formatted result copied.", Toast.LENGTH_SHORT).show();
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
