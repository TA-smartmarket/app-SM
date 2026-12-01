# Android performance and connection audit

Scope: MarketViewModel, Compose screens, SeedData/Room/DataStore, GatewayClient,
application image loading, dependencies and the simulator gateway contract.
No map, graph, firmware, motor control or database schema was changed.

## Findings and fixes

- Startup: eager SeedData injection read and parsed assets on Main. Lazy injection
  now loads on Dispatchers.IO with StateFlow readiness, failure and retry.
  ViewModel no longer extends AndroidViewModel or receives Application.
- Images: catalog, detail and basket now use Coil AsyncImage. A shared loader has
  a 20% memory cache ceiling; layout constraints supply decode sizing. Packaged
  images already work offline, without redundant disk copies.
- State: lifecycle-aware collection, remembered planned lookups and derived
  toolbar visibility reduce work caused by unrelated updates. Receipt rows use
  LazyColumn with unique IDs. Room tables remain separate.
- Rendering: rack coordinates and route lookups are remembered; Canvas paths are
  reused. Demo progress no longer allocates prefix lists every tick.
- Connection: origin validation, connecting state, duplicate-pair guard and map
  revision check precede success. Home opens setup; Connect saves the current URL.
- Transport: shared OkHttp, IO-bound HTTP JSON conversion, one WebSocket JSON parse,
  stale socket filtering and Main delivery through viewModelScope. HTTP coroutine
  cancellation propagates. Intentional socket closure does not trigger recovery.
- Offline route fixtures are parsed once; products use an ID index. C++ remains
  the canonical route implementation. No Kotlin routing/control was introduced.
- Gateway test dependencies now include httpx2, required by installed Starlette.

## Validation and remaining limits

JDK 21 / SDK 35: `gradlew.bat assembleDebug testDebugUnitTest lintDebug`.
Gateway tests run from the parent root:
`.venv/Scripts/python.exe -m unittest discover -s smartmarket-android/development-gateway -p test_gateway.py -v`.

Android tests cover URL validation, checked money, payments and stop ordering.
Gateway tests cover ownership, preview, explicit Start/Next, reorder/skip, latched
E-stop, HTTP and WebSocket. They do not test Android reconnection end to end.

No device was attached for UI, frame-time or heap profiling. 60/120 FPS is not
verified. Profile cold startup, scrolling, telemetry, lifecycle transitions and
repeated connection on the target device before making performance guarantees.
Receipt rendering is lazy but Room still loads the complete receipt history;
paging remains a future consideration for datasets beyond this demo.

Physical trolley transport is not exposed. The app connects to the existing
simulation gateway; hardware integration and calibration remain separate work.
Start and each Next require explicit customer actions. Gateway E-stop has no
customer reset endpoint. Existing Room data is preserved without migration.

Coil sizing reference: https://coil-kt.github.io/coil/compose/
