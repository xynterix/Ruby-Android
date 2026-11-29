package com.xynterix.ruby;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/** Ruby launcher. Configuration and local result storage have dedicated screens. */
public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialButton settingsButton = findViewById(R.id.openSettingsButton);
        settingsButton.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));

        MaterialButton networkButton = findViewById(R.id.openNetworkButton);\n        networkButton.setOnClickListener(v ->\n                startActivity(new Intent(this, NetworkTestActivity.class)));\n\n        MaterialButton resultsButton = findViewById(R.id.openResultsButton);
        resultsButton.setOnClickListener(v ->
                startActivity(new Intent(this, ResultsActivity.class)));
    }
}
