# Ruby — Android

Ruby is an Android application with local SQLite storage, configurable connection settings, JSON response handling, and CSV export. Its Material styling follows the general palette conventions used by [Infinity-Android](https://github.com/xynterix/Infinity-Android), while keeping its own application identity and logic.

## Android configuration

- Application ID / namespace: `com.xynterix.ruby`
- Minimum SDK: 34 (Android 14)
- Compile / target SDK: 35
- Android Gradle Plugin: 8.12.2
- Java compatibility: 11
- Build environment: JDK 17 and Android SDK Platform 35

Debug builds use the `.debug` application ID suffix. Ruby uses its own version and signing configuration; no Infinity signing key or credentials are included.

## Features

- Local SQLite storage for manually requested JSON responses and connection diagnostics.
- Manually initiated, single-record request using the configured endpoint and `query` parameter.
- JSON syntax validation and HTTP error recording.
- Bounded response reads (32 KiB), 10-second connect/read timeouts, and no automatic redirect following.
- Saved Results screen with recent records, deletion confirmation, and CSV export through Android's Storage Access Framework.
- Local settings for the endpoint and processing preferences.
- Offline-only local job queue with durable SQLite state, per-item progress checkpoints, restart recovery to `PAUSED`, and start/resume, pause, and cancel controls. Jobs accept up to 5,000 user-supplied text items and do not submit them to the network.

## Configuration and privacy

Configure service-specific endpoint values locally in **Configuration Settings**. This repository does not document a production endpoint or include service-specific identifiers. Do not commit access tokens, passwords, private endpoints, or personal records.

The single-record request validates that the entered identifier is numeric and 5–20 digits. The local jobs screen is a separate offline demonstration of durable job state and checkpoints; it does not perform API calls. Configure and use remote services only where you have authorization and in accordance with their documented limits.

## Build and CI

Open the project in Android Studio, or run the repository's GitHub Actions workflows for the APK build, quality checks, and secret scan. Workflow status must be confirmed from the Actions page for the exact commit being evaluated.
