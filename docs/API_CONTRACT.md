# Development gateway API

All endpoints are local simulation only. `GET /health` reports the mode and hardware lock. `GET /api/v1/products` returns local dummy catalog; `GET /api/v1/map` returns active map, graph and scene.

`POST /api/v1/sessions` accepts `{"trolley_id":"TROLLEY_SIM_01"}` and returns `session_id`, random `session_token`, and mode. Other session calls require `X-Session-Token`. One session owns the trolley; a second session gets HTTP 409 until the first is completed or cancelled. Ownership is in memory and intended for local development only.

`POST /api/v1/sessions/{id}/navigation/preview` accepts `node_ids`, `map_id`, `map_version`; it returns ordered `stops`, total `distance_m`, and `first_leg` with `nodes` and `distance_m`. The order is deterministic nearest-neighbor over C++ route costs. It is a heuristic, not globally optimal. Duplicate, unknown, unreachable or mismatched-map requests fail with 422/409.

`POST .../navigation/start`, `next`, and `resume` accept a client generated `mission_id` (8–100 characters). `start` requires preview; `next` requires confirmed `WAITING_FOR_USER`; `resume` requires `PAUSED` and a fresh ID. Identical mission IDs return the current snapshot for start/next. Each leg runs a new actual simulator scenario from the latest plant pose. `stop`, `cancel`, and `estop` accept an empty body. Stop immediately zeros the simulated plant; E-stop is latched and has no reset endpoint. There is no raw engineering control endpoint.

`POST .../navigation/reorder` accepts the same map revision and a permutation of previewed node IDs; it works only in `ROUTE_PREVIEW`. `POST .../navigation/skip` accepts a unique `mission_id` as an idempotency key and removes the next stop only while `WAITING_FOR_USER`. Neither starts motion.

`GET /api/v1/sessions/{id}` returns session state, map revision, mission ID, ordered stops, active index, and telemetry with timestamp, core state, pose, heading, validity, route, remaining distance. `WS /api/v1/sessions/{id}/stream?token=...` sends this snapshot at 5 Hz. Client transport success is not proof of physical movement. The gateway is not a production auth service; the query token is only acceptable on local development loopback.
