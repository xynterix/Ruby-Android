package com.xynterix.ruby;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/** Ruby launcher. Configuration and local data screens have dedicated entry points. */
public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialButton settingsButton = findViewById(R.id.openSettingsButton);
        settingsButton.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));

        MaterialButton networkButton = findViewById(R.id.openNetworkButton);
        networkButton.setOnClickListener(v ->
                startActivity(new Intent(this, NetworkTestActivity.class)));

        MaterialButton resultsButton = findViewById(R.id.openResultsButton);
        resultsButton.setOnClickListener(v ->
                startActivity(new Intent(this, ResultsActivity.class)));

        MaterialButton savedDataButton = findViewById(R.id.openSavedDataButton);
        savedDataButton.setOnClickListener(v ->
                startActivity(new Intent(this, SavedDataActivity.class)));

        MaterialButton jobsButton = findViewById(R.id.openJobsButton);
        jobsButton.setOnClickListener(v ->
                startActivity(new Intent(this, LocalJobsActivity.class)));
    }
}
