# SmartMarket Android working guide

This project is a customer-facing **demo and simulator client**. The navigation C++ core in the parent repository is the sole route and control implementation. Rebuild offline assets with `python scripts/generate_assets.py` after changing the map, graph or scene; never add Kotlin Dijkstra or motor control.

Keep planned items, simulated basket items and receipts separate. Persist them in Room. Use checked `Long` IDR math. Every trip leg needs an explicit customer action, including the first Start and each Next. E-stop in the gateway is latched and has no customer reset endpoint. No production hardware mode is exposed.

Run `gradlew.bat assembleDebug testDebugUnitTest lintDebug` with Android SDK 35 and JDK 21. Run gateway tests from the parent repository root. Do not edit generated `build/`, `.gradle/`, `logs/`, or `results/` files. Report software validation separately from hardware validation.
