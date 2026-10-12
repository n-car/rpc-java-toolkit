package it.carpanese.rpc.client;

import javax.net.SocketFactory;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration for RPC Client
 */
public class RpcClientConfig {

    /**
     * Resolves a host using an optional application-selected network.
     * Implementations must support concurrent calls. Resolution failures are
     * propagated without falling back to the default resolver.
     */
    @FunctionalInterface
    public interface DnsResolver {
        List<InetAddress> lookup(String hostname) throws UnknownHostException;
    }

    private boolean safeMode = false;
    private Duration connectTimeout = Duration.ofSeconds(10);
    private Duration readTimeout = Duration.ofSeconds(30);
    private Duration writeTimeout = Duration.ofSeconds(30);
    private Map<String, String> headers = new HashMap<>();
    private SocketFactory socketFactory;
    private DnsResolver dnsResolver;

    public RpcClientConfig() {
        // Default headers
        headers.put("Content-Type", "application/json");
        headers.put("Accept", "application/json");
    }

    public boolean isSafeMode() {
        return safeMode;
    }

    public RpcClientConfig setSafeMode(boolean safeMode) {
        this.safeMode = safeMode;
        return this;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public RpcClientConfig setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
        return this;
    }

    public Duration getReadTimeout() {
        return readTimeout;
    }

    public RpcClientConfig setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
        return this;
    }

    public Duration getWriteTimeout() {
        return writeTimeout;
    }

    public RpcClientConfig setWriteTimeout(Duration writeTimeout) {
        this.writeTimeout = writeTimeout;
        return this;
    }

    /** @return The configured socket factory, or null for the transport default. */
    public SocketFactory getSocketFactory() {
        return socketFactory;
    }

    /**
     * Selects the socket factory for subsequently created clients. Null restores
     * the transport default; existing clients retain their selected factory.
     * A custom factory requires direct connections and bypasses system proxies,
     * preventing a proxy from creating sockets outside the selected factory.
     */
    public RpcClientConfig setSocketFactory(SocketFactory socketFactory) {
        this.socketFactory = socketFactory;
        return this;
    }

    /** @return The configured DNS resolver, or null for the transport default. */
    public DnsResolver getDnsResolver() {
        return dnsResolver;
    }

    /**
     * Selects the DNS resolver for subsequently created clients. Null restores
     * the transport default; existing clients retain their selected resolver.
     */
    public RpcClientConfig setDnsResolver(DnsResolver dnsResolver) {
        this.dnsResolver = dnsResolver;
        return this;
    }

    public Map<String, String> getHeaders() {
        return new HashMap<>(headers);
    }

    public RpcClientConfig setHeader(String name, String value) {
        this.headers.put(name, value);
        return this;
    }

    public RpcClientConfig setHeaders(Map<String, String> headers) {
        this.headers = new HashMap<>(headers);
        return this;
    }
}
