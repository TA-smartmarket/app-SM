# Architecture

`MainActivity` renders Compose screens through Navigation Compose from `MarketViewModel`. `SeedData` reads versioned local catalog, map, graph, scene and all-pairs route assets. `StoreDatabase` persists planned items, simulated basket and local TEST PAYMENT receipts. `GatewayClient` uses Retrofit with OkHttp and kotlinx.serialization JSON for simulation REST, and OkHttp WebSocket for snapshots. No Android API issues low-level motor commands.

Hilt provides the seed data, Room database, payment repository and DataStore settings repository to the ViewModel. DataStore persists onboarding, operating mode, gateway URL and budget; pairing and active motion are deliberately not restored after process death.

Local photo-style demo cutouts are bundled for the six Snack items and six other categories, with vector assets as a fallback. `StopOrdering` implements deterministic nearest-neighbor visit ordering using canonical C++ route costs, distinct from shortest-path computation. `DemoPaymentRepository` and `BasketEventSource` define simulation and future sensor boundaries; no RFID event can change the current billable basket.

The asset generator calls `NavigationCore.plan_route_with_scene()` through the existing C ABI. The offline app animates a marker along those canonical paths; this is a visual demo, not the physics simulator or firmware state. The FastAPI development gateway creates `SimulationEngine` legs and advances the actual native C++ FSM and Python trolley plant. It has one in-memory session and never connects to a real trolley.

`OFFLINE_DEMO` and `INTEGRATED_SIMULATION` have distinct data sources. `REAL_HARDWARE` is a locked enum with no UI path. Planned quantities never become basket quantities without explicit demo addition. Arrival is server state in integrated mode and a completed fixture animation in offline mode; both wait for explicit Next. Gateway E-stop stays latched.

The map uses `smart_market_map`: metres, bottom-left origin, X right, Y up. The Canvas flips Y and draws rotated rack polygons from `scene.json`; route geometry comes from C++ fixtures or gateway telemetry. Graph and map ID/version are checked before routing.
