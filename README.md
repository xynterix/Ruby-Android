# Ruby — Android

Ruby is a separate Android application with its own application logic and release identity. Its initial UI foundation follows the color palette and Material styling conventions used by [Infinity-Android](https://github.com/xynterix/Infinity-Android), without copying Infinity's application features.

## Android configuration

- Display name: **Ruby**
- Application ID: `com.xynterix.ruby`
- Namespace: `com.xynterix.ruby`
- Minimum SDK: **34 (Android 14)**
- Compile / target SDK: 35
- Android Gradle Plugin: 8.12.2
- Java compatibility: 11
- Initial version: 1.0.0

The `.debug` application ID suffix keeps debug builds separate from the release package. Ruby uses its own version and signing configuration; no Infinity signing key or credentials are included.

## Current state

This is a minimal, buildable project shell. The launcher screen is only a placeholder; no product workflow or business logic has been assumed. Add features after requirements are defined.

## Build

Use Android Studio with JDK 17 and Android SDK Platform 35 installed. The GitHub Actions workflow installs Gradle 8.14.3 directly to validate the project.
