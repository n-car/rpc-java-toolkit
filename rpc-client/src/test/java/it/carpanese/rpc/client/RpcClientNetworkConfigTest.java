package it.carpanese.rpc.client;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.net.SocketFactory;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RpcClientNetworkConfigTest {
    private MockWebServer server;
    private InetAddress loopback;

    @BeforeEach
    void setUp() throws IOException {
        loopback = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
        server = new MockWebServer();
        server.start(loopback, 0);
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    @Test
    void defaultOptionsKeepNormalTransportWorking() throws Exception {
        RpcClientConfig config = new RpcClientConfig();
        assertNull(config.getSocketFactory());
        assertNull(config.getDnsResolver());
        enqueuePong(false);

        try (RpcClient client = new RpcClient(url("localhost"), config)) {
            assertEquals("pong", client.call("ping", null, 1).getAsString());
        }
        assertEquals(1, server.getRequestCount());
    }

    @Test
    void usesSelectedSocketFactoryAndDnsForActualHttpCall() throws Exception {
        CountingSocketFactory factory = new CountingSocketFactory(false);
        AtomicInteger lookups = new AtomicInteger();
        RpcClientConfig.DnsResolver resolver = hostname -> {
            assertEquals("rpc-network.invalid", hostname);
            lookups.incrementAndGet();
            return List.of(loopback);
        };
        RpcClientConfig config = new RpcClientConfig();
        assertSame(config, config.setSocketFactory(factory));
        assertSame(config, config.setDnsResolver(resolver));
        assertSame(factory, config.getSocketFactory());
        assertSame(resolver, config.getDnsResolver());
        enqueuePong(false);

        try (RpcClient client = new RpcClient(url("rpc-network.invalid"), config)) {
            assertEquals("pong", client.call("ping", null, 1).getAsString());
        }
        assertEquals(1, lookups.get());
        assertEquals(1, factory.calls.get());
        assertEquals("rpc-network.invalid:" + server.getPort(),
                server.takeRequest().getHeader("Host"));
    }

    @Test
    void nullClearsOptionsBeforeCreatingClient() throws Exception {
        CountingSocketFactory factory = new CountingSocketFactory(true);
        AtomicInteger lookups = new AtomicInteger();
        RpcClientConfig config = new RpcClientConfig()
                .setSocketFactory(factory)
                .setDnsResolver(failingResolver(lookups))
                .setSocketFactory(null)
                .setDnsResolver(null);
        assertNull(config.getSocketFactory());
        assertNull(config.getDnsResolver());
        enqueuePong(false);

        try (RpcClient client = new RpcClient(url("localhost"), config)) {
            assertEquals("pong", client.call("ping", null, 1).getAsString());
        }
        assertEquals(0, factory.calls.get());
        assertEquals(0, lookups.get());
    }

    @Test
    void existingClientKeepsCapturedCustomOptions() throws Exception {
        CountingSocketFactory original = new CountingSocketFactory(false);
        CountingSocketFactory replacement = new CountingSocketFactory(true);
        AtomicInteger originalLookups = new AtomicInteger();
        AtomicInteger replacementLookups = new AtomicInteger();
        RpcClientConfig config = new RpcClientConfig()
                .setSocketFactory(original)
                .setDnsResolver(hostname -> {
                    originalLookups.incrementAndGet();
                    return List.of(loopback);
                });
        enqueuePong(false);

        try (RpcClient client = new RpcClient(url("rpc-network.invalid"), config)) {
            config.setSocketFactory(replacement)
                    .setDnsResolver(failingResolver(replacementLookups));
            assertEquals("pong", client.call("ping", null, 1).getAsString());
        }
        assertEquals(1, original.calls.get());
        assertEquals(1, originalLookups.get());
        assertEquals(0, replacement.calls.get());
        assertEquals(0, replacementLookups.get());
    }

    @Test
    void existingDefaultClientIgnoresLaterCustomOptions() throws Exception {
        RpcClientConfig config = new RpcClientConfig();
        CountingSocketFactory factory = new CountingSocketFactory(true);
        AtomicInteger lookups = new AtomicInteger();
        enqueuePong(false);

        try (RpcClient client = new RpcClient(url("localhost"), config)) {
            config.setSocketFactory(factory).setDnsResolver(failingResolver(lookups));
            assertEquals("pong", client.call("ping", null, 1).getAsString());
        }
        assertEquals(0, factory.calls.get());
        assertEquals(0, lookups.get());
    }

    @Test
    void dnsFailureDoesNotFallBackToSystemResolver() throws Exception {
        CountingSocketFactory factory = new CountingSocketFactory(false);
        AtomicInteger lookups = new AtomicInteger();
        RpcClientConfig config = new RpcClientConfig()
                .setSocketFactory(factory)
                .setDnsResolver(failingResolver(lookups));
        enqueuePong(false);

        try (RpcClient client = new RpcClient(url("localhost"), config)) {
            UnknownHostException error = assertThrows(UnknownHostException.class,
                    () -> client.call("ping", null, 1));
            assertEquals("Selected network cannot resolve host", error.getMessage());
        }
        assertTrue(lookups.get() > 0);
        assertEquals(0, factory.calls.get());
        assertEquals(0, server.getRequestCount());
    }

    @Test
    void socketFailureDoesNotFallBackToDefaultFactory() throws Exception {
        CountingSocketFactory factory = new CountingSocketFactory(true);
        RpcClientConfig config = new RpcClientConfig().setSocketFactory(factory);
        enqueuePong(false);

        try (RpcClient client = new RpcClient(url("127.0.0.1"), config)) {
            SocketException error = assertThrows(SocketException.class,
                    () -> client.call("ping", null, 1));
            assertEquals("Selected network cannot create socket", error.getMessage());
        }
        assertTrue(factory.calls.get() > 0);
        assertEquals(0, server.getRequestCount());
    }

    @Test
    void safeClientPreservesCustomNetworkOptionsWhenCopyingConfig() throws Exception {
        CountingSocketFactory factory = new CountingSocketFactory(false);
        AtomicInteger lookups = new AtomicInteger();
        RpcClientConfig config = new RpcClientConfig()
                .setSocketFactory(factory)
                .setDnsResolver(hostname -> {
                    lookups.incrementAndGet();
                    return List.of(loopback);
                });
        enqueuePong(true);

        try (RpcSafeClient client = new RpcSafeClient(url("rpc-network.invalid"), config)) {
            config.setSocketFactory(null).setDnsResolver(null);
            assertEquals("pong", client.call("ping", null, 1).getAsString());
        }
        assertEquals(1, lookups.get());
        assertEquals(1, factory.calls.get());
        assertEquals("true", server.takeRequest().getHeader("X-RPC-Safe-Enabled"));
    }

    @Test
    void customFactoryBypassesSystemSocksProxy() throws Exception {
        ProxySelector previous = ProxySelector.getDefault();
        AtomicInteger selections = new AtomicInteger();
        CountingSocketFactory factory = new CountingSocketFactory(false);
        Proxy proxy = new Proxy(Proxy.Type.SOCKS,
                new InetSocketAddress(loopback, server.getPort()));
        RpcClientConfig config = new RpcClientConfig()
                .setSocketFactory(factory)
                .setConnectTimeout(Duration.ofMillis(500))
                .setReadTimeout(Duration.ofSeconds(1));
        enqueuePong(false);

        try {
            ProxySelector.setDefault(fixedProxy(proxy, selections));
            try (RpcClient client = new RpcClient(url("127.0.0.1"), config)) {
                assertEquals("pong", client.call("ping", null, 1).getAsString());
            }
            assertEquals(1, factory.calls.get());
            assertEquals(0, selections.get());
            assertEquals("/rpc", server.takeRequest().getPath());
        } finally {
            ProxySelector.setDefault(previous);
        }
    }

    @Test
    void defaultAndDnsOnlyClientsStillUseSystemHttpProxy() throws Exception {
        ProxySelector previous = ProxySelector.getDefault();
        AtomicInteger selections = new AtomicInteger();
        AtomicInteger lookups = new AtomicInteger();
        Proxy proxy = new Proxy(Proxy.Type.HTTP,
                InetSocketAddress.createUnresolved("localhost", server.getPort()));
        RpcClientConfig dnsOnly = new RpcClientConfig().setDnsResolver(hostname -> {
            assertEquals("localhost", hostname);
            lookups.incrementAndGet();
            return List.of(loopback);
        });

        try {
            ProxySelector.setDefault(fixedProxy(proxy, selections));
            for (RpcClientConfig config : List.of(new RpcClientConfig(), dnsOnly)) {
                enqueuePong(false);
                try (RpcClient client = new RpcClient("http://rpc-proxy.invalid/rpc", config)) {
                    assertEquals("pong", client.call("ping", null, 1).getAsString());
                }
                assertEquals("POST http://rpc-proxy.invalid/rpc HTTP/1.1",
                        server.takeRequest().getRequestLine());
            }
            assertTrue(selections.get() >= 2);
            assertEquals(1, lookups.get());
            assertEquals(2, server.getRequestCount());
        } finally {
            ProxySelector.setDefault(previous);
        }
    }

    private static ProxySelector fixedProxy(Proxy proxy, AtomicInteger selections) {
        return new ProxySelector() {
            @Override
            public List<Proxy> select(URI uri) {
                selections.incrementAndGet();
                return List.of(proxy);
            }

            @Override
            public void connectFailed(URI uri, SocketAddress address, IOException error) {
                // Leave transport failures to the calling test.
            }
        };
    }

    private String url(String hostname) {
        return server.url("/rpc").newBuilder().host(hostname).build().toString();
    }

    private void enqueuePong(boolean safeMode) {
        server.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setHeader("X-RPC-Safe-Enabled", "true")
                .setBody("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\""
                        + (safeMode ? "S:pong" : "pong") + "\"}"));
    }

    private RpcClientConfig.DnsResolver failingResolver(AtomicInteger lookups) {
        return hostname -> {
            lookups.incrementAndGet();
            throw new UnknownHostException("Selected network cannot resolve host");
        };
    }

    private static final class CountingSocketFactory extends SocketFactory {
        private final SocketFactory delegate = SocketFactory.getDefault();
        private final AtomicInteger calls = new AtomicInteger();
        private final boolean fail;

        private CountingSocketFactory(boolean fail) {
            this.fail = fail;
        }

        private void beforeCreate() throws SocketException {
            calls.incrementAndGet();
            if (fail) {
                throw new SocketException("Selected network cannot create socket");
            }
        }

        @Override
        public Socket createSocket() throws IOException {
            beforeCreate();
            // Model an explicitly selected network, not the JVM's default SOCKS routing.
            return new Socket(Proxy.NO_PROXY);
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            beforeCreate();
            return delegate.createSocket(host, port);
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort)
                throws IOException {
            beforeCreate();
            return delegate.createSocket(host, port, localHost, localPort);
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            beforeCreate();
            return delegate.createSocket(host, port);
        }

        @Override
        public Socket createSocket(InetAddress host, int port, InetAddress localHost, int localPort)
                throws IOException {
            beforeCreate();
            return delegate.createSocket(host, port, localHost, localPort);
        }
    }
}
