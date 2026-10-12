package it.carpanese.rpc.server;

import it.carpanese.rpc.core.RpcError;
import it.carpanese.rpc.core.RpcException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for RpcEndpoint
 */
class RpcEndpointTest {

    private RpcEndpoint endpoint;

    @BeforeEach
    void setUp() {
        RpcOptions options = new RpcOptions()
            .setEnableLogging(false)
            .setEnableBatch(true)
            .setEnableIntrospection(true);

        endpoint = new RpcEndpoint(null, options);

        // Register test methods
        endpoint.addMethod("add", (params, ctx) -> {
            var p = params.getAsJsonObject();
            int a = p.get("a").getAsInt();
            int b = p.get("b").getAsInt();
            return new JsonPrimitive(a + b);
        });

        endpoint.addMethod("echo", (params, ctx) -> params);

        endpoint.addMethod("error", (params, ctx) -> {
            throw new RpcException(RpcError.INVALID_PARAMS, "Test error");
        });
    }

    @Test
    void testAddMethod() {
        endpoint.addMethod("testMethod", (params, ctx) -> new JsonPrimitive("ok"));
        assertNotNull(endpoint.getMethod("testMethod"));
    }

    @Test
    void testAddMethodWithConfig() {
        MethodConfig config = new MethodConfig()
            .withDescription("Test method")
            .withExposeSchema(true);

        endpoint.addMethod("configMethod", (params, ctx) -> new JsonPrimitive("ok"), config);

        MethodConfig retrieved = endpoint.getMethod("configMethod");
        assertNotNull(retrieved);
        assertEquals("Test method", retrieved.getDescription());
        assertTrue(retrieved.isExposeSchema());
    }

    @Test
    void testAddMethodDuplicate() {
        assertThrows(IllegalArgumentException.class, () -> {
            endpoint.addMethod("add", (params, ctx) -> new JsonPrimitive(0));
        });
    }

    @Test
    void testAddIntrospectionMethod() {
        assertThrows(IllegalArgumentException.class, () -> {
            endpoint.addMethod("__rpc.custom", (params, ctx) -> new JsonPrimitive("ok"));
        });
    }

    @Test
    void testRemoveMethod() {
        endpoint.removeMethod("add");
        assertNull(endpoint.getMethod("add"));
    }

    @Test
    void testListMethods() {
        String[] methods = endpoint.listMethods();
        assertTrue(methods.length >= 3); // add, echo, error + introspection methods
        assertTrue(java.util.Arrays.asList(methods).contains("add"));
    }

    @Test
    void testHandleSingleRequest() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"add\",\"params\":{\"a\":5,\"b\":3},\"id\":1}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"result\":8"));
        assertTrue(response.contains("\"id\":1"));
    }

    @Test
    void testHandleRequestPassesPerRequestContextToHandler() {
        RpcEndpoint contextEndpoint = new RpcEndpoint("application", new RpcOptions()
            .setEnableLogging(false));
        contextEndpoint.addMethod("context", (params, ctx) -> new JsonPrimitive((String) ctx));

        String response = contextEndpoint.handleRequest(
            "{\"jsonrpc\":\"2.0\",\"method\":\"context\",\"id\":1}",
            "request");

        assertTrue(response.contains("\"result\":\"request\""));
    }

    @Test
    void testHandleBatchPassesPerRequestContextToHandler() {
        RpcEndpoint contextEndpoint = new RpcEndpoint("application", new RpcOptions()
            .setEnableLogging(false));
        contextEndpoint.addMethod("context", (params, ctx) -> new JsonPrimitive((String) ctx));

        String response = contextEndpoint.handleRequest(
            "[{\"jsonrpc\":\"2.0\",\"method\":\"context\",\"id\":1}]",
            "batch-request");

        assertTrue(response.contains("\"result\":\"batch-request\""));
    }

    @Test
    void testHandleNotification() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"echo\",\"params\":{\"test\":true}}";
        String response = endpoint.handleRequest(request);

        assertEquals("", response); // Notifications return empty string
    }

    @Test
    void testHandleBatchRequest() {
        String request = "[" +
            "{\"jsonrpc\":\"2.0\",\"method\":\"add\",\"params\":{\"a\":1,\"b\":2},\"id\":1}," +
            "{\"jsonrpc\":\"2.0\",\"method\":\"add\",\"params\":{\"a\":3,\"b\":4},\"id\":2}" +
            "]";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"result\":3"));
        assertTrue(response.contains("\"result\":7"));
    }

    @Test
    void testHandleMethodNotFound() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"unknown\",\"params\":{},\"id\":1}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"error\""));
        assertTrue(response.contains("" + RpcError.METHOD_NOT_FOUND));
    }

    @Test
    void testHandleRpcError() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"error\",\"params\":{},\"id\":1}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"error\""));
        assertTrue(response.contains("Test error"));
    }

    @Test
    void testHandleInvalidJson() {
        String request = "{invalid json}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"error\""));
        assertTrue(response.contains("" + RpcError.PARSE_ERROR));
    }

    @Test
    void testHandleInvalidRequest() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"\",\"id\":1}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"error\""));
        assertTrue(response.contains("" + RpcError.INVALID_REQUEST));
    }

    @Test
    void testIntrospectionListMethods() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"__rpc.listMethods\",\"params\":{},\"id\":1}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"result\""));
        assertTrue(response.contains("\"add\""));
    }

    @Test
    void testIntrospectionCapabilities() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"__rpc.capabilities\",\"params\":{},\"id\":1}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"batch\":true"));
        assertTrue(response.contains("\"introspection\":true"));
        assertTrue(response.contains("\"methodCount\""));
    }

    @Test
    void testIntrospectionVersion() {
        String request = "{\"jsonrpc\":\"2.0\",\"method\":\"__rpc.version\",\"params\":{},\"id\":1}";
        String response = endpoint.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("\"toolkit\":\"rpc-java-toolkit\""));
        assertTrue(response.contains("\"javaVersion\""));
    }

    @Test
    void testInvalidEnvelopesRespondEvenWithoutIdAndNeverExecute() {
        String[] invalidRequests = {
            "null", "true", "1", "\"request\"", "{}",
            "{\"method\":\"probe\"}",
            "{\"jsonrpc\":\"1.0\",\"method\":\"probe\",\"id\":1}",
            "{\"jsonrpc\":2.0,\"method\":\"probe\",\"id\":1}",
            "{\"jsonrpc\":\"2.0\",\"method\":42}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"params\":null,\"id\":1}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"params\":true}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"params\":1}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"params\":\"x\"}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"id\":true}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"id\":1e9999}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"id\":{}}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"probe\",\"id\":[]}"
        };
        for (boolean safe : new boolean[] {false, true}) {
            RpcEndpoint tested = new RpcEndpoint(null, new RpcOptions().setEnableLogging(false).setSafeEnabled(safe));
            int[] calls = {0};
            tested.addMethod("probe", (params, ctx) -> { calls[0]++; return null; });
            for (String invalid : invalidRequests) {
                JsonObject response = JsonParser.parseString(tested.handleRequest(invalid)).getAsJsonObject();
                assertEquals(RpcError.INVALID_REQUEST, response.getAsJsonObject("error").get("code").getAsInt(), invalid);
                assertTrue(response.has("id") && response.get("id").isJsonNull(), invalid);
                assertFalse(response.has("result"));
            }
            assertEquals(0, calls[0]);
        }
    }

    @Test
    void testExplicitNullIdAndNullResultArePreserved() {
        endpoint.addMethod("nothing", (params, ctx) -> null);
        JsonObject response = JsonParser.parseString(endpoint.handleRequest(
                "{\"jsonrpc\":\"2.0\",\"method\":\"nothing\",\"id\":null}")).getAsJsonObject();
        assertTrue(response.has("id") && response.get("id").isJsonNull());
        assertTrue(response.has("result") && response.get("result").isJsonNull());
        assertFalse(response.has("error"));
        assertEquals("", endpoint.handleRequest("{\"jsonrpc\":\"2.0\",\"method\":\"nothing\"}"));
    }

    @Test
    void testBatchIncludesInvalidRequestsAndExplicitNullIdsButNotNotifications() {
        String request = "[{},{\"jsonrpc\":\"2.0\",\"method\":\"echo\",\"id\":null},"
                + "{\"jsonrpc\":\"2.0\",\"method\":\"echo\"}]";
        var responses = JsonParser.parseString(endpoint.handleRequest(request)).getAsJsonArray();
        assertEquals(2, responses.size());
        assertEquals(RpcError.INVALID_REQUEST, responses.get(0).getAsJsonObject().getAsJsonObject("error").get("code").getAsInt());
        assertTrue(responses.get(0).getAsJsonObject().get("id").isJsonNull());
        assertTrue(responses.get(1).getAsJsonObject().get("id").isJsonNull());
        assertTrue(responses.get(1).getAsJsonObject().get("result").isJsonNull());
    }

    @Test
    void testSafeModePreservesEnvelopeAndDecodesOnlyParams() {
        RpcEndpoint safe = new RpcEndpoint("trusted", new RpcOptions().setEnableLogging(false).setSafeEnabled(true));
        safe.addMethod("S:echo", (params, ctx) -> {
            assertEquals("trusted", ctx);
            assertEquals("S:literal", params.getAsJsonArray().get(0).getAsString());
            return params;
        });
        JsonObject response = JsonParser.parseString(safe.handleRequest(
                "{\"jsonrpc\":\"2.0\",\"method\":\"S:echo\",\"params\":[\"S:S:literal\"],\"id\":\"S:id\"}")).getAsJsonObject();
        assertEquals("S:id", response.get("id").getAsString());
        assertEquals("S:S:literal", response.getAsJsonArray("result").get(0).getAsString());
    }

    @Test
    void testFiniteNumericIdsAndUnknownWhitespaceMethodKeepTheirIds() {
        JsonObject response = JsonParser.parseString(endpoint.handleRequest(
                "{\"jsonrpc\":\"2.0\",\"method\":\" \",\"id\":1.5}")).getAsJsonObject();
        assertEquals(RpcError.METHOD_NOT_FOUND, response.getAsJsonObject("error").get("code").getAsInt());
        assertEquals(1.5, response.get("id").getAsDouble());
    }

    @Test
    void testNonJsonNumericLiteralsAreParseErrors() {
        for (String malformed : new String[] {
                "{\"jsonrpc\":\"2.0\",\"method\":\"echo\",\"id\":NaN}",
                "{\"jsonrpc\":\"2.0\",\"method\":\"echo\",\"params\":[Infinity],\"id\":1}"
        }) {
            JsonObject response = JsonParser.parseString(endpoint.handleRequest(malformed)).getAsJsonObject();
            assertEquals(RpcError.PARSE_ERROR, response.getAsJsonObject("error").get("code").getAsInt());
            assertTrue(response.get("id").isJsonNull());
        }
    }
}
