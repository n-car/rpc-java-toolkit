package it.carpanese.rpc.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class RpcSerializerTest {

    @Test
    void testBasicSerialization() {
        RpcSerializer serializer = new RpcSerializer(false);

        RpcRequest request = new RpcRequest("test", new JsonPrimitive("param"), 1);
        String json = serializer.toJson(request);

        assertTrue(json.contains("\"method\":\"test\""));
        assertTrue(json.contains("\"jsonrpc\":\"2.0\""));
    }

    @Test
    void testSafeModeStrings() {
        RpcSerializer serializer = new RpcSerializer(true);

        // Test direct String serialization
        String str = "hello";
        String json = serializer.toJson(str);
        assertTrue(json.contains("S:hello"), "Should add S: prefix in safe mode for direct strings");
    }

    @Test
    void testSafeModeBigInteger() {
        RpcSerializer serializer = new RpcSerializer(true);

        BigInteger big = new BigInteger("123456789012345678901234567890");
        String json = serializer.toJson(big);

        assertTrue(json.contains("n\""), "Should add n suffix in safe mode");
    }

    @Test
    void testSafeModeDate() {
        RpcSerializer serializer = new RpcSerializer(true);

        Instant now = Instant.parse("2025-11-26T10:30:00Z");
        String json = serializer.toJson(now);

        assertTrue(json.contains("D:2025-11-26T10:30:00Z"), "Should add D: prefix in safe mode");
    }

    @Test
    void testSafeModeEncodesAndDecodesJsonElementParams() {
        RpcSerializer serializer = new RpcSerializer(true);

        JsonObject nested = new JsonObject();
        nested.addProperty("safePrefix", "S:literal");
        nested.addProperty("datePrefix", "D:literal");
        nested.addProperty("bigintLikeString", "9007199254740993n");
        JsonArray values = new JsonArray();
        values.add("hello");
        values.add("S:nested");
        nested.add("values", values);

        RpcRequest request = new RpcRequest("echo", nested, 1);
        String json = serializer.toJson(request);

        assertTrue(json.contains("\"safePrefix\":\"S:S:literal\""));
        assertTrue(json.contains("\"datePrefix\":\"S:D:literal\""));
        assertTrue(json.contains("\"bigintLikeString\":\"S:9007199254740993n\""));

        RpcRequest decoded = serializer.fromJson(json, RpcRequest.class);
        JsonObject decodedParams = decoded.getParams().getAsJsonObject();
        assertEquals("S:literal", decodedParams.get("safePrefix").getAsString());
        assertEquals("D:literal", decodedParams.get("datePrefix").getAsString());
        assertEquals("9007199254740993n", decodedParams.get("bigintLikeString").getAsString());
        assertEquals("S:nested", decodedParams.getAsJsonArray("values").get(1).getAsString());
    }

    @Test
    void testSafeModeOmitsNullParams() {
        RpcSerializer serializer = new RpcSerializer(true);

        RpcRequest request = new RpcRequest("ping", null, 1);
        String json = serializer.toJson(request);

        assertFalse(json.contains("\"params\""));
        assertTrue(json.contains("\"id\":1"));
    }

    @Test
    void testStandardModeOmitsNullParams() {
        RpcSerializer serializer = new RpcSerializer(false);

        RpcRequest request = new RpcRequest("ping", null, 1);
        String json = serializer.toJson(request);

        assertFalse(json.contains("\"params\""));
        assertTrue(json.contains("\"id\":1"));
    }

    @Test
    void testSafeModeEncodesAndDecodesResponseErrorData() {
        RpcSerializer serializer = new RpcSerializer(true);

        JsonObject data = new JsonObject();
        data.addProperty("markerString", "S:error-data-literal");
        data.addProperty("plain", "hello");

        RpcResponse response = new RpcResponse(new RpcError(-32042, "Domain failure", data), 1);
        String json = serializer.toJson(response);

        assertTrue(json.contains("\"message\":\"Domain failure\""));
        assertTrue(json.contains("\"markerString\":\"S:S:error-data-literal\""));
        assertTrue(json.contains("\"plain\":\"S:hello\""));

        RpcResponse decoded = serializer.fromJson(json, RpcResponse.class);
        var decodedError = Objects.requireNonNull(decoded.getError());
        assertEquals("Domain failure", decodedError.getMessage());
        JsonObject decodedData = Objects.requireNonNull(decodedError.getData()).getAsJsonObject();
        assertEquals("S:error-data-literal", decodedData.get("markerString").getAsString());
        assertEquals("hello", decodedData.get("plain").getAsString());
    }

    @Test
    void testRequestSerialization() {
        RpcSerializer serializer = new RpcSerializer();

        JsonObject params = new JsonObject();
        params.addProperty("name", "test");

        RpcRequest request = new RpcRequest("myMethod", params, 123);
        String json = serializer.toJson(request);

        RpcRequest deserialized = serializer.fromJson(json, RpcRequest.class);
        assertEquals("myMethod", deserialized.getMethod());
        assertEquals(123.0, deserialized.getId()); // Gson deserializes numbers as Double
    }

    @Test
    void testNotification() {
        RpcRequest notification = RpcRequest.notification("notify", new JsonPrimitive("test"));
        assertTrue(notification.isNotification());
        assertNull(notification.getId());
    }

    @Test
    void testErrorResponse() {
        RpcError error = RpcError.methodNotFound("unknownMethod");
        RpcResponse response = new RpcResponse(error, 1);

        assertTrue(response.isError());
        assertFalse(response.isSuccess());
        var responseError = Objects.requireNonNull(response.getError());
        assertEquals(RpcError.METHOD_NOT_FOUND, responseError.getCode());
    }

    @Test
    void testSuccessResponse() {
        JsonObject result = new JsonObject();
        result.addProperty("status", "ok");

        RpcResponse response = new RpcResponse(result, 1);

        assertTrue(response.isSuccess());
        assertFalse(response.isError());
        assertNotNull(response.getResult());
    }

    @Test
    void testSafeModeNeverTransformsEnvelopeStrings() {
        RpcSerializer serializer = new RpcSerializer(true);
        JsonObject params = new JsonObject();
        params.addProperty("value", "S:literal");
        RpcRequest request = new RpcRequest("S:method", params, "D:request-id");

        JsonObject wire = JsonParser.parseString(serializer.toJson(request)).getAsJsonObject();
        assertEquals("2.0", wire.get("jsonrpc").getAsString());
        assertEquals("S:method", wire.get("method").getAsString());
        assertEquals("D:request-id", wire.get("id").getAsString());
        assertEquals("S:S:literal", wire.getAsJsonObject("params").get("value").getAsString());

        RpcRequest decoded = serializer.fromJson(wire.toString(), RpcRequest.class);
        assertEquals("S:method", decoded.getMethod());
        assertEquals("D:request-id", decoded.getId());
        assertEquals(params, decoded.getParams());

        RpcResponse response = new RpcResponse(new RpcError(-32042, "S:public message", params), "S:id");
        JsonObject responseWire = JsonParser.parseString(serializer.toJson(response)).getAsJsonObject();
        assertEquals("S:id", responseWire.get("id").getAsString());
        assertEquals("S:public message", responseWire.getAsJsonObject("error").get("message").getAsString());
        RpcResponse decodedResponse = serializer.fromJson(responseWire.toString(), RpcResponse.class);
        assertEquals("S:id", decodedResponse.getId());
        assertEquals("S:public message", decodedResponse.getError().getMessage());
        assertEquals(params, decodedResponse.getError().getData());
    }

    @Test
    void testResponseHasExactlyOneResultOrErrorAndRequiredNullId() {
        for (boolean safe : new boolean[] {false, true}) {
            RpcSerializer serializer = new RpcSerializer(safe);
            JsonObject success = JsonParser.parseString(
                    serializer.toJson(new RpcResponse((JsonElement) null, null))).getAsJsonObject();
            assertTrue(success.has("result"));
            assertTrue(success.get("result").isJsonNull());
            assertTrue(success.has("id"));
            assertTrue(success.get("id").isJsonNull());
            assertFalse(success.has("error"));

            JsonObject error = JsonParser.parseString(
                    serializer.toJson(new RpcResponse(RpcError.invalidRequest(), null))).getAsJsonObject();
            assertTrue(error.has("error"));
            assertFalse(error.has("result"));
            assertTrue(error.get("id").isJsonNull());
        }
    }

    @Test
    void testExplicitNullIdIsNotANotification() {
        for (boolean safe : new boolean[] {false, true}) {
            RpcSerializer serializer = new RpcSerializer(safe);
            RpcRequest request = serializer.fromJson(
                    "{\"jsonrpc\":\"2.0\",\"method\":\"ping\",\"id\":null}", RpcRequest.class);
            assertFalse(request.isNotification());
            assertTrue(JsonParser.parseString(serializer.toJson(request)).getAsJsonObject().get("id").isJsonNull());

            RpcRequest notification = serializer.fromJson(
                    "{\"jsonrpc\":\"2.0\",\"method\":\"ping\"}", RpcRequest.class);
            assertTrue(notification.isNotification());
            assertFalse(JsonParser.parseString(serializer.toJson(notification)).getAsJsonObject().has("id"));
            assertTrue(new RpcRequest("ping", null, null).isNotification());
        }
    }

    @Test
    void testParserRejectsNonJsonLiteralsAndTrailingData() {
        for (boolean safe : new boolean[] {false, true}) {
            RpcSerializer serializer = new RpcSerializer(safe);
            for (String malformed : new String[] {
                    "", "NaN", "[Infinity]", "{'value':1}", "{value:1}", "{} {}",
                    "{\"jsonrpc\":\"2.0\",\"result\":NaN,\"id\":1}"
            }) {
                assertThrows(JsonSyntaxException.class, () -> serializer.parse(malformed), malformed);
                assertThrows(JsonSyntaxException.class, () -> serializer.fromJson(malformed, RpcResponse.class), malformed);
            }
            assertTrue(serializer.parse("null").isJsonNull());
            assertEquals("NaN", serializer.parse("\"NaN\"").getAsString());
        }
    }
}
