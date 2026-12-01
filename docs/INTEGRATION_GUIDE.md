# Integration guide

1. Run `python scripts/validate_config.py` at the parent repository root and regenerate Android assets after intentional map/graph/scene changes.
2. Build the C++ shared library with `python scripts/build_native_core.py`.
3. Start the development gateway as shown in `README.md` and verify `http://127.0.0.1:8765/health` reports `hardware_enabled: false`.
4. Launch the Android debug app on an emulator. Select Simulator in Akun, connect, preview a route, Start, and wait for `WAITING_FOR_USER` before Next.
5. Run gateway tests. They include an actual simulator leg using the C++ core.

The engineering dashboard's `/api/control` is deliberately absent from the customer API. The gateway loads the same map/graph/scene data as the offline asset generator. A map revision mismatch is rejected. For a LAN phone, terminate HTTPS/WSS locally and configure the base URL; debug cleartext is limited to emulator loopback. Hardware mode requires a separate authorized gateway with command correlation, watchdog and physical validation and is not implemented here.
