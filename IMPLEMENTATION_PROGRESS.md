# Implementation progress

| Phase | Evidence | Remaining |
|---|---|---|
| 0. Audit | Parent navigation commit `7eb1f6b`; RFID `ce7c22d`; map/version and protocols inspected | Production team backend contract unavailable |
| 1. Foundation | Kotlin/Compose and Navigation Compose app, Hilt DI, DataStore settings, light theme and status bar handling, Gradle wrapper/catalog, JDK 21 and SDK 35 checked | Full accessibility and device matrix |
| 2. Catalog | 36 local products, category/search/detail, six product-specific and six category photo-style demo cutouts, C++ route asset generation | Per-SKU verified production imagery |
| 3. Session/list | Demo pairing; Room planned list and basket | Room migration tests, process recreation instrumentation |
| 4–5. Navigation | Offline single/multi-stop, map, explicit Next, skip/reorder; gateway uses actual simulator and core; single-stop preview observed on phone | Full device journey, broader telemetry fault suite |
| 6. Basket | Checked integer totals, budget, local TEST PAYMENT receipt, demo payment repository and RFID event boundary | Discounts and real basket reconciliation |
| 7–8. Gateway | REST/WS simulator gateway; Android Retrofit/OkHttp/serialization adapter; six gateway tests | Full backend integration contract and hardware safety gate |
| 9–10. Verification | Android assemble/test/lint, 122 native tests, six gateway and two asset tests run; final APK installed and inspected on Redmi `2312DRAABG`; see `docs/TEST_REPORT.md` | Gateway connection, accessibility audit, broader device matrix |

No physical motor test, real RFID event transport, or QRIS payment has been performed.
