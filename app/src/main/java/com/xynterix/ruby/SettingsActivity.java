package com.xynterix.ruby;

import android.os.Bundle;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class SettingsActivity extends AppCompatActivity {
    private TextInputEditText baseUrlInput;
    private TextInputEditText startNumberInput;
    private TextInputEditText endNumberInput;
    private TextInputEditText delayInput;
    private TextInputEditText batchSizeInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        baseUrlInput = findViewById(R.id.baseUrlInput);
        startNumberInput = findViewById(R.id.startNumberInput);
        endNumberInput = findViewById(R.id.endNumberInput);
        delayInput = findViewById(R.id.delayInput);
        batchSizeInput = findViewById(R.id.batchSizeInput);

        loadSettings();
        setupThemeSelector();

        MaterialButton saveButton = findViewById(R.id.saveSettingsButton);
        saveButton.setOnClickListener(v -> saveSettings());

        MaterialButton resetButton = findViewById(R.id.resetSettingsButton);
        resetButton.setOnClickListener(v -> {
            baseUrlInput.setText(RubySettings.DEFAULT_BASE_URL);
            startNumberInput.setText(RubySettings.DEFAULT_START_NUMBER);
            endNumberInput.setText(RubySettings.DEFAULT_END_NUMBER);
            delayInput.setText(RubySettings.DEFAULT_DELAY_SECONDS);
            batchSizeInput.setText(RubySettings.DEFAULT_BATCH_SIZE);
        });
    }


    private void setupThemeSelector() {
        RadioGroup group = findViewById(R.id.themeModeGroup);
        String mode = RubyTheme.getSavedMode(this);
        if (RubyTheme.MODE_LIGHT.equals(mode)) {
            group.check(R.id.themeLight);
        } else if (RubyTheme.MODE_DARK.equals(mode)) {
            group.check(R.id.themeDark);
        } else {
            group.check(R.id.themeSystem);
        }
        group.setOnCheckedChangeListener((radioGroup, checkedId) -> {
            String selected;
            if (checkedId == R.id.themeLight) {
                selected = RubyTheme.MODE_LIGHT;
            } else if (checkedId == R.id.themeDark) {
                selected = RubyTheme.MODE_DARK;
            } else {
                selected = RubyTheme.MODE_SYSTEM;
            }
            RubyTheme.setMode(this, selected);
        });
    }

    private void loadSettings() {
        baseUrlInput.setText(RubySettings.getBaseUrl(this));
        startNumberInput.setText(RubySettings.getStartNumber(this));
        endNumberInput.setText(RubySettings.getEndNumber(this));
        delayInput.setText(RubySettings.getDelaySeconds(this));
        batchSizeInput.setText(RubySettings.getBatchSize(this));
    }

    private void saveSettings() {
        boolean saved = RubySettings.save(this,
                valueOf(baseUrlInput),
                valueOf(startNumberInput),
                valueOf(endNumberInput),
                valueOf(delayInput),
                valueOf(batchSizeInput));

        if (saved) {
            Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Toast.makeText(this, R.string.settings_invalid, Toast.LENGTH_LONG).show();
        }
    }

    private static String valueOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
