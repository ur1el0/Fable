# Fable Android — Operational Playbooks & Engineering Commands

Standard build, verification, ADB, Room inspection, and wireless tunnel commands for `fable-android`.

---

## 1. Gradle Build & Quality Commands

Always run Gradle commands via the project root wrapper (`./gradlew`) inside `fable-android/`:

- **Unit Tests (JVM):**
  ```bash
  ./gradlew testDebugUnitTest
  ```
- **Static Analysis & Lint:**
  ```bash
  ./gradlew lintDebug
  ```
- **Compile Debug APK:**
  ```bash
  ./gradlew assembleDebug
  ```
- **Compile Release APK (requires HTTPS release API URL):**
  ```bash
  ./gradlew assembleRelease -PfableReleaseApiBaseUrl=https://your-host.example/api/v1/
  ```
- **Connected Instrumented Tests (requires connected emulator or device):**
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```

---

## 2. Wireless Backend & Cloudflare Tunnel (Host-Side)

The Android app does **not** run a tunnel daemon on the phone. Start the shared backend + Cloudflare HTTPS tunnel from the sibling `fable-ios` repo:

```bash
cd ../fable-ios
./scripts/start_wireless_server.sh
```

- Prints both the **Home Wi-Fi / Hotspot LAN URL** (`http://<LAN_IP>:8001/api/v1`) and the **Public HTTPS Tunnel URL** (`https://*.trycloudflare.com/api/v1`).
- **Debug builds:** Can connect to either the LAN HTTP URL (via `app/src/debug/AndroidManifest.xml`) or the HTTPS tunnel URL.
- **Release builds:** Require an HTTPS URL (`usesCleartextTraffic="false"`).

---

## 3. ADB Device Management & Debugging

- **List Connected Devices:** `adb devices`
- **Install Debug APK:** `adb install -r app/build/outputs/apk/debug/app-debug.apk`
- **Launch MainActivity:** `adb shell am start -n com.example.fable/.MainActivity`
- **Reset App State:** `adb shell pm clear com.example.fable`
- **Logcat Monitoring (never log tokens/PII):**
  ```bash
  adb logcat -v time -s Fable:V AndroidRuntime:E
  ```

---

## 4. Room Database Inspection

Exported schemas live in `app/schemas/com.example.fable.data.local.FableDatabase/`. Never inspect or commit production/user PII dumps. For local debug verification:

```bash
adb exec-out run-as com.example.fable cat databases/fable.db > /tmp/fable_debug.db
sqlite3 /tmp/fable_debug.db ".tables"
sqlite3 /tmp/fable_debug.db "SELECT id, title, sourceProvider, contentFormat FROM stories LIMIT 10;"
```

Active Room tables (`FableDatabase` v3): `stories`, `chapters`, `shelf_states`, `reading_sessions`, `reading_stats`.

---

## 5. Pre-Push Verification Checklist

Before pushing any feature branch or preparing a PR:
1. `./gradlew testDebugUnitTest` passes 100%.
2. `./gradlew lintDebug` passes with zero errors and no new high-priority warnings.
3. `./gradlew assembleDebug` succeeds.
4. `git status` confirms no untracked `.apk`, `.aab`, `local.properties`, `.env`, or `.db` files.
