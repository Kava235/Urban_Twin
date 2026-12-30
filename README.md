# Urban Twin

Urban Twin is an Android urban-planning simulator for exploring how proposed buildings can affect a model city. Select an area, place buildings, and compare simulated flood, traffic, and environmental outcomes with the existing city.

## Features

- Explore a synthetic city through interactive 2D and 3D views.
- Select areas and inspect district information, including terrain, drainage, traffic, and green cover.
- Place residential, commercial, industrial, hospital, and green eco-tower proposals with adjustable floor counts.
- Configure flood, traffic, and environmental scenarios and review risk summaries and recommendations.
- Save simulation results to local device history.

## Getting started

### Requirements

- Android Studio with the Android SDK and an emulator or Android device.
- JDK 17 or newer compatible with Gradle 9.5.0. Android Studio's bundled JDK is a convenient option.
- Android SDK Platform 37. The app supports Android 8.0 (API 26) and later.

### Run in Android Studio

1. Clone this repository and open its root folder in Android Studio.
2. Install the requested SDK components and allow Gradle to sync.
3. Select an emulator or connected device and run the `app` configuration.

### Build from the command line

Set up the Android SDK and `JAVA_HOME` for your environment. Android Studio can create the machine-specific `local.properties` file automatically.

```sh
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat :app:assembleDebug`. The debug APK is written under `app/build/outputs/apk/debug/`.

## Project structure

```text
app/src/main/
  java/com/nexora/urbantwin/
    MainActivity.kt   Android entry point
    AppVM.kt          Screen state, proposals, and saved history
    Model.kt          City data and simulation logic
    Render.kt         City and traffic rendering
    Ui.kt             Compose screens and controls
  res/                App icons, logo, and theme resources
gradle/wrapper/       Gradle wrapper files
```

## Simulation scope

The city and district values are built into the app. Results are illustrative estimates for exploring scenarios and should not be used as validated engineering or planning forecasts.

## Release signing

The current release configuration uses the debug signing configuration. Configure a secure release keystore before distributing a production build. Keep keystores and credentials out of Git.
