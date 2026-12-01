"""Single-owner, simulation-only SmartMarket development gateway.

Run from repository root: python -m uvicorn app:app --app-dir smartmarket-android/development-gateway
No endpoint connects to serial, MQTT, or physical hardware.
"""
from __future__ import annotations

import asyncio
import json
import secrets
import sys
import time
from contextlib import asynccontextmanager
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

from fastapi import FastAPI, Header, HTTPException, WebSocket, WebSocketDisconnect
from pydantic import BaseModel, Field

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "simulator"))
from smart_trolley_sim.native_core import NavigationCore, NavState  # noqa: E402
from smart_trolley_sim.scenario import Scenario  # noqa: E402
from smart_trolley_sim.simulation import SimulationEngine  # noqa: E402

ASSETS = ROOT / "smartmarket-android" / "app" / "src" / "main" / "assets"
MAP = json.loads((ASSETS / "map.json").read_text(encoding="utf-8"))
GRAPH = json.loads((ASSETS / "graph.json").read_text(encoding="utf-8"))
SCENE_TEXT = (ASSETS / "scene.json").read_text(encoding="utf-8")
GRAPH_TEXT = json.dumps(GRAPH)
PRODUCTS = json.loads((ASSETS / "products.json").read_text(encoding="utf-8"))
NODES = {n["id"]: n for n in GRAPH["nodes"]}
for asset_name, source_name in (("map.json", "map.json"), ("graph.json", "graph.json"),
                                ("scene.json", "dashboard_scene.json")):
    if json.loads((ASSETS / asset_name).read_text(encoding="utf-8")) != json.loads((ROOT / "config" / source_name).read_text(encoding="utf-8")):
        raise RuntimeError(f"{asset_name} is stale; run smartmarket-android/scripts/generate_assets.py")


class CreateSession(BaseModel):
    trolley_id: str = "TROLLEY_SIM_01"


class Stops(BaseModel):
    node_ids: list[int] = Field(min_length=1, max_length=12)
    map_id: str
    map_version: int


class Mission(BaseModel):
    mission_id: str = Field(min_length=8, max_length=100)


@dataclass
class Session:
    id: str
    token: str
    trolley_id: str
    state: str = "IDLE"
    stops: list[int] = field(default_factory=list)
    index: int = 0
    mission_id: str = ""
    last_skip_id: str = ""
    engine: SimulationEngine | None = None
    last_pose: tuple[float, float, float] = (0.9, 1.2, 0.0)
    updated_ms: int = 0

    def snapshot(self) -> dict[str, Any]:
        nav = self.engine.core.status() if self.engine else None
        return {
            "session_id": self.id, "mode": "INTEGRATED_SIMULATION", "state": self.state,
            "mission_id": self.mission_id, "stops": self.stops, "active_index": self.index,
            "map_id": MAP["map_id"], "map_version": MAP["map_version"],
            "telemetry": None if not nav else {
                "timestamp_ms": self.updated_ms, "fresh": (int(time.time()*1000)-self.updated_ms) < 2000,
                "core_state": NavState.NAMES.get(nav.state, "UNKNOWN"),
                "x_m": nav.x_m, "y_m": nav.y_m, "heading_rad": nav.heading_rad,
                "position_valid": nav.position_valid, "position_fresh": nav.position_fresh,
                "destination_node": nav.destination_node, "route": nav.route,
                "active_waypoint_node": nav.active_waypoint_node,
                "remaining_distance_m": nav.remaining_distance_m,
            },
        }


session: Session | None = None


def require_session(session_id: str, token: str | None) -> Session:
    if session is None or session.id != session_id or not token or not secrets.compare_digest(token, session.token):
        raise HTTPException(403, "session ownership required")
    return session


def nearest_node(pose: tuple[float, float, float]) -> int:
    return min(NODES, key=lambda n: ((NODES[n]["x_m"]-pose[0])**2 + (NODES[n]["y_m"]-pose[1])**2, n))


def route(start: int, end: int) -> dict[str, Any]:
    if start not in NODES or end not in NODES:
        raise HTTPException(422, "unknown node")
    with NavigationCore(GRAPH_TEXT) as core:
        nodes, distance = core.plan_route_with_scene(GRAPH_TEXT, SCENE_TEXT, 0.2, start, end)
    if not nodes:
        raise HTTPException(422, "unreachable destination")
    return {"nodes": nodes, "distance_m": distance}


def validate_stops(payload: Stops) -> None:
    if payload.map_id != MAP["map_id"] or payload.map_version != MAP["map_version"]:
        raise HTTPException(409, "map revision mismatch")
    if len(set(payload.node_ids)) != len(payload.node_ids) or any(n not in NODES for n in payload.node_ids):
        raise HTTPException(422, "invalid or duplicate stop")


def order_stops(start: int, destinations: list[int]) -> tuple[list[int], float]:
    remaining = set(destinations)
    ordered: list[int] = []
    total = 0.0
    while remaining:
        candidates = [(route(start, n)["distance_m"], n) for n in sorted(remaining)]
        distance, chosen = min(candidates)
        total += distance
        ordered.append(chosen)
        remaining.remove(chosen)
        start = chosen
    return ordered, total


def begin_leg(s: Session) -> None:
    destination = s.stops[s.index]
    route(nearest_node(s.last_pose), destination)
    scenario = Scenario(name="smartmarket_gateway", description="Customer simulation mission",
                        start_x_m=s.last_pose[0], start_y_m=s.last_pose[1],
                        start_theta_rad=s.last_pose[2], destination_node=destination,
                        noise_enabled=False, timeout_s=180.0)
    s.engine = SimulationEngine(scenario, scene_json_override=SCENE_TEXT)
    s.engine.start_navigation()
    s.state = "NAVIGATING"
    s.updated_ms = int(time.time() * 1000)


async def tick() -> None:
    global session
    while True:
        s = session
        if s and s.engine and s.state == "NAVIGATING":
            try:
                s.engine.step()
                s.last_pose = s.engine.true_pose
                s.updated_ms = int(time.time() * 1000)
                core_state = s.engine.core.status().state
                if core_state == NavState.ARRIVED:
                    s.engine.plant.stop_immediately()
                    s.state = "WAITING_FOR_USER"
                elif core_state in (NavState.ERROR, NavState.POSITION_LOST, NavState.EMERGENCY_STOP) or s.engine.state.finished:
                    s.state = "ERROR"
            except Exception:
                s.engine.core.stop()
                s.engine.plant.stop_immediately()
                s.state = "ERROR"
        await asyncio.sleep(0.02)


@asynccontextmanager
async def lifespan(_: FastAPI):
    task = asyncio.create_task(tick())
    try:
        yield
    finally:
        task.cancel()


app = FastAPI(title="SmartMarket simulation gateway", lifespan=lifespan)


@app.get("/health")
async def health():
    return {"ok": True, "mode": "INTEGRATED_SIMULATION", "hardware_enabled": False}


@app.get("/api/v1/products")
async def products():
    return PRODUCTS


@app.get("/api/v1/map")
async def market_map():
    return {"map": MAP, "graph": GRAPH, "scene": json.loads(SCENE_TEXT)}


@app.post("/api/v1/sessions")
async def create_session(payload: CreateSession):
    global session
    if payload.trolley_id != "TROLLEY_SIM_01":
        raise HTTPException(422, "simulation trolley only")
    if session is not None and session.state not in ("COMPLETED", "CANCELLED"):
        raise HTTPException(409, "trolley already owned")
    session = Session(secrets.token_urlsafe(16), secrets.token_urlsafe(32), payload.trolley_id)
    return {"session_id": session.id, "session_token": session.token, "mode": "INTEGRATED_SIMULATION"}


@app.get("/api/v1/sessions/{session_id}")
async def snapshot(session_id: str, x_session_token: str | None = Header(default=None)):
    return require_session(session_id, x_session_token).snapshot()


@app.post("/api/v1/sessions/{session_id}/navigation/preview")
async def preview(session_id: str, payload: Stops, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.state not in ("IDLE", "ROUTE_PREVIEW", "COMPLETED", "CANCELLED"):
        raise HTTPException(409, "stop or cancel the active mission before preview")
    validate_stops(payload)
    ordered, distance = order_stops(nearest_node(s.last_pose), payload.node_ids)
    s.stops = ordered
    s.index = 0
    s.engine = None
    s.state = "ROUTE_PREVIEW"
    return {"stops": ordered, "distance_m": distance, "first_leg": route(nearest_node(s.last_pose), ordered[0])}


@app.post("/api/v1/sessions/{session_id}/navigation/start")
async def start(session_id: str, payload: Mission, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.mission_id == payload.mission_id:
        return s.snapshot()
    if s.state != "ROUTE_PREVIEW":
        raise HTTPException(409, "route preview required")
    begin_leg(s)
    s.mission_id = payload.mission_id
    return s.snapshot()


@app.post("/api/v1/sessions/{session_id}/navigation/reorder")
async def reorder(session_id: str, payload: Stops, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.state != "ROUTE_PREVIEW":
        raise HTTPException(409, "reorder requires route preview")
    validate_stops(payload)
    if set(payload.node_ids) != set(s.stops):
        raise HTTPException(422, "reorder must preserve all stops")
    from_node = nearest_node(s.last_pose)
    total = 0.0
    for to in payload.node_ids:
        total += route(from_node, to)["distance_m"]
        from_node = to
    s.stops = list(payload.node_ids)
    return {"stops": s.stops, "distance_m": total,
            "first_leg": route(nearest_node(s.last_pose), s.stops[0])}


@app.post("/api/v1/sessions/{session_id}/navigation/skip")
async def skip(session_id: str, payload: Mission, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.last_skip_id == payload.mission_id:
        return s.snapshot()
    if s.state != "WAITING_FOR_USER" or s.index + 1 >= len(s.stops):
        raise HTTPException(409, "skip requires a future stop while waiting")
    s.stops.pop(s.index + 1)
    s.last_skip_id = payload.mission_id
    return s.snapshot()


@app.post("/api/v1/sessions/{session_id}/navigation/next")
async def next_leg(session_id: str, payload: Mission, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.mission_id == payload.mission_id:
        return s.snapshot()
    if s.state != "WAITING_FOR_USER":
        raise HTTPException(409, "arrival and explicit next required")
    if s.index + 1 >= len(s.stops):
        s.state = "COMPLETED"
    else:
        s.index += 1
        try:
            begin_leg(s)
        except Exception:
            s.index -= 1
            raise
    s.mission_id = payload.mission_id
    return s.snapshot()


@app.post("/api/v1/sessions/{session_id}/navigation/stop")
async def stop(session_id: str, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.state == "EMERGENCY_STOP":
        raise HTTPException(409, "emergency stop is latched")
    if s.state != "NAVIGATING":
        raise HTTPException(409, "navigation is not active")
    if s.engine:
        s.engine.core.stop()
        s.engine.plant.stop_immediately()
    s.state = "PAUSED"
    return s.snapshot()


@app.post("/api/v1/sessions/{session_id}/navigation/resume")
async def resume(session_id: str, payload: Mission, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.state != "PAUSED":
        raise HTTPException(409, "paused mission required")
    if s.mission_id == payload.mission_id:
        raise HTTPException(409, "fresh mission id required")
    begin_leg(s)
    s.mission_id = payload.mission_id
    return s.snapshot()


@app.post("/api/v1/sessions/{session_id}/navigation/cancel")
async def cancel(session_id: str, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.state == "EMERGENCY_STOP":
        raise HTTPException(409, "emergency stop is latched")
    if s.engine:
        s.engine.cancel()
        s.engine.plant.stop_immediately()
    s.state = "CANCELLED"
    s.stops.clear()
    return s.snapshot()


@app.post("/api/v1/sessions/{session_id}/navigation/estop")
async def estop(session_id: str, x_session_token: str | None = Header(default=None)):
    s = require_session(session_id, x_session_token)
    if s.engine:
        s.engine.emergency_stop()
    s.state = "EMERGENCY_STOP"
    return s.snapshot()


@app.websocket("/api/v1/sessions/{session_id}/stream")
async def stream(websocket: WebSocket, session_id: str, token: str):
    if session is None or session.id != session_id or not secrets.compare_digest(token, session.token):
        await websocket.close(code=1008)
        return
    await websocket.accept()
    try:
        while True:
            await websocket.send_json(session.snapshot())
            await asyncio.sleep(0.2)
    except (WebSocketDisconnect, RuntimeError):
        return
    finally:
        if session and session.id == session_id and session.state == "NAVIGATING" and session.engine:
            session.engine.core.stop()
            session.engine.plant.stop_immediately()
            session.state = "CONNECTION_LOST"
