# SmartMarket Android

Native Kotlin/Compose shopping demo in this repository's `smartmarket-android/` folder. It has 36 local products, local product artwork, Room backed planned list and basket, C++ generated route fixtures, single and multi-stop offline navigation, a Canvas map, demo pairing, budget, and TEST PAYMENT. Integrated simulation uses a separate FastAPI gateway and the existing Python plant with its shared C++ navigation core. Physical hardware is disabled.

## Build on Windows

Install Android Studio with SDK Platform 35, SDK Build Tools 34.0.0 or newer, Platform Tools, and JDK 21. In a new PowerShell session, set `ANDROID_HOME` to your SDK and `JAVA_HOME` to JDK 21 (the paths below are examples to replace with your installation):

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
```

From this directory:

```powershell
python scripts/generate_assets.py
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

The APK is `app/build/outputs/apk/debug/app-debug.apk` after a successful build. Open this directory in Android Studio to run on an emulator or device. Enter as a guest, tap **Hubungkan troli** on Beranda to open Akun and choose Offline or Simulator, add products, open Navigasi, generate a route, then explicitly Start and Next at each arrival. Use Keranjang for explicit demo additions and checkout. All data is offline except integrated simulation mode.

## Integrated simulator

From the parent repository root, install the simulator and dashboard Python requirements and start the development gateway:

```powershell
python -m pip install -r simulator/requirements.txt -r smartmarket-android/development-gateway/requirements.txt
python scripts/build_native_core.py
python -m uvicorn app:app --app-dir smartmarket-android/development-gateway --host 127.0.0.1 --port 8765
```

In Akun choose **Simulator**, keep `http://10.0.2.2:8765` on an Android emulator, and tap **Hubungkan troli** (the current URL is saved automatically). Android's emulator alias reaches the host loopback gateway. The debug build permits cleartext for that alias and localhost only. For a physical phone use a locally trusted HTTPS reverse proxy or adjust the debug network policy deliberately; release cleartext remains disabled. The gateway does not connect to hardware, MQTT, or the engineering dashboard.

Run gateway tests from the parent repository root:

```powershell
python -m unittest discover -s smartmarket-android/development-gateway -p test_gateway.py -v
```

See `docs/` for audit, API and current limitations.

# app-SM
