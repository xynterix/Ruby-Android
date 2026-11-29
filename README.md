# Ruby — Android

Ruby is an Android application with a local SQLite result store, configurable API endpoint, single-record JSON lookup, and CSV export. Its Material styling follows the general palette conventions used by [Infinity-Android](https://github.com/xynterix/Infinity-Android), while keeping its own application identity and logic.

## Android configuration

- Application ID / namespace: `com.xynterix.ruby`
- Minimum SDK: 34 (Android 14)
- Compile / target SDK: 35
- Android Gradle Plugin: 8.12.2
- Java compatibility: 11
- Build environment: JDK 17 and Android SDK Platform 35

Debug builds use the `.debug` application ID suffix. Ruby uses its own version and signing configuration; no Infinity signing key or credentials are included.

## Features

- Local SQLite storage for API responses and connection diagnostics.
- Manually initiated, single-record API lookup using the `query` GET parameter.
- Accepts JSON object or JSON array responses, validates JSON syntax, and records HTTP failures.
- Bounded response reads (32 KiB), 10-second connect/read timeouts, and no automatic redirect following.
- Saved Results screen with recent records, deletion confirmation, and CSV export through Android's Storage Access Framework.
- Local settings for endpoint and processing preferences.
- Offline-only local job queue with durable SQLite state, per-item progress checkpoints, restart recovery to `PAUSED`, and start/resume, pause, and cancel controls. Jobs accept up to 5,000 user-supplied text items and do not submit them to the network.

The single-record lookup validates that the entered identifier is numeric and 5–20 digits. The local jobs screen is a separate offline demonstration of durable job state and checkpoints; it does not perform API calls. This release intentionally does not automate number-range enumeration, parallel bulk queries, proxy rotation, or bypass of service access controls. Use the API only for records you are authorized to access and within the service's documented limits.

## API endpoint

Configure the complete endpoint URL in **Configuration Settings**, for example:

`https://simownershipcheck.com/search_data.php`

The lookup appends the URL-encoded `query` parameter to the configured endpoint and sends `Accept: application/json`. The app does not assume an authentication mechanism; if the service requires credentials, use its documented authorized access method rather than embedding secrets in source code.

## Build and CI

Open the project in Android Studio, or run the repository's GitHub Actions workflows for the APK build, quality checks, and secret scan. Workflow status must be confirmed from the Actions page for the exact commit being evaluated.
