# Contributing Guide

Thank you for your interest in contributing to TRMNL App! This document provides guidelines and instructions to help you contribute effectively.

## Application Overview

This guide will help you get started with the TRMNL Android application development.

<details>

<summary>See technical details on the project</summary>

### Project Structure

The app uses a modern Android architecture with the following components:

- **UI**: Jetpack Compose with Circuit UDF architecture
- **Background & Foreground Refresh**: WorkManager (`>= 15m` / background) + `Sub15MinRefreshTicker` (`< 15m` active-screen foreground refreshes)
- **Networking**: Retrofit, OkHttp, Moshi, and EitherNet for API communication
- **DI**: Metro for compile-time dependency injection (`@ContributesTo`, `@ContributesBinding`)
- **Data Storage**: DataStore for device config, image metadata, refresh logs, and in-app review tracking
- **In-App Reviews**: Google Play In-App Review API (`play-review-ktx`) for active, configured users

#### Key Features/Screens

- Main TRMNL visualization in `TrmnlMirrorDisplayScreen` + `OverlayDisplaySettingsView`
- Settings & device configuration via `AppSettingsScreen` and `DeviceModelSelectorScreen`
- About & external links via `AppInfoScreen`
- Image refresh log/history & HTTP response inspector in `DisplayRefreshLogScreen`
- Hybrid refresh scheduling with `TrmnlWorkScheduler`, `Sub15MinRefreshTicker`, and `TrmnlImageRefreshWorker`
- Non-intrusive rating prompt via `InAppReviewManager` (`PlayInAppReviewManager`)

</details>

## Development Setup

1. Clone the repository
2. Open the project in [Android Studio](https://developer.android.com/studio)
3. Sync Gradle files
4. Connect an Android device or start an emulator and select it
5. Click the Run button (green triangle) in the toolbar

## Code Style and Formatting

We use [ktlint](https://ktlint.github.io/ktlint/latest/) for Kotlin code formatting. Before submitting any changes, run:

```bash
./gradlew formatKotlin
```

This will automatically format your Kotlin code according to project standards.

## Pull Request Process

1. Fork the repository and create your branch from `main`
2. Make your changes
3. Run `./gradlew formatKotlin` to ensure code style compliance
4. Run tests with `./gradlew test`
5. Submit a pull request to the `main` branch

## Testing

Before submitting your changes, please run:

```bash
./gradlew lintKotlin testDebugUnitTest
```

## Building

To build a debug APK:

```bash
./gradlew assembleDebug
```

### Build Types
The app uses standard Android build types (debug and release). There are no product flavors.

**Build Types:**
- **Debug**: Development builds with debug keystore and no code shrinking
- **Release**: Production builds with code shrinking, ProGuard, and production keystore

To build the release APK:
```bash
# Build the release variant
./gradlew assembleRelease
```

This command builds a single, signed APK. Local release builds still require a decoded production keystore file plus `KEYSTORE_PASSWORD` and `KEY_ALIAS`; CI provides those values through secrets.

### Release Process

For instructions on creating new releases and managing versions across the project, see the [Release Checklist](RELEASE_CHECKLIST.md).


### Snapshot Builds
Automatic snapshot release builds are available in the [release workflow](https://github.com/usetrmnl/trmnl-android/actions/workflows/android-release.yml) artifacts as both APK and AAB files.

<img width="823" alt="trmnl-artifacts-light" src="https://github.com/user-attachments/assets/da6a4171-7e6a-41c7-915e-de4cf5c18e65#gh-light-mode-only" />
<img width="819" alt="trmnl-artifacts-dark" src="https://github.com/user-attachments/assets/3740917c-a42f-402e-938a-408c0940391b#gh-dark-mode-only" />

## Issues

- For bug reports, include steps to reproduce, expected behavior, and actual behavior
- For feature requests, describe the feature and why it would be valuable

## Additional Resources

- [Project README](README.md)
- [Android Jetpack Compose](https://developer.android.com/jetpack)
- [Circuit UDF Architecture](https://slackhq.github.io/circuit/)
- [Android Work Manager](https://developer.android.com/topic/libraries/architecture/workmanager)

Thank you for contributing to TRMNL App!


## TRMNL App Image Loading Flow
Here is a generated sequence diagram illustrating the flow of image loading in the TRMNL application.

<img src="project-resources/diagrams/trmnl-android-sequence-diagram.png" alt="TRMNL Android Image Loading Sequence Diagram" />

<details>
<summary>Click to expand the mermaid diagram</summary>

```mermaid
sequenceDiagram
    participant Ticker as Sub15MinRefreshTicker
    participant WorkManager
    participant Worker as TrmnlImageRefreshWorker
    participant Repo as TrmnlDisplayRepository
    participant MainActivity
    participant Manager as TrmnlImageUpdateManager
    participant Screen as TrmnlMirrorDisplayScreen
    participant AsyncImage

    Note over Ticker,WorkManager: Hybrid refresh<br/>WorkManager (>= 15m) + Ticker (< 15m)

    opt Active screen & refresh interval < 15m
        Ticker->>WorkManager: Enqueue one-time refresh (KEEP, type=PERIODIC)
    end

    WorkManager->>Worker: Start work (periodic or one-time)
    Note over Worker: Serialized via refreshMutex<br/>(deduplicates < 15m refreshes)

    Worker->>Repo: Get display data (TRMNL / BYOD / BYOS)
    Repo-->>Worker: Return image URL & metadata

    alt Success
        Worker->>Worker: Log success & record InAppReviewPreferences refresh
        Worker-->>WorkManager: Return success with imageUrl in output data

        alt Periodic Work
            Note over Worker: Workaround for periodic work observer issue
            Worker->>Manager: updateImage(imageUrl, refreshInterval)
        end
    else Failure
        Worker->>Worker: Log failure
        Worker-->>WorkManager: Return failure with errorMessage & workType
    end

    WorkManager-->>MainActivity: Notify work completed via WorkInfo observer

    alt Success (One-time work)
        MainActivity->>Manager: updateImage(imageUrl)
    else Failure
        MainActivity->>Manager: reportRefreshFailure(error, preserveCachedImage=isPeriodic)
        Note over Manager: Keeps cached image on<br/>transient periodic failures
    end

    Note right of Manager: Notifies via imageUpdateFlow

    Manager-->>Screen: Emit new image metadata

    alt Success
        Screen->>AsyncImage: Load image from URL

        alt Image Loads Successfully
            AsyncImage-->>Screen: Image displayed
        else Image Load Failure (HTTP 403 - Expired URL)
            AsyncImage-->>Screen: onError callback triggered
            Screen->>Screen: eventSink(RefreshCurrentPlaylistItemRequested)
            Note over Screen: Trigger refresh for fresh URL
        else Image Load Failure (Other errors)
            AsyncImage-->>Screen: onError callback triggered
            Screen->>Screen: eventSink(ImageLoadingError)
            Note over Screen: Display error UI
        end
    else Failure (No cached image or manual refresh)
        Screen->>Screen: Display error message
    end
```

</details>


### 📖 Flow Explanation

1. **Hybrid Refresh Trigger (`WorkManager` + `Sub15MinRefreshTicker`)**:
   - **WorkManager** handles periodic background refreshes (`>= 15m` minimum + 60s buffer) and manual one-time refreshes (`REPLACE`).
   - **Sub15MinRefreshTicker** (scoped to `Lifecycle.State.RESUMED` in `TrmnlMirrorDisplayScreen`) handles exact `< 15m` active-screen refreshes and stale catch-up on resume by enqueuing one-time work with `KEEP` policy tagged as `RefreshWorkType.PERIODIC`.

2. **TrmnlImageRefreshWorker** executes the work:
   - Acquires `refreshMutex` to serialize config lookup, `< 15m` cache deduplication, network fetch, and cache updates.
   - Fetches display data from `TrmnlDisplayRepository` (with `RateLimitInterceptor` handling HTTP 429 retries transparently).
   - Records a success/failure entry in `TrmnlRefreshLogManager` and (on success) increments `InAppReviewPreferences` for in-app review eligibility.
   - **For periodic work only**: Directly calls `TrmnlImageUpdateManager.updateImage()` as a workaround for WorkInfo observer limitations on periodic work.

3. **MainActivity** observes the work completion:
   - Receives `WorkInfo` updates from WorkManager for both periodic and one-time unique work.
   - On success: calls `TrmnlImageUpdateManager.updateImage(newImageUrl)`.
   - On failure: calls `TrmnlImageUpdateManager.reportRefreshFailure(errorMessage, preserveCachedImage = isPeriodicRefresh)` so transient periodic failures keep the currently displayed cached image instead of flashing an error screen.

4. **TrmnlImageUpdateManager** notifies observers:
   - Updates its `StateFlow<ImageMetadata?>` (`imageUpdateFlow`) and emits updates to the display screen.

5. **TrmnlMirrorDisplayScreen** receives the update:
   - Collects from `imageUpdateFlow` and updates Compose state with the new image URL or error.

6. **AsyncImage** (Coil 3) loads the image:
   - On success: Displays the image.
   - On failure: Triggers `onError` callback:
     - **HTTP 403 (expired URL)**: Automatically triggers a refresh to fetch a fresh URL.
     - **Other errors**: Shows error UI with error message.

This data flow combines WorkManager for OS-optimized background scheduling, `Sub15MinRefreshTicker` for active-screen `< 15m` cadence, `StateFlow` for reactive updates, and Jetpack Compose + Circuit for UI rendering.
