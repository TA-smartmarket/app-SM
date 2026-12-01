# SmartMarket — Autonomous Shopping Assistant
## Product Requirements Document (PRD) v1.0

**Status:** Final product decisions; navigation-first implementation scope  
**Platform:** Android native (Kotlin + Jetpack Compose)  
**Project:** SmartMarket / Smart Trolley  
**Currency:** IDR  
**Language:** Bahasa Indonesia

## 1. Product overview

SmartMarket is a customer-facing smartphone application for physical supermarket shopping. It integrates an autonomous ESP32-S3 trolley with UWB/EKF positioning, Dijkstra path planning, nonlinear differential-drive kinematics, PID motor control, and AS5600 encoder odometry. Customers browse products, create shopping lists, navigate to product locations, monitor trolley movement, and track shopping expenses.

The first release must demonstrate the complete catalog-to-navigation experience using dummy products and simulation. RFID, load cell, barcode fallback, the team's production backend, and QRIS are future integrations; their absence must not block the MVP.

| Parameter | Decision |
|---|---|
| Device | Customer's Android smartphone |
| Minimum OS | Android 8.0 / API 26 (proposed technical baseline) |
| UI | Jetpack Compose, marketplace-inspired (Tokopedia-style, original branding) |
| Architecture | Pragmatic Clean Architecture + MVVM + UDF |
| Navigation | Single destination and multi-destination |
| Arrival behavior | Stop and wait for explicit Next from customer |
| Basket | Dummy in MVP; RFID + load cell with barcode fallback in production |
| Payment | Simulated in MVP; QRIS directly within app in production |
| Production backend | Existing SmartMarket team backend, contract to be agreed |
| Inventory administration | Separate admin website, out of Android scope |

## 2. Repository references and integration evidence

- [wideband-navigation](https://github.com/TA-smartmarket/wideband-navigation): existing navigation system and simulator.
- [Integration guide](https://github.com/TA-smartmarket/wideband-navigation/blob/main/docs/integration.md)
- [Data contract](https://github.com/TA-smartmarket/wideband-navigation/blob/main/docs/data_contract.md)
- [MQTT integration](https://github.com/TA-smartmarket/wideband-navigation/blob/main/docs/mqtt_nodered.md)
- [Dashboard API source](https://github.com/TA-smartmarket/wideband-navigation/blob/main/dashboard/main.py)
- [rfid-v1](https://github.com/TA-smartmarket/rfid-v1/tree/main): reference ESP32 firmware.
- [RFID firmware source](https://github.com/TA-smartmarket/rfid-v1/blob/main/src/main.cpp)

The navigation repository exposes an engineering FastAPI dashboard, MQTT bridge, map and graph files, a native C++17 navigation core, and simulator bindings. The Android app must not reimplement Dijkstra, differential-drive kinematics, or PID. The engineering dashboard is not a customer backend.

The RFID repository uses MFRC522 (HF 13.56 MHz, not UHF) and HX711 on ESP32. It reads one tag and correlates it with a stable weight change within a 10-second window. Its upstream transport is currently a serial placeholder (`sendToServerPlaceholder()`); JSON includes `simulated: true`, `delivered: false`, and `transport: serial_placeholder`. No real server delivery is established by that code.

| RFID event | Meaning |
|---|---|
| RFID_SCAN | Tag recognized, awaiting stable weight change |
| ITEM_ADDED / ITEM_REMOVED | Paired positive / negative weight change |
| RFID_BUSY | Another scan is pending |
| TAG_TIMEOUT | No matching weight change in time |
| WEIGHT_CHANGED_UNPAIRED | Unpaired change in weight |
| RFID_SCAN_UNVERIFIED | Sensor not ready for verification |
| HX711_TIMEOUT / HX711_SATURATION | Sensor data unavailable or invalid |

## 3. Development scope and milestones

| Stage | Scope | Completion gate |
|---|---|---|
| A — Android MVP | Offline catalog, list, pairing, navigation simulation, basket, price, demo checkout | Installable APK and tests |
| B — Integrated simulation | Gateway, canonical C++ navigation core, actual simulated telemetry and map | End-to-end simulator integration evidence |
| C — Controlled hardware | ESP32-S3, UWB/EKF, MQTT, map sync, authorization and fail-safe | Supervised safety validation, separate from MVP |
| D — Smart basket | RFID, HX711, barcode fallback, inventory reconciliation | Verified event transport and product mappings |
| E — Transactions | Team backend, authentication, QRIS, receipt, Smart Cashier | Provider-confirmed payment and integration tests |

Stages A and B are the current development target. Stage C must stay locked until safety prerequisites are validated. Stages D and E are design boundaries only, except explicit mock features.

## 4. UI/UX specification

Use an original marketplace design with clear hierarchy, product imagery, readable prices, two-column product grid, category shortcuts and prominent trolley connection status. Avoid copying proprietary Tokopedia branding or assets.

| Token | Value |
|---|---|
| Primary | #008C45 |
| Secondary | #006B35 |
| Accent | #E8F5EE |
| Light surface | #F5F6F8 |
| Text | #17212B |
| Typography | Plus Jakarta Sans (licensed bundled font) or Roboto |
| Spacing | 4, 8, 12, 16, 24, 32 dp |
| Corner radius | 8–16 dp |
| Touch target | At least 48 dp |

Support light and dark themes, responsive portrait layouts, screen reader semantics, text scaling, system insets, loading/empty/error states, and subtle motion. All active controls must work. Future integrations should display an explicit unavailable/demo state, not misleading success.

Bottom navigation: **Home | Kategori | Navigasi | Keranjang | Akun**.

Screens: splash, onboarding, guest entry, trolley selection, simulated pairing, home, categories, catalog, search, detail, shopping list, route preview, live navigation, basket, budget, checkout, demo payment result, local transaction history, profile, and developer/connection settings.

Home contains product search, promotional banner, current trolley/mode, category shortcuts, recommendations, active shopping list and basket total. Product detail contains photo, name, description, price, stock, weight, rack location and desired quantity, with two distinct actions: **Antar ke Produk** and **Tambah ke Daftar**. Neither action directly modifies the physical basket.

## 5. Functional requirements

P0 = mandatory MVP; P1 = enhancement after core navigation; P2 = external/future integration.

| ID | Requirement | Priority |
|---|---|---|
| FR-01 | Splash and onboarding | P0 |
| FR-02 | Guest session | P0 |
| FR-03 | Trolley pairing simulation | P0 |
| FR-04 | Marketplace home | P0 |
| FR-05 | Product catalog | P0 |
| FR-06 | Search and filter | P0 |
| FR-07 | Product details | P0 |
| FR-08 | Persistent shopping list | P0 |
| FR-09 | Single destination navigation | P0 |
| FR-10 | Multi-destination navigation | P0 |
| FR-11 | Live indoor map | P0 |
| FR-12 | Pause, resume, stop and cancel | P0 |
| FR-13 | Emergency stop UI | P0 |
| FR-14 | Dummy basket | P0 |
| FR-15 | Automatic price calculation | P0 |
| FR-16 | Backend connection settings | P0 |
| FR-17 | Checkout and payment simulation | P0 |
| FR-18 | Favorites | P1 |
| FR-19 | Budget management | P1 |
| FR-20 | Notifications | P1 |
| FR-21 | Production login/register | P2 |
| FR-22 | Real RFID and load cell | P2 |
| FR-23 | Barcode fallback with validation | P2 |
| FR-24 | Real QRIS | P2 |
| FR-25 | Production digital receipt | P2 |
| FR-26 | Production transaction history | P2 |

Budget warnings and local demo receipt/history may be implemented in MVP after core navigation; real receipts/history remain P2.

## 6. Navigation behavior

### 6.1 Single destination

1. Select a product and resolve its destination node against the active map/version.
2. Request route preview and show distance and destination.
3. Customer confirms Start.
4. Send one validated navigation mission, wait for acknowledgement and fresh state.
5. Show pose, heading, route, active destination, remaining distance and ETA if supported.
6. Detect arrival only from the selected mode's authoritative state; stop and wait.
7. Customer may confirm a simulated item addition or explicitly choose the next action.

### 6.2 Multi-destination

- Group requested products sharing one destination node; keep product quantities separate.
- Use canonical Dijkstra route costs between nodes. For initial visit ordering, use a deterministic nearest-neighbor heuristic; optional 2-opt may refine it. Neither guarantees global optimum.
- Show the proposed sequence, total distance if available, and unreachable products explicitly.
- Execute one leg at a time. At each confirmed arrival, stop and enter WAITING_FOR_USER. Show products at that stop and button **Lanjut ke Produk Berikutnya**.
- Only explicit Next triggers the next leg, recalculated from latest valid position. RFID or weight changes never trigger motion.
- Allow explicit skip/reorder, but never redirect an active mission silently. Revalidate before resuming.
- Visited stops and purchased items are independent states. At the end, offer explicit navigation to the checkout node.

### 6.3 Application state model

```mermaid
flowchart TD
 A[IDLE] --> B[SELECTING PRODUCTS]
 B --> C[ROUTE_PREVIEW]
 C --> D[COMMAND_PENDING]
 D --> E[NAVIGATING]
 E --> F[ARRIVED]
 F --> G[WAITING_FOR_USER]
 G -->|Explicit Next| H{More stops?}
 H -->|Yes| D
 H -->|No| I[COMPLETED]
 I --> J[CHECKOUT_READY]
 E -->|Pause| K[STOP_REQUESTED]
 K -->|Stop confirmed| P[PAUSED]
 P -->|Explicit validated resume| D
 E -->|Fault| L[FAULT / STOP]
 L --> M[Authorized recovery]
```

Additional application states: REPLANNING, POSITION_LOST, CONNECTION_LOST, EMERGENCY_STOP, ERROR. Map real firmware states explicitly; WAITING_FOR_USER is app/session state, not new firmware logic. Never equate HTTP submission with motor movement or arrival. No automatic resume after faults, disconnect, process death, firmware reboot or map change.

### 6.4 Indoor map

Render using Compose Canvas: map boundary, rotated racks, actual route geometry, trolley pose and heading, current waypoint, destination, ordered stops, checkout, parking, and legend. Support zoom, pan, reset and center-on-trolley. Respect meter units, bottom-left origin, positive Y upward, and heading CCW from +X. Scale to fit aspect ratio and account for origin offsets. For origin (ox, oy) and map height H:

`screenX = offsetX + scale * (x - ox)`  
`screenY = offsetY + scale * (H - (y - oy))`

Never draw a straight-line fallback through obstacles. If full hardware route geometry is unavailable, disclose it rather than inventing it. Stale/invalid telemetry must be visibly labelled.

## 7. Dummy product and map data

The checked-out seed graph maps node IDs as follows. This must be validated at runtime against active map/graph; never permanently hardcode physical destinations.

| Node | Name |
|---:|---|
| 1 | masuk |
| 2 | snack-keripik |
| 3 | snack-biskuit |
| 4 | kasir |
| 5–8 | persimpangan |
| 9 | makanan-instan |
| 10 | produk-susu |
| 11 | produk-roti |
| 12 | parkir |

Seed examples (all prices and masses are dummy data):

| Product | Price IDR | Weight g | Node |
|---|---:|---:|---:|
| Keripik Kentang | 12000 | 68 | 2 |
| Keripik Singkong | 10000 | 80 | 2 |
| Snack Jagung | 8000 | 60 | 2 |
| Biskuit Cokelat | 8500 | 133 | 3 |
| Wafer Vanilla | 7000 | 100 | 3 |
| Biskuit Susu | 9000 | 120 | 3 |
| Mi Goreng | 3500 | 85 | 9 |
| Mi Kuah | 3000 | 75 | 9 |
| Mi Cup | 6500 | 75 | 9 |
| Susu UHT 250 ml | 7500 | 270 | 10 |
| Susu Cokelat | 8000 | 270 | 10 |
| Susu UHT 1 L | 18000 | 1050 | 10 |
| Roti Cokelat | 6000 | 65 | 11 |
| Roti Keju | 6500 | 70 | 11 |
| Roti Tawar | 16000 | 350 | 11 |

Agent must create at least 30 realistic dummy products with unique IDs, SKUs, dummy barcodes, local licensed/original assets, stock, description, price, category, mass and valid node mapping. Use map ID/version with mapping. No remote image dependency in offline mode.

## 8. Basket, pricing and checkout

Shopping list = planned items/estimates. Basket = actual or explicitly simulated items/charges. Keep these models separate.

MVP: simulate adding/removing individual items and quantities, show subtotal, discount and final total, budget and warnings. Use integer Rupiah (`Long` in Kotlin), validate positive quantity and nonnegative price, prevent arithmetic overflow, and never use Float/Double for money.

Total = sum(unit_price × quantity) − valid discounts. Demo estimates and final basket totals remain distinct.

Production: only verified backend basket events modify billable quantities. Deduplicate event IDs including device boot/session identity, validate SKU/UID, basket ownership, calibrated/stable weight and change, and reconcile discrepancies. Barcode fallback proposes a product but cannot bypass verification. Unpaired/ambiguous changes must not modify billable totals. Load cell is not an identity sensor.

Checkout: product summary, quantity, subtotal, discounts, amount, session/trolley IDs and validation. Explicit action may navigate to checkout. MVP payment simulation supports success, failure and cancellation; display TEST PAYMENT and create local demo receipt/history. No authentic merchant-looking QR in simulation.

Production QRIS: server creates transaction with an authorized provider, returns payment flow, verifies server-side confirmation, manages expiry and idempotency. Same-phone QR payment needs provider-supported gallery import/deep link or a second device. No merchant secrets in app. Do not mark paid based on client click.

## 9. Architecture and technology

```mermaid
flowchart TD
 A[Android Kotlin App] <-->|REST and WebSocket| B[SmartMarket API / Development Gateway]
 B --> C[Catalog and session]
 B --> D[Basket and transaction]
 B --> E[Navigation adapter]
 E <--> F[Existing navigation core / simulator / dashboard]
 F <-->|MQTT| G[ESP32-S3]
 H[UWB/EKF] --> G
 G --> I[Motor driver and wheels]
 J[RFID and HX711] -. future .-> D
 D -. future .-> K[QRIS / Smart Cashier]
```

Android: Kotlin, Compose, Material 3, Navigation Compose, MVVM/UDF, Hilt, Coroutines/StateFlow, Retrofit, OkHttp, kotlinx.serialization, Room, DataStore, Coil, Canvas, Gradle Kotlin DSL/Version Catalog; future CameraX + ML Kit. Tests: JUnit, coroutine tests, MockWebServer, Compose UI tests. Temporary development gateway: FastAPI (proposal); use team's backend in production. MQTT remains internal, not a direct customer motor-control interface.

Choose stable compatible dependency versions after checking the actual Android SDK/AGP/Kotlin/JDK matrix. No invented versions.

## 10. Operating modes

| Mode | Behavior |
|---|---|
| OFFLINE_DEMO | Default; no internet/hardware. Local dummy products and deterministic route fixtures produced by canonical core; simulate pose along fixtures. |
| INTEGRATED_SIMULATION | Local gateway to actual simulator/native C++ core; real simulator state and telemetry via REST/WS. |
| REAL_HARDWARE | Real data and commands via restricted gateway, locked until controlled validation. |

Do not introduce Kotlin Dijkstra. Never silently fall back to simulation in hardware mode. A dashboard simulation flag is not proof of a running navigation simulation engine; implement the simulator adapter if needed.

## 11. API contracts

### 11.1 Existing engineering endpoints (verified in repository source)

| Method | Endpoint | Function |
|---|---|---|
| GET | /api/state | Map, graph, scene, telemetry, connection snapshot |
| POST | /api/route | Route preview |
| POST | /api/control | Engineering command |
| WS | /ws | Snapshot stream |
| POST | /api/simulation/start | Set simulation mission flag |
| POST | /api/simulation/stop | Clear simulation mission flag |

Example destination command:
```json
{"type":"navigation.destination","node_id":10}
```
Stop and E-stop:
```json
{"type":"navigation.stop"}
```
```json
{"type":"estop"}
```
Preview request:
```json
{"start":1,"destination":10}
```
Illustrative preview response (not verified path result):
```json
{"nodes":[1,5,9,10],"distance_m":6.0}
```

Inspect exact firmware command semantics for resume/cancel. Require command correlation, session ownership, map version, fresh telemetry and idempotency. Raw `/api/control` must not be exposed to customers.

MQTT topics under `smart_trolley/TROLLEY_01/`: `telemetry`, `wheel_telemetry`, `position_verification`, `status`, `event`, `command`, `response`. Inspect protocol version and envelope. Existing development broker allows anonymous clients; use only in trusted isolated lab. Never retain movement commands.

### 11.2 Proposed customer API (not verified in team backend)

| Method | Path |
|---|---|
| GET | /api/v1/products |
| GET | /api/v1/products/{id} |
| GET | /api/v1/categories |
| GET | /api/v1/trolleys |
| POST | /api/v1/sessions |
| GET | /api/v1/sessions/{id} |
| POST | /api/v1/sessions/{id}/navigation/preview |
| POST | /api/v1/sessions/{id}/navigation/start |
| POST | /api/v1/sessions/{id}/navigation/next |
| POST | /api/v1/sessions/{id}/navigation/stop |
| POST | /api/v1/sessions/{id}/navigation/resume |
| POST | /api/v1/sessions/{id}/navigation/cancel |
| POST | /api/v1/sessions/{id}/navigation/estop |
| GET | /api/v1/sessions/{id}/basket |
| GET | /api/v1/map |
| WS | /api/v1/sessions/{id}/stream |

Future checkout and payment endpoints require agreement with team/provider. Development gateway should expose normalized errors, health checks, session ownership, and command allowlist. Map/graph/scene source and revisions must agree. Existing local map and positioning server documentation have different dimensions, so read runtime source and block mismatches.

## 12. Data model

| Entity | Main fields |
|---|---|
| Product | id, sku, barcode, name, description, category, unitPriceIdr, stock, nominalWeightG, mapId, mapVersion, nodeId, image |
| Category | id, name, icon |
| Trolley | id, status, connection, activeSession |
| ShoppingSession | id, customerId/guestId, trolleyId, state, mode |
| ShoppingListItem | productId, requestedQty |
| BasketItem | productId, verifiedQty, unitPriceIdr |
| NavigationMission | id, sessionId, destination, state, correlationId |
| NavigationStop | nodeId, sequence, productIds, visitStatus |
| Map | id, version, frame, origin, dimensions, nodes, edges, obstacles |
| Telemetry | timestamp, pose, heading, quality, destination, route, state, freshness |
| BasketEvent | eventId, bootId, deviceId, UID, weight, delta, validation |
| Transaction | id, amountIdr, sessionId, state |
| Payment | id, transactionId, providerReference, state |

## 13. Non-functional requirements

These are acceptance targets, not measured performance.

| Metric | Target |
|---|---|
| Cold start | ≤3 s on test device |
| Local product search | ≤300 ms |
| Telemetry | Handle 5–10 Hz without blocking UI |
| Map rendering | Target 60 FPS on suitable device |
| Stale UI indication | After 2 s without fresh data; independent of motor watchdog |
| Recovery | Bounded exponential backoff with jitter, reconcile fresh snapshot; no replay of motion commands |
| Persistence | Shopping list survives app close/restart |
| Security | HTTPS/WSS production; cleartext limited to debug configuration |
| Money | Integer IDR, checked arithmetic |
| Reliability | No duplicate missions or payments; no unintended motion |
| Accessibility | 48 dp touch targets, labels, readable contrast and text scaling |

## 14. Safety and ownership

- Firmware maintains actuator control, local safety interlocks and physical E-stop. Android must not send low-level motor/PID/encoder/pose/reset-E-stop commands.
- Allow one active customer mission/session per trolley; operator arbitration is required for concurrent control.
- Verify autonomous mission communication watchdog before live operation. Existing 350 ms manual heartbeat must not be presumed to protect autonomous mode.
- On lost connection, do not claim stop unless confirmed; show stop unconfirmed and request operator intervention. Never auto-resume after reconnect, invalid position, E-stop, reboot or map change.
- Hardware mode stays locked until authorized setup, compatible map/graph, positioning readiness, command correlation, and controlled validation pass. Test with wheels raised before supervised floor tests.
- Static obstacle routing is not dynamic human collision detection; no uncontrolled use in public areas.
- Never emit hardware movement during automated software testing.

## 15. Suggested project structure

```text
smartmarket-android/
  app/
  core/{common,model,design-system,network,database,testing}/
  data/
  domain/
  feature/{home,catalog,product,pairing,shopping-list,navigation,basket,checkout,profile}/
  integration/{navigation,rfid,payment}/
  development-gateway/
  fixtures/
  docs/{PRD,API_CONTRACT,ARCHITECTURE,REPOSITORY_AUDIT,INTEGRATION_GUIDE,TEST_REPORT}.md
  gradle/
  AGENTS.md
  README.md
  IMPLEMENTATION_PROGRESS.md
```

Use pragmatic module boundaries; not every directory must become a separate Gradle module.

## 16. Testing and acceptance criteria

| Acceptance | Evidence |
|---|---|
| Build | Gradle assembleDebug, unit tests and lint output; APK exists |
| Offline | Works without external server/hardware; >=30 products; search, list persistence, basket and demo checkout |
| Navigation | Valid single/multi-stop routes, group same destination, actual map coordinates, stop at each destination, explicit Next |
| Guardrails | Invalid/unreachable nodes, stale/duplicate/out-of-order telemetry, mode separation, no replay, no unauthorized motion |
| Gateway | API and WS tests, canonical planner route output and simulator telemetry |
| UI | Functional screens, loading/error states, accessible controls, emulator test if available |
| Transactions | Integer arithmetic, invalid/negative quantity, duplicate events and payment mock cases |
| Documentation | Setup, repository audit, contracts, architecture, progress, actual test report and known limitations |

Test process recreation, connection loss, map changes, emergency stop, session ownership, duplicate mission IDs, unknown barcode and simulated payment failure/cancellation. Tests must not require live hardware.

Separate readiness labels: OFFLINE DEMO VALIDATED, INTEGRATED SIMULATION VALIDATED, CONTROLLED HARDWARE VALIDATED, PRODUCTION READY. Only claim a label when evidence supports it.

## 17. Decisions, dependencies and limitations

Additional proposed technical decisions: minimum SDK API 26, FastAPI development gateway, at least 30 dummy products, three operating modes, and nearest-neighbor visit ordering. Production backend contract, payment provider, real RFID transport, dynamic obstacle sensing, and autonomous mission safety watchdog are not confirmed. No application has been built or hardware validated by this PRD. The included master prompt directs the agent to implement and verify the navigation-first MVP now, while preserving integration boundaries.
