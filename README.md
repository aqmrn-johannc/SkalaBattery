# SkalaBattery

A dark, no-nonsense Android app that shows everything your phone will reveal about its battery: **health %, charge cycles, real capacity vs. original capacity**, live current, power, voltage and temperature, plus a history of charges and drain.

Built for phones where tools like DevCheck show the cycle count but leave battery health blank (for example Infinix / XOS devices).

## Download

Grab `SkalaBattery-0.1.0.apk` from the [Releases](../../releases) page and open it on the phone. Android will ask you to allow installing from that app (browser, Telegram, Files…) the first time.

Requires Android 9 or newer. Cycle count needs Android 14+.

## Where the health figure comes from

Android hides most battery details from normal apps, so SkalaBattery uses the best source it can get, in this order:

| Source | Needs | Accuracy |
|---|---|---|
| Phone's own health % (health service) | Shizuku | Exact, if the phone reports it |
| Battery chip: full charge ÷ design capacity | Shizuku | Exact |
| Android's learned capacity | Shizuku | Very good |
| SkalaBattery's own measurement | Nothing | Good after a few charges |

The badge under the health ring always tells you which one is being shown.

**Own measurement:** whenever the battery level moves 15% or more in one go, SkalaBattery compares how much charge actually flowed (from the phone's charge counter) with the % change, and works out the full capacity. It keeps the median of the last 8 results, so a single odd reading doesn't throw it off.

## Exact readings with Shizuku (no PC, no root)

[Shizuku](https://shizuku.rikka.app/) lets apps run read-only system commands with ADB-level access, set up entirely on the phone:

1. Install **Shizuku** from the Play Store.
2. Settings → About phone → tap **Build number** 7 times to unlock Developer options.
3. Connect to Wi-Fi, then turn on **Wireless debugging** in Developer options.
4. Open Shizuku → **Start via Wireless debugging** → **Pairing**. Go to Wireless debugging → **Pair device with pairing code** and enter the code in Shizuku's notification.
5. Tap **Start** in Shizuku.
6. In SkalaBattery → Tools, tap **Allow access**.

After every reboot, open Shizuku and tap **Start** again (Wi-Fi must be on).

## Diagnostics

Tools → **Run diagnostics** produces a plain-text report of what the phone exposes: battery broadcast values, BatteryManager properties, readable system files, and (with Shizuku) `dumpsys battery`, the battery driver's values and the health service. Use **Share report** to send it.

The report contains only battery and system information: no accounts, contacts, files or location.

## Keeping it measuring

SkalaBattery saves a small reading about every 15 minutes (WorkManager) to build history. On XOS / HyperOS / MIUI-style systems, allow it to run in the background (Tools → **Allow background**) and enable Auto-start for best results.

## Privacy

- No internet permission. Nothing leaves the phone unless you share a diagnostics report yourself.
- Readings are stored in the app's private storage and removed when the app is uninstalled.
- With Shizuku, SkalaBattery only **reads** values; it never changes settings.

## Building

- Android Studio / AGP 8.13, Kotlin 2.2, Jetpack Compose, JDK 17
- `./gradlew assembleDebug`
- Release signing reads `keystore.properties` in the project root (not committed):

```properties
storeFile=/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

## Credits

- [Shizuku](https://github.com/RikkaApps/Shizuku-API) by RikkaApps
- [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) by LSPosed

## License

MIT
