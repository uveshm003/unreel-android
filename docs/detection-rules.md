# Detection rule format

Each file in `core/detection/src/main/rules/<package>.json` describes one Android package. The example below uses a fictional fixture package and identifiers. [Prepare a sanitised fixture](sanitising-fixtures.md).

```json
{
  "schemaVersion": 1,
  "package": "example.fixture",
  "rulesVersion": 1,
  "rules": [
    {
      "id": "fixture-viewer",
      "surface": "ShortsPlayer",
      "versionCode": { "min": 10, "max": 25 },
      "priority": 10,
      "match": {
        "type": "all",
        "matchers": [
          { "type": "viewId", "value": "example.fixture:id/sample_viewer" },
          { "type": "flags", "visible": true },
          { "type": "hasChild", "matcher": { "type": "className", "value": "fixture.Player" } }
        ]
      }
    }
  ]
}
```

The parser accepts schema version 1. `rulesVersion` is a positive integer for the whole file. Each rule needs a unique nonblank ID, an integer priority, a matcher and one of `ReelsTab`, `ReelsViewer` or `ShortsPlayer`. `None` is the engine result when nothing matches. A rule’s optional range uses inclusive, non-negative Android version codes. Either endpoint may be omitted. Higher priorities take precedence, with file order breaking a tie.

| Matcher type | Fields and meaning |
| --- | --- |
| `viewId` | `value` is a full resource ID or its entry name after `:id/`. |
| `className`, `contentDescription` | `value` is a nonblank exact string. Descriptions vary by language. |
| `flags` | Specify at least one boolean from `visible`, `scrollable` and `selected`. All supplied flags must agree. |
| `hasChild`, `hasDescendant` | `matcher` must hold on a direct child or a strict descendant, respectively. |
| `all`, `any` | `matchers` is a nonempty array. Evaluate every condition or at least one condition on the same node. |
| `not` | Negate the nested `matcher` on the same node. |

Use exact structural evidence from sanitised fixtures. A snapshot supplies bounds, children, identifiers, an optional description and boolean flags. Text from the screen is excluded. Reject malformed files before use.

The engine tests each eligible rule against the root and then its descendants in child order. A structural matcher starts from its current candidate node. A detection can visit up to 512 nodes across all candidate rules and explore 32 edges below the root. Nested searches and revisits count toward the same budget. If evaluation needs to go further, the result is `None`. An incomplete search cannot establish a negative condition or justify selecting a lower-priority rule.

A rule can declare `"stableAcrossVersions": true` for structural evidence verified across builds. When an installed version falls outside every range for a package, the engine considers only marked rules covering the newest version in the file. A structural miss on a known version ends the search for that version. Successful results report exact or fallback confidence. All bundled YouTube rules currently require an exact build, and the service requires exact confidence before intervening.

### Recognising a move to the next item

A `ReelsViewer` or `ShortsPlayer` rule can declare `"swipeSignal": { "source": { "type": "className", "value": "fixture.Pager" } }`. Match the actual scroll event source, using a pager identity verified by fixtures. Supply the event’s monotonic timestamp and its first visible item index when available. A pixel scroll distance, an inner comments list or a change in visible text cannot establish a new item. Use this signal only for pagers with a reliable indexed position.

Within one viewer the first known position establishes a baseline. A newer `ViewScrolled` event from a matching source emits one swipe if its index advances. The engine ignores duplicate positions, stale events and backwards motion. A new window, package, app version or viewer starts a new baseline. Missing timestamps clear the baseline. Tracking retains only the app, version, rule ID, timestamp and numeric position in memory.

### YouTube debug preview

The debug APK loads `assets/rules/com.google.android.youtube.json`. The repository reads the bundled files once on first use by a worker. Invalid, misnamed or unreadable files disable only their own package. Its first two exact-build rules cover 21.18.164 (`1561170057`) and 21.46.522 (`1561314006`). The first three fixtures were captured from the installed YouTube app on an API 37 emulator on 2026-11-26. They cover the Shorts tab, Home, and an ordinary video opened via a watch link. The fixture export retains structural fields only. All screen text and content descriptions were discarded before writing the fixtures.

On 2026-11-28, the Samsung SM-S731B running 21.46.522 exposed the visible pager and its visible player child in Shorts. Both landmarks were absent from Home and a regular watch link. On the emulator, a public Shorts link opened via its standard watch URL exposed the regular player instead of the pager. The shared-watch fixture covers that negative case.

On 2026-12-04 the API 37 emulator updated to YouTube 21.47.483 (`1561317016`). The Shorts tab exposed the visible pager and its visible direct player child. The captured Home, subscriptions, You (library), search results and regular watch screens lacked the pair. Opening a watch link while Shorts was still active initially returned the previous hierarchy. The regular-video fixture was taken after a cold launch and verified against the regular player's structure. The new rule applies only to this exact build.

The adapter restricts events to YouTube. After local opt-in it checks the package and version before reading a window, rejects incomplete snapshots, and checks the window identity, event generation and consent before invoking Back. The release variant excludes the service and rule asset. An end-to-end physical-device intervention test and Instagram fixtures remain outstanding. [Android accessibility service reference](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService) · [Play accessibility disclosure requirements](https://support.google.com/googleplay/android-developer/answer/10964491)

### Capturing a fixture

Open the exact screen on the device, then run the following from the checkout. For multiple connected devices, set `ANDROID_SERIAL` to the serial shown by `adb devices`.

```sh
scripts/capture-fixture.sh com.google.android.youtube shorts-tab --positive
scripts/capture-fixture.sh com.google.android.youtube normal-watch --negative
```

The optional flag identifies the expected result in the capture message. Use the label in the corresponding positive or negative rule test. The script reads the installed version code, checks that the captured root belongs to the requested package, and writes sanitised JSON under `core/detection/src/test/resources/fixtures/<package>/<versionCode>/<label>.json`. Choose a new label for each capture. Raw UI Automator XML is temporary on both the device and the host.
