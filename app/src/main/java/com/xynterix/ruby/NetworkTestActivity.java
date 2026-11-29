package com.xynterix.ruby;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NetworkTestActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TextView statusView;
    private MaterialButton testButton;
    private boolean destroyed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_network_test);
        statusView = findViewById(R.id.networkStatus);
        testButton = findViewById(R.id.testConnectionButton);

        MaterialToolbar toolbar = findViewById(R.id.networkToolbar);
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());
        testButton.setOnClickListener(v -> runConnectionTest());
    }

    private void runConnectionTest() {
        testButton.setEnabled(false);
        statusView.setText(R.string.network_testing);
        String configuredUrl = RubySettings.getBaseUrl(this);

        executor.execute(() -> {
            NetworkClient.CheckResult result = NetworkClient.checkBaseUrl(configuredUrl);
            String responsePreview = result.responseBody;
            if (responsePreview.length() > 4000) responsePreview = responsePreview.substring(0, 4000);
            final String shownResponse = responsePreview;
            ResultsDatabase db = new ResultsDatabase(getApplicationContext());
            try {
                db.insertResult("CONNECTION_TEST " + configuredUrl, result.statusCode,
                        result.responseBody, result.error);
            } catch (Exception ignored) {
                // Connectivity diagnostics remain useful even if local persistence fails.
            } finally {
                db.close();
            }

            String message;
            if (result.statusCode == 0) {
                message = getString(R.string.network_failed, result.error, result.elapsedMs);
            } else if (result.error.isEmpty()) {
                message = getString(R.string.network_http_result, result.statusCode, result.elapsedMs);
            } else {
                message = getString(R.string.network_http_error, result.statusCode,
                        result.error, result.elapsedMs);
            }
            String finalMessage = message;
            runOnUiThread(() -> {
                if (destroyed) return;
                statusView.setText(finalMessage + "\n\nURL: " + configuredUrl
                        + (shownResponse.isEmpty() ? "" : "\n\nResponse preview:\n" + shownResponse));
                testButton.setEnabled(true);
            });
        });
    }

    @Override protected void onDestroy() {
        destroyed = true;
        executor.shutdownNow();
        super.onDestroy();
    }
}
