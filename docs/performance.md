# Detection performance

## Reproduce the measurements

Use a physical phone for release decisions. The benchmark APK contains the recorded fixtures and runs independently of an installed YouTube version. Select the device with `ANDROID_SERIAL` when more than one is connected.

```sh
./gradlew :benchmark:assembleDebug
adb install -r benchmark/build/outputs/apk/debug/benchmark-debug.apk
adb shell cmd package compile -m speed -f io.github.uveshm003.unreel.benchmark
adb shell am instrument -w io.github.uveshm003.unreel.benchmark/androidx.benchmark.junit4.AndroidBenchmarkRunner
adb pull /storage/emulated/0/Android/media/io.github.uveshm003.unreel.benchmark/io.github.uveshm003.unreel.benchmark-benchmarkData.json
```

`DetectionBenchmark` decodes each recorded tree and loads the package rules before timing the production matcher. `SnapshotBenchmark` traverses a synthetic Android window containing nine rows of nine accessible child views. The snapshot measurement uses the same active window for repeated reads and includes Android's accessibility node caching. End-to-end event dispatch, cold-window reads, policy checks and intervention latency require separate measurements.

For an emulator smoke test, run `./gradlew :benchmark:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.dryRunMode.enable=true`. Dry runs exercise fixture discovery and the snapshot builder without measuring timing.

## Emulator measurements, 2026-12-04

Android 17 (API 37), Medium Phone AVD, arm64-v8a, speed-compiled benchmark APK. The run enabled the AndroidX emulator exception. These figures describe this AVD. Physical-phone measurements and battery profiling are pending.

Times are microseconds per operation. P95 is the nearest-rank 95th percentile of AndroidX timing samples, each averaged over repeated operations. Allocations are the median object count per operation.

| Input | Median µs | P95 µs | Allocations |
| --- | ---: | ---: | ---: |
| YouTube 21.18.164 home | 2.53 | 2.62 | 2 |
| YouTube 21.18.164 regular | 4.71 | 5.40 | 2 |
| YouTube 21.18.164 shared-watch | 4.41 | 5.15 | 2 |
| YouTube 21.18.164 shorts | 3.52 | 10.76 | 3 |
| YouTube 21.46.522 home | 4.26 | 7.45 | 2 |
| YouTube 21.46.522 regular | 6.88 | 7.79 | 2 |
| YouTube 21.46.522 shorts | 1.33 | 1.41 | 3 |
| Synthetic window snapshot | 32.55 | 51.16 | 1161 |

## Debug event timing

The accessibility service groups content-change callbacks into 200 ms windows and processes the latest observation in each window. A window change or scroll cancels pending content delivery and enters the worker queue immediately. Turning off the service discards pending callbacks. Policy updates and scheduled budget checks can request an immediate recheck.

While testing an opted-in device, use `adb logcat -s UnreelTiming:D`. Each line reports the median and nearest-rank p95 wall-clock processing time in microseconds for 100 completed worker observations. The interval starts after dequeue and includes any storage reads, snapshot traversal, policy evaluation and action dispatch performed by that observation. The timer records no screen content.
