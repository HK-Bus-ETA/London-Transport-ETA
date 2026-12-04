# London Transport ETA

London Transport ETA shows live arrivals for London buses, the Tube, London Overground, the Elizabeth line, the DLR and trams. You can search routes, find nearby stops, save favourites and check timetables. The interactive rail map shows station arrivals, facilities and service disruptions.

The app runs on Android, iOS, the web and desktop. Wear OS and Apple Watch apps provide quick access to arrivals on your wrist.

## Language

The app is available in English.

## Live demonstration

Try [London Transport ETA on the web](https://app.londontransporteta.co.uk/).

## Data sources

- Live arrivals, service status and station information come from [Transport for London's Unified API](https://api.tfl.gov.uk/).
- Route and timetable data are generated daily from TfL open data, including the [iBus schedule feed](https://ibus.data.tfl.gov.uk/). The app downloads the [published data catalogue](https://data.londontransporteta.co.uk/manifest.json) and fetches arrivals live.
- The catalogue includes [bank holidays in England and Wales](https://www.gov.uk/bank-holidays).

## Sub-repositories

- [London Transport ETA App](https://github.com/HK-Bus-ETA/London-Transport-ETA-App) hosts the web app and app-link files.
- [London Transport ETA Data Fetching](https://github.com/HK-Bus-ETA/London-Transport-ETA-Data-Fetching) generates and publishes the daily route data.
- [London Transport ETA App Alerts](https://github.com/HK-Bus-ETA/London-Transport-ETA-AppAlerts) hosts app-wide alerts.

## Building from source

The Gradle project is in `LondonTransportETA/`. Use JDK 21 and install Android SDK Platform 36 for Android and Wear OS builds. Set `ANDROID_HOME` or configure the SDK in `LondonTransportETA/local.properties`.

```sh
cd LondonTransportETA
./gradlew :composeApp:assembleDebug                 # Android
./gradlew :wearosApp:assembleDebug                  # Wear OS
./gradlew :composeApp:wasmJsBrowserDevelopmentRun   # Web development server
./gradlew :composeApp:wasmJsBrowserDistribution     # Production web bundle
./gradlew :composeApp:run                           # Desktop
```

For Google Maps on Android, set `MAPS_API_KEY` in the local `LondonTransportETA/secrets.properties` file. Open [LondonTransportETA.xcodeproj](LondonTransportETA/londontransporteta/LondonTransportETA.xcodeproj) in Xcode for the iOS and Apple Watch apps.

GitHub Actions builds the web bundle and desktop installers for Linux and Windows. The files are downloadable from each workflow run. Web builds from this repository’s `main` branch also publish to the App repository’s `main` branch while preserving its `.well-known` app-link files and Pages configuration. Publishing uses the source repository’s `WEB_DEPLOY_KEY` Actions secret and its matching write-enabled deploy key in the App repository.

## Privacy

Nearby stops use your location when you grant permission. The app stores preferences and favourites on your device and uses Firebase Analytics on supported platforms.

## Attribution and licence

The app builds on [HK Bus ETA](https://github.com/HK-Bus-ETA/HK-Bus-ETA). The source code is licensed under the [GNU General Public License v3.0](LICENSE).

The rail map is adapted from artwork by Sameboat and Wikimedia contributors under Creative Commons Attribution-ShareAlike 4.0. The basemaps use OpenStreetMap data and CARTO tiles. See the [rail map attribution notice](LondonTransportETA/composeApp/src/commonMain/composeResources/files/rail-map/NOTICE.txt).
