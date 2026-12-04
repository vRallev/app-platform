# Template App for App Platform

This is a Kotlin Multiplatform template application built using the [App Platform](https://github.com/vRallev/app-platform). It provides a modern, opinionated starting point for building scalable, testable, and multiplatform Compose applications.

## Overview

This template demonstrates:

- Kotlin Multiplatform targeting Android, iOS, WebAssembly (WASM), and Desktop (JVM)
- [App Platform](https://github.com/vRallev/app-platform) conventions for Metro DI, state, rendering, and navigation
- Compose presenters powered by Molecule
- Scoped dependency injection using Metro graphs, `@ContributesBinding`, `@SingleIn`, `@ContributesScoped`, and `@ContributesRenderer`
- Reactive state with `StateFlow`
- Compose UI for Android, Desktop, and WASM
- Modular code structure with dependency and nesting checks

## Features

- `ExampleRepository`: A simple `StateFlow`-based repository that emits data
- `ExampleValueGenerator`: A scoped class that updates the repository with random values every 3 seconds
- `NavigationHeaderPresenter` and `NavigationDetailPresenter`: Compose presenters driving the top bar and content UI
- `NavigationHeaderRenderer` and `NavigationDetailRenderer`: A ComposeRenderer showing example state

Platform entry points call `RendererFactory.renderCompose()`. Parent renderers use `Render()` to render child models through the automatically provided `LocalRendererFactory`.

## Modules

- `:app-framework:impl` – Shared multiplatform app framework using Compose + App Platform + Metro
- `:app:android` – Android application launcher
- `:app:desktop` – Desktop application launcher and packaging
- `:app:web` – WebAssembly launcher and browser resources
- `app/ios` – iOS application and Xcode project
- `:templates` – Main module for templates and the entry point into the application
- `:navigation` – Example feature module

## Running the App

Run Gradle with JDK 21 or later.

### Android

Install Android SDK Platform 37.1.

```bash
./gradlew :app:android:installDebug
```

### WASM (WebAssembly)

```bash
./gradlew :app:web:wasmJsBrowserDevelopmentRun
```

### iOS

#### Option 1: Run from IntelliJ IDEA or Android Studio

1. Install the [Kotlin Multiplatform IDE plugin](https://plugins.jetbrains.com/plugin/14936-kotlin-multiplatform).

2. Select the iosApp run configuration and run the app.

#### Option 2: Run via Xcode

1. Open the Xcode project:
   ```bash
   open app/ios/iosApp.xcodeproj
   ```

2. Select a simulator and run the app (`Cmd + R`)

> The required Kotlin Multiplatform framework will be built automatically as part of the Xcode build process (`./gradlew :app-framework:impl:embedAndSignAppleFrameworkForXcode`).

### Desktop (JVM)

```bash
./gradlew :app:desktop:run
```

> This runs the desktop Compose app using the JVM target.

## Tests

```bash
./gradlew desktopTest testAndroidHostTest iosSimulatorArm64Test wasmJsTest
./gradlew checkModuleStructureDependencies checkModuleStructureNesting
```

## Configuration

You can modify app behavior by editing:

- `gradle.properties` – JVM and native memory settings
- `libs.versions.toml` – Centralized dependency version catalog
- `app-framework/impl/build.gradle.kts` – Shared platform targets and UI modules
- `app/android/build.gradle.kts` – Android application launcher configuration
- `app/desktop/build.gradle.kts` – Desktop application and packaging configuration
- `app/web/build.gradle.kts` – WebAssembly application configuration

## Contributing

Feel free to fork and adapt this template for your own projects. If you find bugs or improvements related to App Platform usage, consider opening issues or PRs against [vRallev/app-platform](https://github.com/vRallev/app-platform).

## License

This project inherits the license of the [App Platform](https://github.com/vRallev/app-platform).
