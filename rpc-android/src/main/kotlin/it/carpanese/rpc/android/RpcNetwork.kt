package it.carpanese.rpc.android

import android.net.Network
import it.carpanese.rpc.client.RpcClientConfig

/**
 * Routes this client's sockets and DNS lookups through [network].
 *
 * The application selects and retains the network; this helper does not request
 * a connection, change the process/default network, or add a fallback network.
 * When the network is lost, the application must close the associated client
 * and create a new client/configuration when a suitable network becomes available.
 * Existing clients are not reconfigured by changing this configuration.
 */
fun RpcClientConfig.useNetwork(network: Network): RpcClientConfig =
    setSocketFactory(network.socketFactory)
        .setDnsResolver { hostname -> network.getAllByName(hostname).toList() }
