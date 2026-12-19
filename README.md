# Alok-Fi
Native Android Wi-Fi analyzer MVP built with Kotlin and Jetpack Compose.

## Included
- Live Wi-Fi RSSI (dBm) dashboard and signal quality classification
- Connected SSID display when Android permissions/device policy allow it
- Manual named signal scans with timestamps
- Session-only scan list and simple RSSI trend graph
- Premium dark UI

## Planned next milestones
- Room persistence and session history
- User-triggered download/upload speed test
- Floor-plan import and manual heatmap
- Optional approximate automatic walk mapping

## Limitations
Android Wi-Fi readings are subject to OS/device update and scan restrictions. Indoor GPS is not room-accurate. Speed testing requires network traffic and should be explicitly user-triggered.

## Build
Open in Android Studio, sync Gradle, and run on a physical Android device.
Package: `com.alokfi.wifimonitor` · min SDK 26 · compile/target SDK 35.
