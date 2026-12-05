# Unreel

Unreel helps you limit time spent in short-form feeds on Android. The debug preview supports YouTube Shorts.
You can keep using YouTube for search, uploads and regular videos.

> **Status:** early development. See the [roadmap](#roadmap) and the
> [milestones](https://github.com/uveshm003/unreel-android/milestones). Not on Google Play yet.

## Try the debug MVP

The debug APK includes an opt-in Shorts blocker for YouTube **21.18.164** (`1561170057`), **21.46.522** (`1561314006`) and **21.47.483** (`1561317016`). After onboarding, **Apps** checks the installed YouTube build against the bundled detection rule. Unsupported builds show their installed version and build number. On a supported install, tap **Set up Shorts protection**, read the disclosure, and choose **I agree**. Open Android accessibility settings and enable **Unreel Shorts protection**. If Android marks the switch as restricted, tap **Accessibility switch unavailable?** in Unreel for device-specific steps and a shortcut to its App info page. The Apps screen shows when the service connects. Return to Apps and tap **Turn off Shorts protection** to stop blocking.

Choose **Hard block** to leave Shorts immediately, **Pause** for a ten-second break with an optional five-minute pass, **Budget** for a daily viewing limit, or **Off**. In Schedule, choose the days and times when Hard block applies. A Monday 22:00–07:00 window continues into Tuesday morning. Home shows today’s time in Shorts, exits and remaining daily budget. Open Insights from Home to switch between today’s totals and a seven-day breakdown of viewing time and exits. In Settings you can export them with your preferences or reset the app.

To see recorded Shorts activity on your launcher, open **Insights** and tap **Add activity widget**. The widget shows the date, viewing time and exit count. It refreshes when Unreel records a change to the displayed totals, with a periodic launcher refresh as a fallback. Tap it to open Unreel.

To watch one shared clip, share its YouTube Shorts link to **Play with Unreel**, then tap **Open in YouTube**. With Allow one enabled, this opens the clip in the standard player. Opening a link directly in YouTube follows the usual feed rules. Instagram enforcement still needs verified Reels fixtures. The release build does not include the accessibility service.

Build with `./gradlew assembleDebug` or download `unreel-debug-apk` from the integration PR’s CI run. [Integration PR and builds](https://github.com/uveshm003/unreel-android/pull/86)

## Why

A time limit on all of YouTube also cuts off tutorials and search. Unreel uses Android accessibility
events to recognise the Shorts player so that a daily budget can apply specifically to that feed.

## Version 1 feature targets

- **Feed detection engine.** Detection rules are versioned JSON data, built from real UI dumps and tested
  against sanitised positive *and* negative fixtures (home feed, stories, DMs, explore, normal videos).
- **Per-app protection level:** Off, **Pause** (10-second breathing countdown, then "Go back" or
  "Allow 5 min"), **Budget** (N minutes a day, then hard block) or **Hard block** (bounce out of the feed).
- **"Allow one, block the scroll".** A reel someone sends you plays; swiping to the next one doesn't.
- **Schedules** that raise protection during time windows (e.g. hard block 22:00–07:00).
- **Commitment lock** for 1 / 4 / 12 / 24 h: protection can be raised but not lowered. Honest about its
  limits: Android always lets you turn off an accessibility service, and Unreel never pretends otherwise.
- **Insights:** time in short-form feeds, interventions, scrolls avoided, streaks and an *estimate* of
  time reclaimed.
- **Home-screen widget** and a **Quick Settings tile**.
- **Guided setup:** prominent disclosure and consent, restricted-settings help for sideloaded APKs,
  battery-optimisation and OEM autostart guidance.
- English and Hindi.

## Privacy

Unreel is **on-device only**.

- No `INTERNET` permission. CI fails the build if either the debug or release manifest requests it.
- The debug widget uses AndroidX WorkManager. Its merged manifest includes network-state, wake-lock, boot and foreground-service permissions.
- No analytics, crash reporting SDKs, accounts, ads or backend.
- Activity totals cover the last seven calendar days. Unreel clears older totals when it next reads or records activity. Android backup and device-transfer rules exclude app data.
- The debug service receives accessibility events from YouTube. With consent, it checks the window’s
  layout identifiers, structure and view properties in memory. The stored activity history contains
  daily viewing time and exit counts. Time spanning local midnight is divided between the two dates.
- “Report a detection problem” opens a GitHub form in your browser. The link includes the selected app.
  Compatibility checks keep the last unsupported YouTube build number on this device. If you include technical details, the preview shows that number when available, the installed software versions and your device model before you open or copy the link.

## Roadmap

| Milestone | Goal | Release |
|---|---|---|
| M0 Foundation | Design system, adaptive app shell, test infrastructure, architecture docs | — |
| M1 Detection engine | Rules-as-data engine, fixtures from real devices, accessibility service, hard block | `v0.1.0` |
| M2 Interventions & control | Protection levels, pause overlay, budgets, schedules, commitment lock, onboarding | `v0.2.0` |
| M3 Insights & surfaces | Session tracking, insights charts, home dashboard, widget, QS tile, export | `v0.3.0` |
| M4 Hardening & release | Performance audit, baseline profile, resilience, Play readiness | `v1.0.0` |
| M5 Stretch | Facebook Reels, Snapchat Spotlight | — |

## Build

Requirements: JDK 17+ (CI uses 25), Android SDK with platform `android-37.2`.

```sh
./gradlew assembleDebug            # build the debug APK
./gradlew installDebug             # install on a connected device
./gradlew spotlessApply ciCheck    # the exact gate CI runs: format, detekt, lint, tests, screenshots,
                                   # Kover coverage and the no-INTERNET privacy check
./gradlew recordRoborazziDebug     # re-record screenshot goldens after an intended UI change
```

For local memory-leak investigations, build with `./gradlew :app:assembleDebug -Punreel.leakCanary=true`. This adds LeakCanary and its heap-dump tools to that debug build.

## Architecture

Kotlin, Jetpack Compose (Material 3), Hilt, Coroutines/Flow, Room, DataStore, WorkManager, type-safe
Navigation Compose and kotlinx.serialization. UI → domain → data, with unidirectional data flow. The
detection engine (`:core:detection`) is pure Kotlin and fully unit-tested; the accessibility service
is a thin adapter around it. Details: [docs/architecture.md](docs/architecture.md) and the decision
records in [docs/adr/](docs/adr/).

<!-- module-graph:start -->
```mermaid
graph TD
    app[app]
    baselineprofile[baselineprofile]
    benchmark[benchmark]
    widget[widget]
    subgraph core
        core_common[common]
        core_data[data]
        core_database[database]
        core_datastore[datastore]
        core_designsystem[designsystem]
        core_detection[detection]
        core_model[model]
        core_testing[testing]
        core_ui[ui]
    end
    subgraph feature
        feature_apps[apps]
        feature_home[home]
        feature_insights[insights]
        feature_onboarding[onboarding]
        feature_schedule[schedule]
        feature_settings[settings]
    end
    subgraph service
        service_accessibility[accessibility]
    end
    app --> core_data
    app --> core_designsystem
    app --> core_ui
    app --> feature_apps
    app --> feature_home
    app --> feature_insights
    app --> feature_onboarding
    app --> feature_schedule
    app --> feature_settings
    app --> service_accessibility
    app --> widget
    benchmark --> core_detection
    core_data --> core_common
    core_data --> core_database
    core_data --> core_datastore
    core_data --> core_model
    core_database --> core_model
    core_datastore --> core_common
    core_datastore --> core_model
    core_detection --> core_model
    core_testing --> core_common
    core_testing --> core_designsystem
    core_testing --> core_model
    core_ui --> core_designsystem
    core_ui --> core_model
    feature_apps --> core_data
    feature_apps --> core_designsystem
    feature_apps --> core_ui
    feature_home --> core_data
    feature_home --> core_designsystem
    feature_home --> core_ui
    feature_insights --> core_data
    feature_insights --> core_designsystem
    feature_insights --> core_ui
    feature_onboarding --> core_data
    feature_onboarding --> core_designsystem
    feature_onboarding --> core_ui
    feature_schedule --> core_data
    feature_schedule --> core_designsystem
    feature_schedule --> core_ui
    feature_settings --> core_data
    feature_settings --> core_designsystem
    feature_settings --> core_ui
    service_accessibility --> core_common
    service_accessibility --> core_data
    service_accessibility --> core_detection
    widget --> core_data
    widget --> core_designsystem
```
<!-- module-graph:end -->

## Contributing

Every change goes through an issue, a pull request and a review. See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

[Apache-2.0](LICENSE)
