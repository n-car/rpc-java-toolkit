# Android Client Example

This example is a minimal Android application that calls an RPC Toolkit Safe Mode HTTP endpoint from a real Android runtime.

It demonstrates:

- `RpcClientKt` coroutine client usage;
- Safe Mode HTTP negotiation;
- object params with marker-like strings;
- top-level array params through `sumArray`;
- batch requests with success, error, and notification entries;
- notifications and `error.data`;
- standard JSON-RPC client behavior with `X-RPC-Safe-Enabled: false`;
- optional per-client WiFi selection in the instrumented checks.

## Requirements

- Android Studio or Android SDK command-line tools
- JDK 21, matching the library modules included by this example
- Android device or emulator
- A JSON-RPC server endpoint compatible with RPC Toolkit Safe Mode

The easiest server to use during development is the `rpc-express-toolkit` Safe Mode example server.

## Run The App

Open this directory in Android Studio, or run it with Gradle from the repository root:

```bash
./gradlew -p examples/android-client :app:installDebug
```

The app defaults to:

```text
http://10.0.2.2:3000/api
```

Use that URL for an Android emulator when the server is running on the host machine. For a physical Android device on the same WiFi network, use the computer LAN address instead, for example:

```text
http://192.168.1.20:3000/api
```

The Android manifest enables cleartext HTTP for local development examples.

## Run Instrumented Checks

Start a compatible Safe Mode endpoint, then run:

```bash
./gradlew -p examples/android-client connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.rpcEndpoint=http://10.0.2.2:3000/api
```

For a physical device on the same WiFi network:

```bash
./gradlew -p examples/android-client connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.rpcEndpoint=http://192.168.1.20:3000/api
```

The instrumented checks are intentionally small and cover the behaviors listed above. They are examples, not a replacement for the cross-runtime validation suite maintained separately by the project.

For a USB-connected device, `adb -s DEVICE_SERIAL reverse tcp:31855 tcp:31855`
can route the device endpoint `http://127.0.0.1:31855/api` to a server listening
only on the computer's loopback interface. Pass that URL as `rpcEndpoint` instead
of the emulator address. Remove the mapping after testing with
`adb -s DEVICE_SERIAL reverse --remove tcp:31855`.

Local validation on 2026-10-12: all four instrumented tests passed on Samsung M55
(`SM-M556E`, Android 16/API 36), using the earlier Java/Android 0.2.1 source and
Express 4.5.2 source over USB forwarding. The same four cases also passed three
times each against ESP32/Arduino 1.1.1 over shared WiFi and an isolated ESP32 AP
with mobile data disabled. Background power-management behavior was not tested.

The earlier 0.2.1 run did not explicitly select an Android `Network`. On the
M55, an AP without Internet plus enabled mobile data caused all four calls to
time out over cellular, while WiFi-bound ping reached the ESP32. Disabling mobile
data was only a diagnostic control.

### Local-Only WiFi With Mobile Data Enabled

Version 0.3.0 adds `RpcClientConfig.useNetwork(Network)`; see
[Android network selection](../../docs/ANDROID.md#optional-network-selection).
The example UI remains on the default network. To opt into the new extension in
the four instrumented checks, connect the phone to the intended ESP32 AP and run:

```bash
./gradlew -p examples/android-client connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.rpcEndpoint=http://192.168.4.1:8080/api \
  -Pandroid.testInstrumentationRunnerArguments.rpcNetwork=wifi \
  -Pandroid.testInstrumentationRunnerArguments.rpcRequireCellularDefault=true
```

The fixture requires exactly one available non-VPN WiFi network, without requiring
Internet/validation. Ambiguous or missing WiFi fails explicitly. The optional
`rpcRequireCellularDefault` assertion verifies that cellular remains the default
before and after every test, while the RPC client uses WiFi. Process-wide network
binding must also remain unchanged. Omit both selection arguments to test the
original default behavior; omit only the cellular assertion on shared WiFi.

The 0.3.0 extension was validated on the same M55 and ESP32 on 2026-10-12:
all four cases passed in three consecutive runs with both arguments above
(12 successful executions). Cellular remained the default before and after
every case; process binding was unchanged. The ESP32 handled 33 HTTP requests
with no reset/panic markers in a bounded 35-second serial capture. This is not
a soak test. These numeric-IP endpoints verify routing, not network DNS traffic;
the Java unit tests separately verify use of the custom resolver and failure
without fallback.

The 0.3.0 default client also passed all four cases in three consecutive runs on
shared WiFi, with no network-selection arguments (12 successful executions).
The first attempt after switching the ESP32 from AP to station mode could not
reach the board, including ping from both phone and PC. The complete run passed
after restarting the board and verifying LAN connectivity; no RPC code changed.
The temporary apps and AP profile were removed afterward, the phone returned to
its original WiFi with mobile data enabled, and the ESP32 was restored to its
offline regression firmware (57 Safe Mode checks passed).
