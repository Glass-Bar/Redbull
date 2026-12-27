# Redbull

A Google Maps turn-by-turn HUD bridge for Google Glass

- AI slopped
- Intercepts Android Google Maps navigation notifications on your phone
- Streams incoming maneuvers (straight, left/right, roundabout, U-turn, arrival) over Bluetooth Classic RFCOMM
- Targets XE 24 (API 19) on Glass + Android 8.0+ (API 26–35) on Phone

---

### Available Features

| Component | Description |
|---|---|
| **Maps Listener (Phone)** | `NotificationListenerService` that parses ongoing `com.google.android.apps.maps` notifications |
| **RFCOMM Bridge (Phone)** | Foreground service (`RedbullServerService`) hosting a Bluetooth Classic RFCOMM server |
| **Navigation HUD (Glass)** | Fullscreen black-background Immersion (`NavigationActivity`) with custom vector `ManeuverView` |
| **Timeline Live Card (Glass)** | Background `RedbullService` publishing a low-frequency `RemoteViews` Live Card to the Timeline |
| **Test Maneuvers (Phone)** | Built-in test buttons (Left, Straight, Right, Roundabout, Clear) to verify Glass rendering without an active route |

---

### Voice & Touchpad Controls (Glass)

- **Voice launch:** `"ok glass, start a tour"` — opens the Redbull Navigation HUD and starts `RedbullService`.
- **Tap (HUD):** opens the options menu (*Reconnect Phone*, *Toggle Keep Screen On*, *Stop Navigation*).
- **Swipe down (HUD):** closes the fullscreen HUD while keeping the Live Card running in the Timeline.
- **Tap (Live Card):** opens the card menu (*Open Fullscreen HUD*, *Reconnect Phone*, *Stop Redbull*).

---

### Supported Maneuvers

| Maneuver | Trigger Keywords (EN / IT / etc.) | Glass Display |
|---|---|---|
| `STRAIGHT` | continue, go straight, head, prosegui, dritto | Upward white arrow |
| `TURN_LEFT` / `SLIGHT_LEFT` / `SHARP_LEFT` | turn left, bear left, sharp left, svolta a sinistra | Left green/amber arrow |
| `TURN_RIGHT` / `SLIGHT_RIGHT` / `SHARP_RIGHT` | turn right, bear right, sharp right, svolta a destra | Right green/amber arrow |
| `ROUNDABOUT` | roundabout, rotary, rotonda (+ exit number) | Blue roundabout ring + exit number |
| `U_TURN` | u-turn, inversione | Amber U-turn arrow |
| `EXIT` / `MERGE` | take exit, merge, uscita, immettiti | Blue diagonal exit arrow |
| `ARRIVED` | arrived, destination, sei arrivato | Green target ring |

---

### Protocol Structure (RFCOMM)

Framed binary packets over UUID `a1b2c3d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d`:

| Field | Size | Description |
|---|---|---|
| **magic** | 1 byte | `0x20` packet start marker |
| **type** | 1 byte | `0x01` (`TYPE_NAV_UPDATE`) or `0x02` (`TYPE_CONTROL`) |
| **length** | 4 bytes | Big-endian payload byte length |
| **payload** | `length` bytes | UTF-8 JSON (`active`, `maneuver`, `roundaboutExit`, `distance`, `instruction`, `eta`, `timestamp`) |

---

### Getting Started

#### Step 1 — Build APKs
```bash
./gradlew assembleDebug
```
Outputs:
- `glass/build/outputs/apk/debug/Redbull-Glass-debug.apk`
- `phone/build/outputs/apk/debug/Redbull-Phone-debug.apk`

#### Step 2 — Pair & Configure Phone
1. Pair your Google Glass with your Android phone in system Bluetooth settings.
2. Install `Redbull-Phone-debug.apk` on your phone and `Redbull-Glass-debug.apk` on Glass.
3. Open **Redbull Companion** on your phone, tap **Grant Notification Access**, and enable **Redbull Maps Listener**.
4. Tap **Start Server** on your phone.

#### Step 3 — Launch on Glass
1. Say **"ok glass, start a tour"** on Glass (or launch via ADB: `adb shell am start -n com.ciube.glass.redbull.receiver/.NavigationActivity`).
2. Start navigation in Google Maps on your phone — directions will appear on Glass automatically.
