# Architecture

Unreel is a single-activity Compose app plus an AccessibilityService. Everything runs on the device; there
is no network access (see the privacy check in `build-logic`). This page is the map. Decisions and their
reasons live in [ADRs](adr/).

## Layers

```
UI (Compose screens + ViewModels, :feature:*)            one StateFlow<UiState> per ViewModel
   │  user actions are functions, one-off effects via Channel
   ▼
Domain (use cases only where they add value)
   ▼
Data (:core:data repositories)                           the single source of truth for each kind of data
   ▼
Sources (:core:database Room, :core:datastore DataStore, platform managers)
```

## Detection pipeline

The following sequence describes the planned service. Feature screens and the service share the same
repository contracts. A change to the Apps screen therefore reaches the next policy decision without
restarting the service.

```mermaid
sequenceDiagram
    participant UI as Settings screen
    participant Repo as Protection repository
    participant OS as Android
    participant S as Accessibility service
    participant D as Detection engine
    participant P as Intervention policy
    UI->>Repo: Request a protection change
    Repo->>Repo: Validate lock and write in one transaction
    Repo-->>S: Emit updated policy settings
    OS->>S: Accessibility event
    S->>S: Filter supported package and event type, coalesce updates
    S->>S: Take a bounded snapshot of the current window
    S->>D: Match immutable snapshot against package rules
    D-->>S: Surface and swipe classification
    S->>P: Evaluate classification against current settings and budget
    P-->>S: Requested intervention
    S->>S: Confirm window and decision are still current
    S->>OS: Perform action when an intervention is required
```

### Threading and lifetime

In the debug preview, the main-thread callback coalesces YouTube window events. One worker reads the
active window and runs detection. A change to consent, the focus window or the YouTube policy prompts
another check while the viewer is open. Before requesting Back on the main thread, the service checks
consent, the policy decision and whether the observed viewer is still current. Withdrawing consent
stops enforcement in the running process before waiting for pending writes. An earlier save cannot
reactivate protection if the withdrawal fails or is cancelled. If the
choice cannot be saved, Apps offers a retry and explains how to disable the service in Android settings.

The worker measures elapsed time between observations of the same window. A screen lock, disconnect or
clock change breaks that interval. Intervals across local midnight contribute to both dates. A single
DataStore edit saves pending viewing time and confirmed exits together. Reconnecting waits for the
previous worker to finish its checkpoint.

The debug widget reads the dated totals from DataStore. While a widget is pinned, the process observes
changes to displayed minutes and exits and coalesces launcher update requests to at most one per minute.
The widget and open activity screens refresh their totals when Android reports a local date, clock or
time-zone change. The date receiver is registered only while a consumer is observing.
Removing the last widget stops the observer. The launcher also requests periodic refreshes. Its picker
preview uses sample values.

## Modules

| Module | Responsibility |
|---|---|
| `:app` | Activity, navigation host, Hilt application, debug tooling (StrictMode, opt-in LeakCanary) |
| `:core:common` | Dispatchers, result types, `Clock`; pure Kotlin |
| `:core:model` | Plain data types shared across layers; pure Kotlin |
| `:core:detection` | Feed detection engine: `NodeSnapshot` + rules (JSON) → `DetectedSurface`; pure Kotlin, ≥ 80 % coverage |
| `:core:database` | Room database for per-app protection preferences. Schemas live in `core/database/schemas`. |
| `:core:datastore` | DataStore for appearance, setup, preview consent, focus times and seven days of activity totals |
| `:core:data` | Repositories over the sources above |
| `:core:designsystem` | Material 3 theme, typography, core components |
| `:core:ui` | Shared composables that know about the model |
| `:core:testing` | Test support: dispatcher rule, fakes, screenshot helpers |
| `:service:accessibility` | The AccessibilityService, snapshot builder, overlays and actions |
| `:feature:*` | Screens + ViewModels: onboarding, home, apps, schedule, insights, settings |
| `:widget` | Debug Glance widget for dated Shorts totals and the launcher pin action in Insights |
| `:baselineprofile`, `:benchmark` | Baseline Profile generator and macro/microbenchmarks (device only) |

Rules: features never depend on other features. `:core:detection`, `:core:common` and `:core:model` have no
Android dependencies. Build configuration lives in `build-logic/` convention plugins, never copied between
modules.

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

Regenerate the graph with `python3 scripts/module-graph.py` after changing module dependencies (`ciCheck`
fails if it is out of date).

## Quality gates

`./gradlew ciCheck` is exactly what CI runs: Spotless (ktlint + Compose rules), Detekt, Android Lint
(errors fail), unit and Robolectric tests, Roborazzi screenshot verification, Kover (≥ 80 % for pure
Kotlin modules, ≥ 60 % overall), the module-graph check and the no-`INTERNET` check on the merged debug
and release manifests.
