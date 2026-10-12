# Android Usage

`rpc-android` adds Kotlin and Android convenience APIs on top of the core RPC client.

For a runnable Android project, see [`examples/android-client`](../examples/android-client). It includes a minimal app plus instrumented checks for Safe Mode HTTP calls, batch requests, notifications, and `error.data`.

## Kotlin Coroutines

```kotlin
import it.carpanese.rpc.android.RpcClientKt
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val client = RpcClientKt("http://api.example.com/rpc")

    fun loadData() {
        lifecycleScope.launch {
            try {
                val result = client.call("getData")
                updateUI(result)
            } catch (e: RpcException) {
                showError(e.message)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        client.close()
    }
}
```

## Optional Network Selection

Available starting with **0.3.0**. By default, clients continue to use
Android's default network. This may be cellular even while the device is
connected to a local-only WiFi access point, such as an ESP32 without Internet.

The app can supply a specific `android.net.Network` for one RPC client:

```kotlin
import android.net.Network
import it.carpanese.rpc.android.RpcClientKt
import it.carpanese.rpc.android.useNetwork
import it.carpanese.rpc.client.RpcClientConfig

fun createDeviceClient(deviceNetwork: Network): RpcClientKt {
    val config = RpcClientConfig()
        .setSafeMode(true)
        .useNetwork(deviceNetwork)
    return RpcClientKt("http://192.168.4.1:8080/api", config)
}
```

`useNetwork` configures both the network's socket factory and its DNS resolver.
It also works with `RpcClient` and `RpcSafeClient` when they receive that config.
It does not connect to WiFi, choose an SSID, change mobile-data settings, or bind
the whole process. Other clients without these options keep their default route.
An explicitly configured socket factory uses direct connections, bypassing
system proxies: a SOCKS proxy could otherwise bypass the selected factory.
Clients without a custom socket factory retain their existing proxy behavior.

The app owns network selection, permissions, user consent, and lifecycle. Use
`ConnectivityManager.NetworkCallback` to observe the intended WiFi network;
do not require `INTERNET` or `VALIDATED` capabilities for a local-only AP. Do not
assume `activeNetwork` is that WiFi network, or select an arbitrary WiFi network
when several are available. Close the associated RPC client on `onLost` and
create a new client/configuration when the intended network becomes available
again. A disconnected network's sockets fail instead of switching to cellular.

The Java configuration offers the underlying optional `setSocketFactory` and
`setDnsResolver` hooks without Android or OkHttp types in its public signature.
Passing `null` resets an option to its default for clients constructed afterward;
changing a config does not reconfigure an already-created client. Keep socket
and DNS choices on the same network. Retrofit clients use their externally
configured HTTP transport and are not changed by this extension.

See Android's [network socket factory](https://developer.android.com/reference/android/net/Network#getSocketFactory())
and [network-specific DNS](https://developer.android.com/reference/android/net/Network#getAllByName(java.lang.String))
documentation. HTTP cleartext permission in this example is for local testing;
network selection does not change TLS verification or RPC authentication.

## ViewModel And LiveData

```kotlin
import it.carpanese.rpc.android.RpcViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class MyViewModel : RpcViewModel("http://api.example.com/rpc") {

    private val _data = MutableLiveData<User>()
    val data: LiveData<User> = _data

    fun loadUser(userId: Int) {
        val params = JsonObject().apply {
            addProperty("userId", userId)
        }

        callRpcAs<User>("getUser", params) { user ->
            _data.value = user
        }
    }
}
```

## Flow API

```kotlin
import it.carpanese.rpc.android.*
import kotlinx.coroutines.flow.*

lifecycleScope.launch {
    rpcResultFlowAs<List<User>>("http://api.example.com/rpc") {
        call("getUsers")
    }.collect { result ->
        when (result) {
            is RpcResult.Loading -> showProgress()
            is RpcResult.Success -> updateUI(result.data)
            is RpcResult.Error -> showError(result.exception.message)
        }
    }
}
```

## Retrofit Integration

```kotlin
import it.carpanese.rpc.android.RpcService
import it.carpanese.rpc.android.RetrofitRpcClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

val retrofit = Retrofit.Builder()
    .baseUrl("http://api.example.com/")
    .addConverterFactory(GsonConverterFactory.create())
    .build()

val rpcService = retrofit.create(RpcService::class.java)
val client = RetrofitRpcClient(rpcService, "rpc")

lifecycleScope.launch {
    val result = client.call("myMethod", params)
}
```

## Example Patterns

### Simple API Call

```kotlin
class WeatherActivity : AppCompatActivity() {
    private val client = RpcClientKt("http://api.weather.com/rpc")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            val params = JsonObject().apply {
                addProperty("city", "Rome")
            }

            try {
                val weather = client.callAs<Weather>("getWeather", params)
                temperatureText.text = "${weather.temp} deg C"
            } catch (e: RpcException) {
                Toast.makeText(this@WeatherActivity, e.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
```

### IoT Device Control

```kotlin
class DeviceControlViewModel : RpcViewModel("http://192.168.1.100:8080") {

    fun toggleLed(ledId: Int, state: Boolean) {
        val params = JsonObject().apply {
            addProperty("ledId", ledId)
            addProperty("state", state)
        }

        callRpc("setLed", params) { result ->
            // LED toggled successfully
        }
    }

    fun readSensors() {
        callRpcAs<SensorData>("readSensors") { data ->
            // Update UI with sensor data
        }
    }
}
```

### Real-Time Updates With Flow

```kotlin
class DashboardFragment : Fragment() {

    private val client = RpcClientKt("http://api.example.com/rpc")

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                rpcResultFlowAs<SensorData>(client.url) {
                    call("getSensors")
                }.collect { result ->
                    when (result) {
                        is RpcResult.Success -> updateSensors(result.data)
                        is RpcResult.Error -> showError(result.exception.message)
                    }
                }
                delay(5000)
            }
        }
    }
}
```
