# Building

## Requirements

- JDK 21 for the current Gradle build
- Gradle wrapper from this repository
- Android SDK 34 for the Android module

Set `JAVA_HOME` to a JDK 21 installation before running Gradle locally.

Use a JDK and Android SDK for the same host operating system. On Windows, run
`gradlew.bat` with the Windows JDK and SDK. In WSL, either use a complete Linux
SDK or run the Windows wrapper from a Windows shell. Pointing Linux Gradle at a
Windows SDK can report missing `aapt` even when `aapt.exe` is installed.
Keep the machine-specific `sdk.dir` in an untracked `local.properties` file;
do not commit workstation paths.

The source version is **0.3.0**. All four modules inherit the root Gradle version. Running build or test tasks does not publish artifacts.

## Build All Modules

```bash
./gradlew build
```

## Build A Specific Module

```bash
./gradlew :rpc-core:build
./gradlew :rpc-client:build
./gradlew :rpc-server:build
./gradlew :rpc-android:build
```

## Run Tests

```bash
./gradlew test
```

## Build The Android Example

```bash
./gradlew -p examples/android-client :app:assembleDebug
```

## Publish To Maven Local

This installs locally built 0.3.0 artifacts into Maven Local only; it does not publish to Maven Central.

```bash
./gradlew publishToMavenLocal
```

Use `--offline` for builds or tests when all required dependencies and toolchains are already cached.

Local validation on 2026-10-12: `test assemble` passed with the Windows
toolchain: JDK 21.0.8, Gradle 8.9, Android SDK platform 34 and build-tools 34.0.0.
The Java modules passed 70 tests, including 10 network-configuration regressions;
Android passed its 3 unit
cases in both debug and release (6 executions) and produced both AARs.
Missing versions of already-declared dependencies were restored into an isolated
Gradle cache; no dependency declarations or SDK installation changed. These
are host-side build/unit results; separate physical-device results are recorded
in the [Android example](../examples/android-client/README.md).

The final 0.3.0 sources also passed the ecosystem loopback interoperability
matrix on 2026-10-12: 36 scenarios, 540 checks, no failures or gaps. This used
the current local runtime sources and did not contact physical devices.
