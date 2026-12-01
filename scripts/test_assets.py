import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "smartmarket-android" / "app" / "src" / "main" / "assets"


class OfflineAssetTest(unittest.TestCase):
    def test_product_ids_and_mapping(self):
        products = json.loads((ASSETS / "products.json").read_text(encoding="utf-8"))
        graph = json.loads((ASSETS / "graph.json").read_text(encoding="utf-8"))
        market_map = json.loads((ASSETS / "map.json").read_text(encoding="utf-8"))
        self.assertGreaterEqual(len(products), 30)
        for key in ("id", "sku", "barcode"):
            self.assertEqual(len(products), len({p[key] for p in products}))
        nodes = {n["id"] for n in graph["nodes"]}
        self.assertTrue(all(p["node_id"] in nodes and p["map_id"] == market_map["map_id"]
                            and p["map_version"] == market_map["map_version"] for p in products))

    def test_routes_use_real_graph_edges(self):
        graph = json.loads((ASSETS / "graph.json").read_text(encoding="utf-8"))
        routes = json.loads((ASSETS / "routes.json").read_text(encoding="utf-8"))
        edges = {(e["from"], e["to"]) for e in graph["edges"]}
        edges |= {(b, a) for a, b in list(edges)}
        for key, route in routes.items():
            start, end = map(int, key.split(":"))
            self.assertEqual(route["nodes"][0], start)
            self.assertEqual(route["nodes"][-1], end)
            self.assertTrue(all((a, b) in edges for a, b in zip(route["nodes"], route["nodes"][1:])))
            self.assertGreaterEqual(route["distance_m"], 0)


if __name__ == "__main__":
    unittest.main()
