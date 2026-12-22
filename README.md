# Android ADB Monitor

See which devices are connected to your Android phone over wireless ADB, check USB debugging and get alerts when a new connection appears. Runs on Android 11+ with [Shizuku](https://shizuku.rikka.app/).

- **USB debugging** — check the switch and USB data link separately.
- **Wireless debugging** — see paired devices, active Wi-Fi clients, IP addresses and the ADB port.
- **Connection alerts** — start or stop local monitoring and check a timestamped home screen widget.

No Internet permission, analytics, accounts or stored connection history.

[Download the signed APK](https://github.com/Ameer-Jamal/Android-ADB-Monitor/releases/latest/download/DebugMonitor.apk)

## Use

1. Start Shizuku, open ADB Monitor and grant access.
2. Check the **On** or **Off** buttons for each debugging mode. Tap a button to change that setting after confirmation. Disabling debugging can disconnect your current session. Some phones require additional approval in Developer options.
3. Check **Connected now** for active paired Wi-Fi clients and established TCP connections to the reported ADB ports. **Paired devices** also includes remembered devices that are offline.
4. Choose **Start connection alerts** to watch in the background. Allow notifications. Use **Stop** in the ongoing notification to end the session.
5. Add the **ADB Monitor** widget from your launcher's widget picker. Tap it to refresh in the app.

## What the readings mean

- A switch being on does not mean a computer is connected. A configured USB data link does not prove ADB authorization or identify the USB host.
- Android reports Wi-Fi client names separately from socket addresses. Device names are self-reported. An address does not prove authentication, and the app does not guess which name belongs to which address. Multiple sockets from one IP are grouped.
- The app reads Android's ADB service, USB status and local socket tables through a Shizuku user service. It does not scan your network. Android versions and manufacturers can restrict these sources. Missing details are shown as unavailable.
- Alerts compare snapshots, starting from the first reading. They cover new Wi-Fi clients, new ADB peer addresses and a configured USB link with debugging on. A brief connection between samples can be missed.
- The dashboard checks about every 4 seconds while visible. Background monitoring checks about every 10 seconds. Android can delay or stop it. With monitoring off the widget shows a timestamped snapshot and requests a periodic refresh about every 30 minutes. Start Shizuku again after reboot if needed.
- Monitoring is opt-in. The persistent notification shows summary information. New activity notifications may display device names or IP addresses on an unlocked phone.

## Build

Use JDK 17 with Android SDK 35 and Gradle 8.9. Run `gradle :app:assembleDebug` from the repository root. For a direct build with Termux, supply platform and D8 jars and install Bash, aapt2, zip, unzip, zipalign, coreutils, curl and a JDK. The script verifies downloaded Shizuku archives before building.

```sh
bash test.sh
export ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
export D8_JAR="$ANDROID_HOME/build-tools/35.0.0/lib/d8.jar"
bash build.sh
```

The direct build produces `build/unsigned.apk`. To sign it, install apksigner and provide `DM_KEYSTORE` and `DM_PASS_FILE` pointing to your own private files outside the repository. The signed output is `build/DebugMonitor.apk`.

Shizuku API 13.1.5 is distributed under the [MIT license](app/src/main/assets/Shizuku-API-LICENSE.txt).
