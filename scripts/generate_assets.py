"""Generate offline seed and all-pairs routes using navigation_core C ABI."""
from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "simulator"))
from smart_trolley_sim.native_core import NavigationCore  # noqa: E402

OUT = ROOT / "smartmarket-android" / "app" / "src" / "main" / "assets"
OUT.mkdir(parents=True, exist_ok=True)

items = [
    ("Keripik Kentang", "Snack", 12000, 68, 2),
    ("Keripik Singkong", "Snack", 10000, 80, 2),
    ("Snack Jagung", "Snack", 8000, 60, 2),
    ("Keripik Pisang", "Snack", 11000, 70, 2),
    ("Kacang Panggang", "Snack", 13000, 100, 2),
    ("Popcorn Karamel", "Snack", 9000, 75, 2),
    ("Biskuit Cokelat", "Biskuit", 8500, 133, 3),
    ("Wafer Vanilla", "Biskuit", 7000, 100, 3),
    ("Biskuit Susu", "Biskuit", 9000, 120, 3),
    ("Biskuit Kelapa", "Biskuit", 9500, 125, 3),
    ("Cracker Gandum", "Biskuit", 10500, 140, 3),
    ("Wafer Cokelat", "Biskuit", 7500, 105, 3),
    ("Mi Goreng", "Makanan Instan", 3500, 85, 9),
    ("Mi Kuah", "Makanan Instan", 3000, 75, 9),
    ("Mi Cup", "Makanan Instan", 6500, 75, 9),
    ("Bubur Ayam Instan", "Makanan Instan", 5500, 55, 9),
    ("Pasta Instan", "Makanan Instan", 12000, 150, 9),
    ("Sup Krim Instan", "Makanan Instan", 7000, 70, 9),
    ("Susu UHT 250 ml", "Susu", 7500, 270, 10),
    ("Susu Cokelat", "Susu", 8000, 270, 10),
    ("Susu UHT 1 L", "Susu", 18000, 1050, 10),
    ("Susu Stroberi", "Susu", 8000, 270, 10),
    ("Susu Kedelai", "Susu", 9000, 300, 10),
    ("Susu Rendah Lemak", "Susu", 19000, 1050, 10),
    ("Roti Cokelat", "Roti", 6000, 65, 11),
    ("Roti Keju", "Roti", 6500, 70, 11),
    ("Roti Tawar", "Roti", 16000, 350, 11),
    ("Roti Gandum", "Roti", 19000, 400, 11),
    ("Roti Sosis", "Roti", 8500, 95, 11),
    ("Roti Pisang", "Roti", 7000, 80, 11),
    ("Air Mineral 600 ml", "Minuman", 4000, 620, 10),
    ("Teh Melati Botol", "Minuman", 6500, 380, 10),
    ("Kopi Susu Botol", "Minuman", 12000, 280, 10),
    ("Jus Jeruk Kotak", "Minuman", 9000, 260, 10),
    ("Sereal Cokelat", "Sarapan", 28000, 300, 11),
    ("Oat Instan", "Sarapan", 24000, 250, 11),
]
products = [
    {"id": f"P{i:03}", "sku": f"SM-{i:04}", "barcode": f"899000000{i:04}",
     "name": name, "category": category, "description": f"{name} untuk belanja harian. Produk, harga, dan stok adalah data contoh.",
     "price_idr": price, "weight_g": weight, "stock": 20 + i,
     "node_id": node, "map_id": "SMART_MARKET_MAIN", "map_version": 1}
    for i, (name, category, price, weight, node) in enumerate(items, 1)
]
graph_path = ROOT / "config" / "graph.json"
map_path = ROOT / "config" / "map.json"
scene_path = ROOT / "config" / "dashboard_scene.json"
graph = json.loads(graph_path.read_text(encoding="utf-8"))
market_map = json.loads(map_path.read_text(encoding="utf-8"))
assert graph["map"]["map_id"] == market_map["map_id"]
assert graph["map"]["map_version"] == market_map["map_version"]
ids = {n["id"] for n in graph["nodes"]}
assert all(p["node_id"] in ids for p in products)
routes = {}
scene = json.loads(scene_path.read_text(encoding="utf-8"))
assert scene["scene"]["room"]["width"] == market_map["width_m"]
assert scene["scene"]["room"]["depth"] == market_map["height_m"]
with NavigationCore(graph_path.read_text(encoding="utf-8")) as core:
    for start in sorted(ids):
        for end in sorted(ids):
            nodes, distance = core.plan_route_with_scene(graph_path.read_text(encoding="utf-8"), scene_path.read_text(encoding="utf-8"), 0.2, start, end)
            if nodes:
                routes[f"{start}:{end}"] = {"nodes": nodes, "distance_m": distance}
for name in ("graph.json", "map.json"):
    shutil.copyfile(ROOT / "config" / name, OUT / name)
shutil.copyfile(scene_path, OUT / "scene.json")
for name, data in (("products.json", products), ("routes.json", routes)):
    (OUT / name).write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(f"Generated {len(products)} products and {len(routes)} C++ routes")
