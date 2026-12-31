# Odo

A friendly mileage log and toolbox for your (lease) car. Android 8 and newer.

<p>
  <img src="docs/home.png" width="200" alt="Home">
  <img src="docs/trips.png" width="200" alt="Trips">
  <img src="docs/finder.png" width="200" alt="Car Finder">
  <img src="docs/light.png" width="200" alt="Home in light mode">
</p>

## What it does

Each car has its own data. Pick a car on Home and every tool shows that car.

- **Trips.** Press Start drive, choose Business or Private, drive, press Stop and check the mileage. Odo records the date, time, places and route. Totals per day, week, month and year.
- **Car Finder.** Remembers where you parked after each drive. Save a new spot with GPS or on the map, with a note, photo and parking timer.
- **Lease meter.** Compares your kilometers with your contract, and guards a yearly private limit.
- **Fuel or charging, car care, saved places.**
- **Export and import.** A PDF report, a spreadsheet (CSV) or an Odo file for the dates you choose. Full backup in Settings.
- **Car Bluetooth.** Asks to start a drive when your phone connects to the car.

The mileage always adds up: only the latest drive can be deleted, and then the mileage goes back.

## Privacy

There is no account and no server. Your data is on your phone, and in the Google backup of your phone if you use that. These services get a request when you use them: OpenFreeMap (map area), the address service of your phone (coordinates) and RDW (license plate, only when you press Look up).

## Build

Open the folder in Android Studio with JDK 17, or run:

```
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest
```

The release build is for 64-bit phones (arm64). The debug build also runs on 32-bit phones and emulators.

A signed release needs a `keystore.properties` in the root folder with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Keep that file and the key out of Git.

## Where things are

| Folder in `app/src/main/java/app/odo` | Job |
|---|---|
| `data` | Database, repositories, settings |
| `logic` | Rules without Android: mileage, statistics, lease, GPS, import |
| `device` | Location, notifications, Bluetooth, alarms, vehicle lookup |
| `transfer` | PDF, CSV, Odo file, sharing |
| `ui` | Screens, one folder per part of the app |

## License

[MIT](LICENSE). The Rubik font has the [SIL Open Font License](licenses/Rubik-OFL.txt). Maps by [OpenFreeMap](https://openfreemap.org), © OpenMapTiles, data from OpenStreetMap. Vehicle data by [RDW](https://opendata.rdw.nl).
