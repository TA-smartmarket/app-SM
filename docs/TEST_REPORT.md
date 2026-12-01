# Test report — 20 November 2026

Environment: Windows PowerShell, Android SDK Platform 35, JDK 21, AGP 8.7.3, Kotlin 2.0.21, Gradle 8.9, Hilt 2.52, DataStore 1.1.2, Retrofit 2.11.0, Python 3.11/PlatformIO, MSYS2 GCC. Commands ran from the indicated repository roots.

| Command | Actual result |
|---|---|
| `python scripts/validate_config.py` (parent root) | Passed: map v1 9 × 6 m; graph 12 nodes/14 edges; navigation and simulator configuration valid. |
| `python smartmarket-android/scripts/generate_assets.py` (parent root) | Generated 36 products and 144 canonical C++ route fixtures. |
| `pio test -e native` (parent root) | 122/122 C++ test cases passed across seven suites. |
| `python -m unittest discover -s smartmarket-android/development-gateway -p test_gateway.py` (parent root) | 6/6 passed: ownership, preview, idempotent start, E-stop latch, explicit Next, reorder/skip and HTTP/WebSocket contract. One test advances the actual simulator/C++ core to arrival. |
| `python -m unittest discover -s smartmarket-android/scripts -p test_assets.py` (parent root) | 2/2 passed: catalog identities/mapping and graph edge validity. |
| `python -m uvicorn app:app --app-dir smartmarket-android/development-gateway --host 127.0.0.1 --port 8765` plus HTTP GET | Server started; `/health` returned `hardware_enabled:false`; `/api/v1/products` returned 36 products; server was then stopped. |
| `.\gradlew.bat assembleDebug testDebugUnitTest lintDebug` (`smartmarket-android/`) | Passed on the final UI and asset revision. 9/9 JVM tests passed. Lint completed with 0 errors and 55 warnings, mostly dependency/version checks. |

The final debug APK is `smartmarket-android/app/build/outputs/apk/debug/app-debug.apk` (about 23.4 MB). It was installed on a connected Redmi `2312DRAABG` (1080 × 2400, density 440, system dark mode) and cold-launched successfully in 1,759 ms. The final light UI, status-bar spacing, product/category art, bottom navigation, store map, route controls, shopping-list total, and E-stop control rendered without clipping. Earlier in the same UI revision, demo pairing, product detail, adding one planned item, single-stop route preview, adding that item to the basket, totals, and the TEST PAYMENT dialog were also observed. No Android runtime crash was recorded during these checks.

Compose instrumentation, TalkBack, payment completion on device, process recreation, sustained performance measurements, and phone-to-gateway connectivity were **not run**. Gateway and native simulator integration have been exercised in automated tests.

No physical trolley hardware, real RFID transport, real payment provider, production backend, autonomous watchdog, or public-floor safety validation was tested. No hardware or production readiness label applies. The final offline-demo APK has partial device UI validation; integrated phone-to-gateway mode still needs device end-to-end validation.
