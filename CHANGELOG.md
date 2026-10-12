# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.3.0] - 2026-10-12

### Added

- Optional per-client socket factory and DNS resolver, without exposing Android or OkHttp types in the Java configuration API. Defaults remain unchanged; an explicit socket factory uses direct connections rather than system proxies.
- Android `RpcClientConfig.useNetwork(Network)` extension to bind RPC sockets and DNS to an explicitly selected network without changing process-wide routing. The app owns network selection and reconnect lifecycle.
- Regression coverage for default/custom transports and Safe Mode configuration propagation; optional WiFi selection in the Android instrumented checks.

### Fixed

- Validate the actual JSON-RPC envelope before constructing a request: required version, non-empty method, object/array parameters, and string/finite-number/null IDs.
- Distinguish explicit null IDs from omitted notification IDs, and preserve required null response fields in standard and Safe Mode.
- Return independent invalid-request responses for malformed batch elements without hiding valid requests or notifications.
- Keep Safe Mode transformations inside parameters, results, and error data; preserve method names, IDs, and error messages.
- Reject malformed JSON rather than accepting Gson's lenient syntax, while keeping parse errors distinct from invalid request envelopes.

### Documentation

- Document protocol compatibility, existing default error sanitization, current installation coordinates, and the JDK 21 build requirement.
- Document opt-in Android network selection, network-loss lifecycle, and physical ESP32 AP/shared-LAN regressions, including the AP run with cellular data left enabled.

### Compatibility

- Existing valid calls retain their handler/client APIs. Malformed JSON and invalid request envelopes are now rejected consistently instead of being accepted by lenient parsing.
- Network selection is opt-in. Clients without a custom socket factory retain their default routing and proxy behavior; an explicit factory bypasses transport proxies to prevent them from bypassing that factory.
- Java builds require JDK 21. Android network-loss recovery remains application-owned; these changes do not add automatic network switching.

## [0.2.0] - 2026-09-24

### Added

- Added `handleRequest(String, Object)` for request-scoped middleware and handler context.

### Fixed

- Aligned the introspection version with the published project version.

## [1.0.0] - 2025-11-26

### Added
- Initial release of rpc-java-toolkit
- **rpc-core** module with JSON-RPC 2.0 types
- **rpc-client** module with HTTP client (OkHttp)
- **rpc-android** module with Kotlin extensions
- Safe Mode serialization (S:, D:, n prefixes)
- Kotlin Coroutines support
- LiveData integration for Android
- Flow API for reactive programming
- Retrofit integration
- Thread-safe client implementation
- Configurable timeouts
- Authentication support (Bearer tokens)
- Comprehensive unit tests
- Full documentation with examples
- Cross-platform compatibility with RPC Toolkit ecosystem

### Features

#### rpc-core
- RpcRequest, RpcResponse, RpcError types
- RpcSerializer with Gson
- Safe Mode type serialization
- BigInteger and Instant support
- Standard error codes
- Custom exceptions

#### rpc-client
- OkHttp-based HTTP client
- Configurable timeouts (connect, read, write)
- Custom headers support
- Authentication token management
- Notification support (fire-and-forget)
- Automatic retry logic
- Thread-safe operations

#### rpc-android
- RpcClientKt with suspend functions
- RpcViewModel with LiveData
- RpcFlow for reactive streams
- RetrofitRpcClient for Retrofit integration
- Type-safe result types
- RpcResult sealed class (Loading/Success/Error)
- Extension functions for convenience
- ProGuard rules included
- Android Manifest with permissions

### Compatibility
- Java 11+
- Kotlin 1.9+
- Android API 21+ (Android 5.0 Lollipop)
- Compatible with rpc-express-toolkit, rpc-php-toolkit, rpc-dotnet-toolkit, rpc-arduino-toolkit, node-red-contrib-rpc-toolkit
