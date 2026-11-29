package com.xynterix.ruby;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Minimal launcher shell. Product screens and application logic will be added
 * only after the requirements are specified.
 */
public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
    }
}
