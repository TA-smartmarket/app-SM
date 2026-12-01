import importlib.util
import sys
import unittest
from pathlib import Path

from fastapi import HTTPException
from fastapi.testclient import TestClient

path = Path(__file__).with_name("app.py")
spec = importlib.util.spec_from_file_location("smartmarket_gateway", path)
gateway = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = gateway
spec.loader.exec_module(gateway)


class GatewayTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        gateway.session = None
        created = await gateway.create_session(gateway.CreateSession())
        self.id = created["session_id"]
        self.token = created["session_token"]

    async def test_preview_and_ownership(self):
        with self.assertRaises(HTTPException) as cm:
            await gateway.snapshot(self.id, "wrong")
        self.assertEqual(cm.exception.status_code, 403)
        payload = gateway.Stops(node_ids=[10, 11], map_id="SMART_MARKET_MAIN", map_version=1)
        result = await gateway.preview(self.id, payload, self.token)
        self.assertEqual(result["stops"], [10, 11])
        self.assertGreater(result["distance_m"], 0)
        with self.assertRaises(HTTPException) as cm:
            await gateway.preview(self.id, gateway.Stops(node_ids=[10], map_id="BAD", map_version=1), self.token)
        self.assertEqual(cm.exception.status_code, 409)

    async def test_explicit_next_and_actual_simulator(self):
        payload = gateway.Stops(node_ids=[2, 3], map_id="SMART_MARKET_MAIN", map_version=1)
        await gateway.preview(self.id, payload, self.token)
        started = await gateway.start(self.id, gateway.Mission(mission_id="mission-001"), self.token)
        self.assertEqual(started["state"], "NAVIGATING")
        with self.assertRaises(HTTPException) as cm:
            await gateway.next_leg(self.id, gateway.Mission(mission_id="mission-002"), self.token)
        self.assertEqual(cm.exception.status_code, 409)
        for _ in range(3000):
            gateway.session.engine.step()
            if gateway.session.engine.core.status().state == gateway.NavState.ARRIVED:
                break
        else:
            self.fail("canonical simulator did not arrive")
        gateway.session.last_pose = gateway.session.engine.true_pose
        gateway.session.state = "WAITING_FOR_USER"
        advanced = await gateway.next_leg(self.id, gateway.Mission(mission_id="mission-002"), self.token)
        self.assertEqual(advanced["state"], "NAVIGATING")
        self.assertEqual(advanced["active_index"], 1)
        self.assertEqual(advanced["telemetry"]["destination_node"], 3)

    async def test_estop_is_latched(self):
        await gateway.preview(self.id, gateway.Stops(node_ids=[2], map_id="SMART_MARKET_MAIN", map_version=1), self.token)
        await gateway.start(self.id, gateway.Mission(mission_id="mission-001"), self.token)
        result = await gateway.estop(self.id, self.token)
        self.assertEqual(result["state"], "EMERGENCY_STOP")
        with self.assertRaises(HTTPException):
            await gateway.resume(self.id, gateway.Mission(mission_id="mission-002"), self.token)
        with self.assertRaises(HTTPException):
            await gateway.cancel(self.id, self.token)
        with self.assertRaises(HTTPException):
            await gateway.preview(self.id, gateway.Stops(node_ids=[3], map_id="SMART_MARKET_MAIN", map_version=1), self.token)

    async def test_duplicate_start_and_owner_conflict(self):
        with self.assertRaises(HTTPException) as cm:
            await gateway.create_session(gateway.CreateSession())
        self.assertEqual(cm.exception.status_code, 409)
        await gateway.preview(self.id, gateway.Stops(node_ids=[2], map_id="SMART_MARKET_MAIN", map_version=1), self.token)
        mission = gateway.Mission(mission_id="mission-001")
        first = await gateway.start(self.id, mission, self.token)
        duplicate = await gateway.start(self.id, mission, self.token)
        self.assertEqual(first["mission_id"], duplicate["mission_id"])
        self.assertEqual(first["active_index"], duplicate["active_index"])

    async def test_reorder_then_skip_only_while_waiting(self):
        payload = gateway.Stops(node_ids=[2, 3, 10], map_id="SMART_MARKET_MAIN", map_version=1)
        await gateway.preview(self.id, payload, self.token)
        reordered = await gateway.reorder(self.id,
            gateway.Stops(node_ids=[3, 2, 10], map_id="SMART_MARKET_MAIN", map_version=1), self.token)
        self.assertEqual(reordered["stops"], [3, 2, 10])
        await gateway.start(self.id, gateway.Mission(mission_id="mission-001"), self.token)
        with self.assertRaises(HTTPException):
            await gateway.skip(self.id, gateway.Mission(mission_id="skip-001"), self.token)
        gateway.session.state = "WAITING_FOR_USER"
        skipped = await gateway.skip(self.id, gateway.Mission(mission_id="skip-001"), self.token)
        self.assertEqual(skipped["stops"], [3, 10])
        self.assertEqual((await gateway.skip(self.id, gateway.Mission(mission_id="skip-001"), self.token))["stops"], [3, 10])


class HttpContractTest(unittest.TestCase):
    def test_http_and_websocket(self):
        gateway.session = None
        with TestClient(gateway.app) as client:
            self.assertTrue(client.get("/health").json()["ok"])
            created = client.post("/api/v1/sessions", json={"trolley_id": "TROLLEY_SIM_01"}).json()
            path = f"/api/v1/sessions/{created['session_id']}"
            self.assertEqual(client.get(path).status_code, 403)
            headers = {"X-Session-Token": created["session_token"]}
            self.assertEqual(client.get(path, headers=headers).status_code, 200)
            with client.websocket_connect(path + "/stream?token=" + created["session_token"]) as ws:
                snapshot = ws.receive_json()
                self.assertEqual(snapshot["state"], "IDLE")
                self.assertEqual(snapshot["mode"], "INTEGRATED_SIMULATION")


if __name__ == "__main__":
    unittest.main()
