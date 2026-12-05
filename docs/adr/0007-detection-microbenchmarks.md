# 7. Measure detection in the benchmark APK

- **Status** Implemented
- **Date** 2026-12-04

The existing `:benchmark` module builds a self-instrumenting APK. It packages the same rules, recorded fixtures and detection code used by the app. AndroidX Benchmark measures each fixture separately. The debug benchmark also depends on the service module so it can invoke the production snapshot builder on a window of synthetic views. Its manifest omits the service registration.

Keeping the runner and the synthetic activity in this APK lets the shipping app keep its normal build and permission configuration. The benchmark APK disables debugging for measurement. A physical-device measurement requires full AOT compilation. [Android microbenchmark setup](https://developer.android.com/topic/performance/benchmarking/microbenchmark-write)
